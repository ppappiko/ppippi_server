using System;
using System.Collections.Generic;
using System.IO;
using System.Threading;
using System.Threading.Tasks;

namespace PipiLauncher
{
    /// <summary>Mojang 공식 Java 런타임 (버전 JSON 의 javaVersion.component) 을 game\runtime\&lt;component&gt; 에 설치</summary>
    static class JavaRuntime
    {
        const string AllUrl = "https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json";

        public static string Dir(string component) => Path.Combine(Paths.Runtime, component);
        public static string Javaw(string component) => Path.Combine(Dir(component), "bin", "javaw.exe");
        public static string Java(string component) => Path.Combine(Dir(component), "bin", "java.exe");

        public static async Task EnsureAsync(string component, IProgress<InstallProgress> progress, CancellationToken ct)
        {
            string dir = Dir(component);
            string marker = Path.Combine(dir, ".pipi-version");
            progress?.Report(new InstallProgress("Java 런타임 확인 중", -1, component));

            Dictionary<string, object> all;
            try { all = Json.ParseObj(await Net.GetStringAsync(AllUrl, ct).ConfigureAwait(false)); }
            catch (Exception e) when (!(e is OperationCanceledException))
            {
                if (File.Exists(Javaw(component))) { Log.Warn("Java 목록을 받지 못해 설치된 런타임을 사용합니다: " + e.Message); return; }
                throw;
            }

            string platform = Environment.Is64BitOperatingSystem ? "windows-x64" : "windows-x86";
            var list = all.Obj(platform).Arr(component);
            if (list.Count == 0) throw new InvalidOperationException($"Java 런타임 '{component}' 을(를) 찾을 수 없습니다 ({platform}).");
            var manifestRef = ((Dictionary<string, object>)list[0]).Obj("manifest");
            string mSha1 = manifestRef.Str("sha1");

            if (File.Exists(marker) && File.ReadAllText(marker).Trim() == mSha1 && File.Exists(Javaw(component))) return;

            var manifest = Json.ParseObj(await Net.GetStringAsync(manifestRef.Str("url"), ct).ConfigureAwait(false));
            var items = new List<DlItem>();
            foreach (var kv in manifest.Obj("files"))
            {
                var f = kv.Value as Dictionary<string, object>;
                string target = Path.Combine(dir, kv.Key.Replace('/', Path.DirectorySeparatorChar));
                string type = f.Str("type");
                if (type == "directory") { Directory.CreateDirectory(target); continue; }
                if (type != "file") continue;
                var raw = f.Obj("downloads").Obj("raw");
                items.Add(new DlItem(raw.Str("url"), target, raw.Str("sha1"), raw.Long("size")));
            }

            await DownloadQueue.RunAsync(items, (d, t, fd, ft) =>
                progress?.Report(new InstallProgress("Java 런타임 설치 중", t > 0 ? (double)d / t : 1, $"{fd}/{ft} 파일 · {Fmt.Mb(d)}/{Fmt.Mb(t)}")), ct).ConfigureAwait(false);

            if (!File.Exists(Javaw(component))) throw new InvalidOperationException("Java 런타임 설치 후 javaw.exe 를 찾지 못했습니다.");
            File.WriteAllText(marker, mSha1);
            Log.Info("Java 런타임 준비 완료: " + component);
        }
    }

    static class Fmt
    {
        public static string Mb(long bytes) => (bytes / 1024.0 / 1024.0).ToString("0.0") + "MB";
    }
}
