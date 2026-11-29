using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace PipiLauncher
{
    class NewsItem { public string Date, Title, Body; }

    class ModManifest
    {
        public Dictionary<string, object> Raw;
        public string PackVersion = "";
        public string Host;   // 선택: 서버 주소 덮어쓰기
        public int Port;
        public bool FromCache;
        public List<NewsItem> News = new List<NewsItem>();

        public static ModManifest FromJson(string json)
        {
            var d = Json.ParseObj(json);
            var m = new ModManifest { Raw = d, PackVersion = d.Str("packVersion", "") };
            var srv = d.Obj("server");
            if (srv != null) { m.Host = srv.Str("host"); m.Port = (int)srv.Long("port", 0); }
            m.News = ParseNews(d.Arr("news"));
            return m;
        }

        public static List<NewsItem> ParseNews(List<object> arr) =>
            arr.OfType<Dictionary<string, object>>()
               .Select(n => new NewsItem { Date = n.Str("date", ""), Title = n.Str("title", ""), Body = n.Str("body", "") })
               .ToList();
    }

    /// <summary>
    /// 우리가 관리하는 manifest(JSON, sha1 포함)를 기준으로 game\mods 를 정확히 맞춘다.
    /// manifest 에 없는 jar 는 삭제 (서버 전용 클라이언트이므로 엄격).
    /// </summary>
    static class ModSync
    {
        public static async Task<ModManifest> FetchAsync(ServerConfig cfg, CancellationToken ct)
        {
            if (!string.IsNullOrWhiteSpace(cfg.ManifestUrl))
            {
                try
                {
                    string json = await Net.GetStringAsync(cfg.ManifestUrl, ct, noCache: true).ConfigureAwait(false);
                    var m = ModManifest.FromJson(json);
                    Directory.CreateDirectory(Paths.Root);
                    File.WriteAllText(Paths.ManifestCache, json, Encoding.UTF8);
                    return m;
                }
                catch (OperationCanceledException) { throw; }
                catch (Exception e) { Log.Warn("모드 목록(manifest)을 받지 못했습니다: " + e.Message); }
            }
            else Log.Warn("server-config.json 에 manifestUrl 이 비어 있습니다.");

            if (File.Exists(Paths.ManifestCache))
            {
                try
                {
                    var m = ModManifest.FromJson(File.ReadAllText(Paths.ManifestCache, Encoding.UTF8));
                    m.FromCache = true;
                    return m;
                }
                catch (Exception e) { Log.Warn("캐시된 manifest 손상: " + e.Message); }
            }
            return null;
        }

        public static async Task SyncAsync(ModManifest m, IProgress<InstallProgress> progress, CancellationToken ct)
        {
            Directory.CreateDirectory(Paths.Mods);
            var items = new List<DlItem>();
            var keep = new HashSet<string>(StringComparer.OrdinalIgnoreCase);

            foreach (Dictionary<string, object> mod in m.Raw.Arr("mods"))
            {
                string file = Path.GetFileName(mod.Str("file") ?? "");
                if (file.Length == 0) continue;
                keep.Add(file);
                items.Add(new DlItem(mod.Str("url"), Path.Combine(Paths.Mods, file), mod.Str("sha1"), mod.Long("size"), strict: true));
            }

            foreach (Dictionary<string, object> c in m.Raw.Arr("config"))
            {
                string rel = (c.Str("path") ?? "").Replace('/', Path.DirectorySeparatorChar);
                if (rel.Length == 0 || rel.Contains("..") || Path.IsPathRooted(rel)) continue;
                string target = Path.Combine(Paths.GameDir, rel);
                bool overwrite = c.Bool("overwrite");
                if (File.Exists(target) && !overwrite) continue;
                items.Add(new DlItem(c.Str("url"), target, c.Str("sha1"), c.Long("size"), strict: true));
            }

            progress?.Report(new InstallProgress("모드 확인 중", -1, items.Count + "개"));
            await DownloadQueue.RunAsync(items, (d, t, fd, ft) =>
                progress?.Report(new InstallProgress("모드 업데이트 중", t > 0 ? (double)d / t : 1, $"{fd}/{ft} 파일 · {Fmt.Mb(d)}/{Fmt.Mb(t)}")), ct, 4).ConfigureAwait(false);

            foreach (var jar in Directory.GetFiles(Paths.Mods, "*.jar"))
            {
                if (keep.Contains(Path.GetFileName(jar))) continue;
                try { File.Delete(jar); Log.Info("목록에 없는 모드 제거: " + Path.GetFileName(jar)); }
                catch (Exception e) { Log.Warn("모드 제거 실패: " + jar + " - " + e.Message); }
            }
        }

        /// <summary>설정 → '모드 다시 받기'</summary>
        public static void ResetMods()
        {
            try { if (Directory.Exists(Paths.Mods)) Directory.Delete(Paths.Mods, true); } catch (Exception e) { Log.Warn(e.Message); }
            try { if (File.Exists(Paths.ManifestCache)) File.Delete(Paths.ManifestCache); } catch { }
        }
    }
}
