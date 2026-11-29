using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Text;
using System.Text.RegularExpressions;

namespace PipiLauncher
{
    /// <summary>NeoForge 버전 JSON(+상속한 바닐라 JSON)으로 실행 명령을 만들고 javaw 를 띄운다. 빠른 접속(quick play)으로 서버에 바로 입장.</summary>
    static class GameLauncher
    {
        public static Process Start(Session s, ServerConfig cfg, UserSettings us, InstallResult inst, ModManifest manifest)
        {
            var parent = inst.VanillaJson;
            var child = inst.NeoJson;
            string versionName = child.Str("id") ?? cfg.NeoForgeId;

            string host = !string.IsNullOrWhiteSpace(manifest?.Host) ? manifest.Host : cfg.ServerHost;
            int port = manifest != null && manifest.Port > 0 ? manifest.Port : cfg.ServerPort;
            string address = port == 25565 ? host : host + ":" + port;

            // ── 클래스패스: 자식(NeoForge) 라이브러리 우선, 같은 group:artifact[:classifier] 의 바닐라 것은 제외
            var cp = new List<string>();
            var seenKeys = new HashSet<string>();
            void AddLibs(Dictionary<string, object> j)
            {
                foreach (Dictionary<string, object> lib in j.Arr("libraries"))
                {
                    if (!Rules.Allowed(lib.Arr("rules").ToArray())) continue;
                    var p = (lib.Str("name") ?? "").Split(':');
                    string key = p.Length > 1 ? p[0] + ":" + p[1] + (p.Length > 3 ? ":" + p[3] : "") : lib.Str("name");
                    if (!seenKeys.Add(key)) continue;
                    if (lib.Obj("downloads")?.Obj("artifact") == null && lib.Obj("downloads") != null) continue; // 네이티브 전용 항목
                    string path = GameInstaller.LibraryPath(lib);
                    if (File.Exists(path)) cp.Add(path);
                    else Log.Warn("라이브러리 없음: " + path);
                }
            }
            AddLibs(child);
            AddLibs(parent);
            cp.Add(Path.Combine(Paths.Versions, versionName, versionName + ".jar"));

            string nativesDir = Path.Combine(Paths.Natives, cfg.MinecraftVersion);
            Directory.CreateDirectory(nativesDir);
            Directory.CreateDirectory(Paths.Logs);

            var vars = new Dictionary<string, string>
            {
                ["auth_player_name"] = s.Name,
                ["version_name"] = versionName,
                ["game_directory"] = Paths.GameDir,
                ["assets_root"] = Paths.Assets,
                ["assets_index_name"] = parent.Obj("assetIndex").Str("id"),
                ["auth_uuid"] = s.Uuid,
                ["auth_access_token"] = s.AccessToken,
                ["clientid"] = cfg.MsClientId ?? "",
                ["auth_xuid"] = string.IsNullOrEmpty(s.Xuid) ? "0" : s.Xuid,
                ["user_type"] = "msa",
                ["version_type"] = "release",
                ["natives_directory"] = nativesDir,
                ["launcher_name"] = "PipiLauncher",
                ["launcher_version"] = "1.0",
                ["classpath"] = string.Join(";", cp),
                ["library_directory"] = Paths.Libraries,
                ["classpath_separator"] = ";",
                ["quickPlayMultiplayer"] = address,
                ["quick_play_multiplayer"] = address,
                ["resolution_width"] = "1280",
                ["resolution_height"] = "720",
            };
            var features = new Dictionary<string, bool> { ["is_quick_play_multiplayer"] = true };

            var jvm = new List<string>
            {
                "-Xmx" + us.RamMb + "m",
                "-Xms" + Math.Min(1024, us.RamMb) + "m",
                "-XX:+UseG1GC",
                "-XX:+UnlockExperimentalVMOptions",
                "-XX:G1NewSizePercent=20",
                "-XX:G1ReservePercent=20",
                "-XX:MaxGCPauseMillis=50",
                "-Dfile.encoding=UTF-8",
            };
            var logArg = parent.Obj("logging")?.Obj("client");
            if (logArg?.Obj("file") != null)
            {
                string lp = Path.Combine(Paths.Assets, "log_configs", logArg.Obj("file").Str("id"));
                jvm.Add((logArg.Str("argument") ?? "-Dlog4j.configurationFile=${path}").Replace("${path}", lp));
            }
            jvm.AddRange(Expand(parent.Obj("arguments").Arr("jvm"), vars, features));
            jvm.AddRange(Expand(child.Obj("arguments")?.Arr("jvm") ?? new List<object>(), vars, features));

            var game = new List<string>();
            game.AddRange(Expand(parent.Obj("arguments").Arr("game"), vars, features));
            game.AddRange(Expand(child.Obj("arguments")?.Arr("game") ?? new List<object>(), vars, features));
            if (!game.Contains("--quickPlayMultiplayer")) { game.Add("--quickPlayMultiplayer"); game.Add(address); }

            string mainClass = child.Str("mainClass") ?? parent.Str("mainClass");
            var all = new List<string>();
            all.AddRange(jvm);
            all.Add(mainClass);
            all.AddRange(game);

            EnsureOptions();

            string cmd = string.Join(" ", all.Select(Quote));
            Log.Info($"게임 실행 → {address} (RAM {us.RamMb}MB)\n{inst.JavawPath} {cmd.Replace(s.AccessToken, "***")}");
            if (cmd.Length > 32000) Log.Warn("명령줄이 매우 깁니다: " + cmd.Length);

            var psi = new ProcessStartInfo(inst.JavawPath, cmd)
            {
                UseShellExecute = false,
                WorkingDirectory = Paths.GameDir,
            };
            return Process.Start(psi);
        }

