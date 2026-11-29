using System;
using System.Collections.Generic;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Text;

namespace PipiLauncher
{
    static class Paths
    {
        public static readonly string Root = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData), ".pipi-launcher");
        public static readonly string GameDir = Path.Combine(Root, "game");
        public static string Versions => Path.Combine(GameDir, "versions");
        public static string Libraries => Path.Combine(GameDir, "libraries");
        public static string Assets => Path.Combine(GameDir, "assets");
        public static string Runtime => Path.Combine(GameDir, "runtime");
        public static string Mods => Path.Combine(GameDir, "mods");
        public static string Natives => Path.Combine(GameDir, "natives");
        public static string Logs => Path.Combine(GameDir, "logs");
        public static string Cache => Path.Combine(Root, "cache");
        public static string AuthFile => Path.Combine(Root, "auth.dat");
        public static string SettingsFile => Path.Combine(Root, "launcher.json");
        public static string ManifestCache => Path.Combine(Root, "mods-manifest.json");
        public static string ExeDir => Path.GetDirectoryName(Assembly.GetExecutingAssembly().Location);
    }

    /// <summary>서버 설정: exe 에 내장된 server-config.json + (있으면) exe 옆 server-config.json 으로 덮어쓰기</summary>
    class ServerConfig
    {
        public string ServerName = "삐삐서버";
        public string ServerHost = "";
        public int ServerPort = 25565;
        public string MinecraftVersion = "1.21.1";
        public string NeoForgeVersion = "21.1.192";
        public string ManifestUrl = "";
        public string MsClientId = "";
        public string NewsUrl = "";

        public string NeoForgeId => "neoforge-" + NeoForgeVersion;

        public static ServerConfig Load()
        {
            var merged = new Dictionary<string, object>(StringComparer.OrdinalIgnoreCase);
            try
            {
                using (var s = Assembly.GetExecutingAssembly().GetManifestResourceStream("server-config.json"))
                using (var r = new StreamReader(s, Encoding.UTF8))
                    foreach (var kv in Json.ParseObj(r.ReadToEnd())) merged[kv.Key] = kv.Value;
            }
            catch (Exception e) { Log.Error("내장 server-config.json 읽기 실패", e); }

            string over = Path.Combine(Paths.ExeDir, "server-config.json");
            if (File.Exists(over))
            {
                try
                {
                    foreach (var kv in Json.ParseObj(File.ReadAllText(over, Encoding.UTF8)))
                        if (kv.Value != null && !(kv.Value is string s && s.Length == 0)) merged[kv.Key] = kv.Value;
                    Log.Info("exe 옆 server-config.json 적용: " + over);
                }
                catch (Exception e) { Log.Error("server-config.json 형식 오류: " + over, e); }
            }

            var d = new Dictionary<string, object>(merged, StringComparer.OrdinalIgnoreCase);
            var c = new ServerConfig();
            c.ServerName = d.Str("serverName", c.ServerName);
            c.ServerHost = d.Str("serverHost", c.ServerHost);
            c.ServerPort = (int)d.Long("serverPort", c.ServerPort);
            c.MinecraftVersion = d.Str("minecraftVersion", c.MinecraftVersion);
            c.NeoForgeVersion = d.Str("neoforgeVersion", c.NeoForgeVersion);
            c.ManifestUrl = d.Str("manifestUrl", c.ManifestUrl);
            c.MsClientId = d.Str("msClientId", c.MsClientId);
            c.NewsUrl = d.Str("newsUrl", c.NewsUrl);
            return c;
        }
    }

    /// <summary>사용자 설정 (%APPDATA%\.pipi-launcher\launcher.json)</summary>
    class UserSettings
    {
        public int RamMb;
        public string LastUser = "";

        public static int PhysicalRamMb()
        {
            var m = new MEMORYSTATUSEX { dwLength = (uint)Marshal.SizeOf(typeof(MEMORYSTATUSEX)) };
            return GlobalMemoryStatusEx(ref m) ? (int)(m.ullTotalPhys / (1024 * 1024)) : 8192;
        }

        public static int DefaultRam()
        {
            int r = PhysicalRamMb() / 4;
            r = Math.Max(2048, Math.Min(6144, r));
            return r / 512 * 512;
        }

        public static int MaxRam() => Math.Max(2048, (PhysicalRamMb() - 2048) / 512 * 512);

        public static UserSettings Load()
        {
            var s = new UserSettings { RamMb = DefaultRam() };
            try
            {
                if (File.Exists(Paths.SettingsFile))
                {
                    var d = Json.ParseObj(File.ReadAllText(Paths.SettingsFile, Encoding.UTF8));
                    s.RamMb = (int)d.Long("ramMb", s.RamMb);
                    s.LastUser = d.Str("lastUser", "");
                }
            }
            catch (Exception e) { Log.Warn("launcher.json 읽기 실패: " + e.Message); }
            s.RamMb = Math.Max(1024, Math.Min(MaxRam(), s.RamMb));
            return s;
        }

        public void Save()
        {
            Directory.CreateDirectory(Paths.Root);
            File.WriteAllText(Paths.SettingsFile, Json.Serialize(new Dictionary<string, object> { ["ramMb"] = RamMb, ["lastUser"] = LastUser ?? "" }), Encoding.UTF8);
        }

        [StructLayout(LayoutKind.Sequential)]
        struct MEMORYSTATUSEX
        {
            public uint dwLength, dwMemoryLoad;
            public ulong ullTotalPhys, ullAvailPhys, ullTotalPageFile, ullAvailPageFile, ullTotalVirtual, ullAvailVirtual, ullAvailExtendedVirtual;
        }

        [DllImport("kernel32.dll", SetLastError = true)]
        static extern bool GlobalMemoryStatusEx(ref MEMORYSTATUSEX lpBuffer);
    }
}
