using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace PipiLauncher
{
    class InstallProgress
    {
        public string Stage, Detail;
        /// <summary>0..1, 음수면 진행률 불명</summary>
        public double Fraction;
        public InstallProgress(string stage, double fraction, string detail = "") { Stage = stage; Fraction = fraction; Detail = detail ?? ""; }
    }

    class InstallResult
    {
        public Dictionary<string, object> VanillaJson, NeoJson;
        public string JavawPath;
    }

    /// <summary>바닐라 1.21.1 + Java 런타임 + NeoForge 를 런처 전용 폴더(game\)에 설치/검증</summary>
    class GameInstaller
    {
        const string VersionManifest = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
        const string AssetBase = "https://resources.download.minecraft.net/";

        readonly ServerConfig cfg;
        readonly IProgress<InstallProgress> progress;
        readonly CancellationToken ct;

        public GameInstaller(ServerConfig cfg, IProgress<InstallProgress> progress, CancellationToken ct)
        { this.cfg = cfg; this.progress = progress; this.ct = ct; }

        void Report(string stage, double f, string detail = "") => progress?.Report(new InstallProgress(stage, f, detail));

        public static string MavenPath(string name)
        {
            // group:artifact:version[:classifier][@ext]
            string ext = "jar";
            int at = name.IndexOf('@');
            if (at >= 0) { ext = name.Substring(at + 1); name = name.Substring(0, at); }
            var p = name.Split(':');
            string file = p[1] + "-" + p[2] + (p.Length > 3 ? "-" + p[3] : "") + "." + ext;
            return Path.Combine(p[0].Replace('.', Path.DirectorySeparatorChar), p[1], p[2], file);
        }

        public static string LibraryPath(Dictionary<string, object> lib)
        {
            var art = lib.Obj("downloads").Obj("artifact");
            string rel = art.Str("path") ?? MavenPath(lib.Str("name"));
            return Path.Combine(Paths.Libraries, rel.Replace('/', Path.DirectorySeparatorChar));
        }

        public async Task<InstallResult> RunAsync()
        {
            Directory.CreateDirectory(Paths.GameDir);
            var res = new InstallResult();
            string v = cfg.MinecraftVersion;

            // ── 1. 바닐라 버전 JSON
            Report("마인크래프트 정보 확인 중", -1, v);
            string vDir = Path.Combine(Paths.Versions, v);
            string vJsonPath = Path.Combine(vDir, v + ".json");
            try
            {
                var mf = Json.ParseObj(await Net.GetStringAsync(VersionManifest, ct).ConfigureAwait(false));
                var entry = mf.Arr("versions").Cast<Dictionary<string, object>>().FirstOrDefault(x => x.Str("id") == v)
                            ?? throw new InvalidOperationException("마인크래프트 버전을 찾을 수 없습니다: " + v);
                await DownloadQueue.RunAsync(new[] { new DlItem(entry.Str("url"), vJsonPath, entry.Str("sha1"), 0, true) }, null, ct).ConfigureAwait(false);
            }
            catch (Exception e) when (!(e is OperationCanceledException) && File.Exists(vJsonPath))
            {
                Log.Warn("버전 목록을 받지 못해 기존 파일을 사용합니다: " + e.Message);
            }
            var vj = res.VanillaJson = Json.ParseObj(File.ReadAllText(vJsonPath));

            // ── 2. 클라이언트 jar, 라이브러리, 로그 설정
            var items = new List<DlItem>();
            var client = vj.Obj("downloads").Obj("client");
            items.Add(new DlItem(client.Str("url"), Path.Combine(vDir, v + ".jar"), client.Str("sha1"), client.Long("size")));
            foreach (Dictionary<string, object> lib in vj.Arr("libraries"))
            {
                if (!Rules.Allowed(lib.Arr("rules").ToArray())) continue;
                var art = lib.Obj("downloads").Obj("artifact");
                if (art != null && !string.IsNullOrEmpty(art.Str("url")))
                    items.Add(new DlItem(art.Str("url"), LibraryPath(lib), art.Str("sha1"), art.Long("size")));
            }
            var logFile = vj.Obj("logging").Obj("client").Obj("file");
            if (logFile != null)
                items.Add(new DlItem(logFile.Str("url"), Path.Combine(Paths.Assets, "log_configs", logFile.Str("id")), logFile.Str("sha1"), logFile.Long("size")));
            await DownloadQueue.RunAsync(items, (d, t, fd, ft) =>
                Report("게임 파일 받는 중", t > 0 ? (double)d / t : 1, $"{fd}/{ft} 파일 · {Fmt.Mb(d)}/{Fmt.Mb(t)}"), ct).ConfigureAwait(false);

            // ── 3. 리소스(에셋)
            var ai = vj.Obj("assetIndex");
            string indexPath = Path.Combine(Paths.Assets, "indexes", ai.Str("id") + ".json");
            await DownloadQueue.RunAsync(new[] { new DlItem(ai.Str("url"), indexPath, ai.Str("sha1"), ai.Long("size"), true) }, null, ct).ConfigureAwait(false);
            var objects = Json.ParseObj(File.ReadAllText(indexPath)).Obj("objects");
            var assets = new List<DlItem>();
            foreach (var kv in objects)
            {
                var o = (Dictionary<string, object>)kv.Value;
                string hash = o.Str("hash"), hh = hash.Substring(0, 2);
                assets.Add(new DlItem(AssetBase + hh + "/" + hash, Path.Combine(Paths.Assets, "objects", hh, hash), hash, o.Long("size")));
            }
            Report("리소스 확인 중", -1, assets.Count + "개");
            await DownloadQueue.RunAsync(assets, (d, t, fd, ft) =>
                Report("리소스 받는 중", t > 0 ? (double)d / t : 1, $"{fd}/{ft} 파일 · {Fmt.Mb(d)}/{Fmt.Mb(t)}"), ct, 16).ConfigureAwait(false);

            // ── 4. Java
            string component = vj.Obj("javaVersion").Str("component") ?? "java-runtime-delta";
            await JavaRuntime.EnsureAsync(component, progress, ct).ConfigureAwait(false);
            res.JavawPath = JavaRuntime.Javaw(component);

            // ── 5. NeoForge
            res.NeoJson = await EnsureNeoForgeAsync(JavaRuntime.Java(component), vDir).ConfigureAwait(false);
            Report("설치 완료", 1);
            return res;
        }

        async Task<Dictionary<string, object>> EnsureNeoForgeAsync(string java, string vanillaDir)
        {
            string nf = cfg.NeoForgeVersion, id = cfg.NeoForgeId;
            string nDir = Path.Combine(Paths.Versions, id);
            string nJson = Path.Combine(nDir, id + ".json");
            string clientMarker = Path.Combine(Paths.Libraries, "net", "neoforged", "neoforge", nf, $"neoforge-{nf}-client.jar");

            bool Ok()
            {
                if (!File.Exists(nJson) || !File.Exists(clientMarker)) return false;
                try
                {
                    var j = Json.ParseObj(File.ReadAllText(nJson));
                    return j.Arr("libraries").Cast<Dictionary<string, object>>().All(l => File.Exists(LibraryPath(l)));
                }
                catch { return false; }
            }

            if (!Ok())
            {
                Report("NeoForge 설치 프로그램 받는 중", -1, nf);
                string url = $"https://maven.neoforged.net/releases/net/neoforged/neoforge/{nf}/neoforge-{nf}-installer.jar";
                string jar = Path.Combine(Paths.Cache, $"neoforge-{nf}-installer.jar");
                await DownloadQueue.RunAsync(new[] { new DlItem(url, jar, null, 0) }, (d, t, fd, ft) =>
                    Report("NeoForge 설치 프로그램 받는 중", -1, Fmt.Mb(d)), ct).ConfigureAwait(false);

                string profiles = Path.Combine(Paths.GameDir, "launcher_profiles.json");
                if (!File.Exists(profiles)) File.WriteAllText(profiles, "{\"profiles\":{}}");

                Report("NeoForge 설치 중", -1, "처음 한 번은 몇 분 걸릴 수 있어요");
                await RunInstallerAsync(java, jar).ConfigureAwait(false);
                if (!Ok()) throw new InvalidOperationException("NeoForge 설치가 완료되지 않았습니다. launcher.log 를 확인해 주세요.");
            }

            // 공식 런처처럼 버전 폴더에 클라이언트 jar 사본을 둔다 (-DignoreList 가 이 이름을 참조)
            string copy = Path.Combine(nDir, id + ".jar");
            string vanillaJar = Path.Combine(vanillaDir, cfg.MinecraftVersion + ".jar");
            if (!File.Exists(copy) || new FileInfo(copy).Length != new FileInfo(vanillaJar).Length)
                File.Copy(vanillaJar, copy, true);

            return Json.ParseObj(File.ReadAllText(nJson));
        }

        async Task RunInstallerAsync(string java, string jar)
        {
            var tail = new Queue<string>();
            var psi = new ProcessStartInfo(java, $"-Djava.awt.headless=true -jar \"{jar}\" --install-client \"{Paths.GameDir}\"")
            {
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
                WorkingDirectory = Paths.Cache,
                StandardOutputEncoding = Encoding.UTF8,
                StandardErrorEncoding = Encoding.UTF8,
            };
            using (var p = new Process { StartInfo = psi, EnableRaisingEvents = true })
            {
                DataReceivedEventHandler h = (s, e) =>
                {
                    if (e.Data == null) return;
                    Log.Info("[NeoForge] " + e.Data);
                    lock (tail) { tail.Enqueue(e.Data); while (tail.Count > 15) tail.Dequeue(); }
                    string line = e.Data.Length > 90 ? e.Data.Substring(0, 90) + "…" : e.Data;
                    Report("NeoForge 설치 중", -1, line);
                };
                p.OutputDataReceived += h;
                p.ErrorDataReceived += h;
                p.Start();
                p.BeginOutputReadLine();
                p.BeginErrorReadLine();
                using (ct.Register(() => { try { if (!p.HasExited) p.Kill(); } catch { } }))
                    await Task.Run(() => p.WaitForExit(), ct).ConfigureAwait(false);
                p.WaitForExit();
                ct.ThrowIfCancellationRequested();
                if (p.ExitCode != 0)
                {
                    string last;
                    lock (tail) last = string.Join("\n", tail);
                    throw new InvalidOperationException($"NeoForge 설치 실패 (exit {p.ExitCode})\n{last}");
                }
            }
        }
    }
}