        static IEnumerable<string> Expand(List<object> args, Dictionary<string, string> vars, Dictionary<string, bool> features)
        {
            foreach (var a in args)
            {
                if (a is string str) { yield return Sub(str, vars); continue; }
                if (!(a is Dictionary<string, object> d)) continue;
                if (!Rules.Allowed(d.Arr("rules").ToArray(), features)) continue;
                if (d.TryGetValue("value", out var v))
                {
                    if (v is string one) yield return Sub(one, vars);
                    else if (v is System.Collections.IList many)
                        foreach (var x in many) yield return Sub(Convert.ToString(x), vars);
                }
            }
        }

        static readonly Regex VarRx = new Regex(@"\$\{(\w+)\}");
        static string Sub(string s, Dictionary<string, string> vars) =>
            VarRx.Replace(s, m => vars.TryGetValue(m.Groups[1].Value, out var v) ? v : m.Value);

        /// <summary>Windows 명령줄 인자 인용 (CommandLineToArgvW 규칙)</summary>
        public static string Quote(string a)
        {
            if (a.Length > 0 && a.IndexOfAny(new[] { ' ', '\t', '"' }) < 0) return a;
            var sb = new StringBuilder("\"");
            int bs = 0;
            foreach (char c in a)
            {
                if (c == '\\') { bs++; continue; }
                if (c == '"') { sb.Append('\\', bs * 2 + 1).Append('"'); bs = 0; continue; }
                sb.Append('\\', bs).Append(c);
                bs = 0;
            }
            sb.Append('\\', bs * 2).Append('"');
            return sb.ToString();
        }

        /// <summary>처음 실행이면 한국어 + 적당한 기본값</summary>
        static void EnsureOptions()
        {
            string opt = Path.Combine(Paths.GameDir, "options.txt");
            if (File.Exists(opt)) return;
            File.WriteAllText(opt, "lang:ko_kr\nnarrator:0\ntutorialStep:none\nskipMultiplayerWarning:true\nonboardAccessibility:false\n", new UTF8Encoding(false));
        }
    }
}
