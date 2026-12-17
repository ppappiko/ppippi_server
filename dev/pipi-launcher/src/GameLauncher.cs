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
            try
            {
                // 주소를 manifest 에서 받았을 때만 예전 주소 항목을 정리한다 (못 받았으면 exe 내장 주소라 낡았을 수 있음)
                bool fromManifest = !string.IsNullOrWhiteSpace(manifest?.Host);
                string builtIn = cfg.ServerPort == 25565 ? cfg.ServerHost : cfg.ServerHost + ":" + cfg.ServerPort;
                EnsureServerList(Path.Combine(Paths.GameDir, "servers.dat"), cfg.ServerName, address, builtIn, fromManifest);
            }
            catch (Exception e) { Log.Warn("서버 목록(servers.dat) 등록 실패: " + e.Message); }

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

        /// <summary>
        /// 게임 안 '멀티플레이' 목록 맨 위에 우리 서버를 넣어 둔다 (servers.dat, 비압축 NBT).
        /// 연결을 끊고 타이틀로 나가도 런처 없이 바로 다시 들어올 수 있게.
        /// 다른 서버는 보존하고 맨 앞에 끼워 넣는다.
        /// 주의: quickPlay 로 접속하면 마크가 같은 주소를 'hidden:1'(목록에 안 보임)로 저장해 둔다.
        ///       그런 숨김 항목은 지우고 보이는 항목으로 바꾼다. 보이는 항목이 이미 있으면 그대로 둔다.
        /// 서버 IP 가 바뀌면 예전 주소 항목(이름이 우리 서버 이름이거나 exe 내장 주소인데 지금 주소가 아닌 것)은 지운다.
        /// </summary>
        static void EnsureServerList(string file, string name, string address, string builtInAddress, bool removeOld)
        {
            byte[] entry = ServerEntry(name, address);
            byte[] head = { 10, 0, 0, 9, 0, 7, (byte)'s', (byte)'e', (byte)'r', (byte)'v', (byte)'e', (byte)'r', (byte)'s', 10 };

            var others = new List<byte[]>();
            byte[] tail = { 0 };   // 루트 compound 끝 (servers 뒤에 다른 태그가 있으면 그대로 보존)
            int removedHidden = 0, removedOld = 0;
            bool visible = false;
            if (File.Exists(file))
            {
                byte[] old = File.ReadAllBytes(file);
                bool vanillaLayout = old.Length >= head.Length + 4 && head.Select((b, i) => old[i] == b).All(x => x);
                if (!vanillaLayout) { Log.Warn("servers.dat 형식을 몰라 서버 등록을 건너뜁니다"); return; }
                int p = head.Length;
                int count = ReadInt(old, ref p);
                for (int i = 0; i < count; i++)
                {
                    int start = p;
                    var info = ReadServerCompound(old, ref p);
                    byte[] raw = new byte[p - start];
                    Array.Copy(old, start, raw, 0, raw.Length);
                    bool same = SameAddress(info.Ip, address);
                    if (same && info.Hidden) { removedHidden++; continue; }   // 마크가 만든 숨김 항목 → 교체
                    if (same) visible = true;                                 // 이미 보이게 등록돼 있음
                    else if (info.Name == name || SameAddress(info.Ip, builtInAddress))
                    {
                        if (removeOld) { removedOld++; continue; }            // 예전 주소의 우리 서버
                        if (!info.Hidden) return;                             // 최신 주소를 모르면 목록을 건드리지 않음
                    }
                    others.Add(raw);
                }
                tail = new byte[old.Length - p];
                Array.Copy(old, p, tail, 0, tail.Length);
            }

            if (visible && removedHidden == 0 && removedOld == 0) return;     // 바꿀 것 없음
            if (!visible) others.Insert(0, entry);

            using (var ms = new MemoryStream())
            {
                ms.Write(head, 0, head.Length);
                WriteInt(ms, others.Count);
                foreach (var o in others) ms.Write(o, 0, o.Length);
                ms.Write(tail, 0, tail.Length);
                File.WriteAllBytes(file, ms.ToArray());
            }
            Log.Info("멀티플레이 목록 정리: " + name + " (" + address + ")"
                + (removedHidden > 0 ? " - 숨김 항목 " + removedHidden + "개 교체" : "")
                + (removedOld > 0 ? " - 예전 주소 " + removedOld + "개 삭제" : ""));
        }

        static bool SameAddress(string a, string b)
        {
            string N(string s) { s = (s ?? "").Trim().ToLowerInvariant(); return s.EndsWith(":25565") ? s.Substring(0, s.Length - 6) : s; }
            return N(a) == N(b);
        }

        struct ServerInfo { public string Ip; public string Name; public bool Hidden; }

        /// <summary>servers 리스트의 compound 하나를 읽으며 ip / name / hidden 만 뽑는다 (나머지 태그는 건너뜀)</summary>
        static ServerInfo ReadServerCompound(byte[] b, ref int p)
        {
            var info = new ServerInfo();
            while (true)
            {
                byte t = b[p++];
                if (t == 0) return info;
                string key = ReadStr(b, ref p);
                if (t == 8 && key == "ip") info.Ip = ReadStr(b, ref p);
                else if (t == 8 && key == "name") info.Name = ReadStr(b, ref p);
                else if (t == 1 && key == "hidden") info.Hidden = b[p++] != 0;
                else SkipPayload(b, ref p, t);
            }
        }

        static int ReadInt(byte[] b, ref int p) { int v = (b[p] << 24) | (b[p + 1] << 16) | (b[p + 2] << 8) | b[p + 3]; p += 4; return v; }
        static string ReadStr(byte[] b, ref int p) { int n = (b[p] << 8) | b[p + 1]; p += 2; string s = Encoding.UTF8.GetString(b, p, n); p += n; return s; }

        static void SkipPayload(byte[] b, ref int p, byte t)
        {
            switch (t)
            {
                case 1: p += 1; break;
                case 2: p += 2; break;
                case 3: case 5: p += 4; break;
                case 4: case 6: p += 8; break;
                case 7: { int n = ReadInt(b, ref p); p += n; break; }
                case 8: { int n = (b[p] << 8) | b[p + 1]; p += 2 + n; break; }
                case 9: { byte et = b[p++]; int n = ReadInt(b, ref p); for (int i = 0; i < n; i++) SkipPayload(b, ref p, et); break; }
                case 10: while (true) { byte tt = b[p++]; if (tt == 0) break; int n = (b[p] << 8) | b[p + 1]; p += 2 + n; SkipPayload(b, ref p, tt); } break;
                case 11: { int n = ReadInt(b, ref p); p += n * 4; break; }
                case 12: { int n = ReadInt(b, ref p); p += n * 8; break; }
                default: throw new InvalidDataException("알 수 없는 NBT 태그 " + t);
            }
        }

        static byte[] ServerEntry(string name, string address)
        {
            using (var ms = new MemoryStream())
            {
                WriteStringTag(ms, "name", name);
                WriteStringTag(ms, "ip", address);
                ms.WriteByte(1); WriteName(ms, "acceptTextures"); ms.WriteByte(1);   // 서버 리소스팩 자동 허용
                ms.WriteByte(0);   // compound 끝
                return ms.ToArray();
            }
        }

        static byte[] Utf(string s) => Encoding.UTF8.GetBytes(s);
        static void WriteInt(Stream s, int v) { s.WriteByte((byte)(v >> 24)); s.WriteByte((byte)(v >> 16)); s.WriteByte((byte)(v >> 8)); s.WriteByte((byte)v); }
        static void WriteName(Stream s, string n) { var b = Utf(n); s.WriteByte((byte)(b.Length >> 8)); s.WriteByte((byte)b.Length); s.Write(b, 0, b.Length); }
        static void WriteStringTag(Stream s, string n, string v) { s.WriteByte(8); WriteName(s, n); WriteName(s, v); }
    }
}
