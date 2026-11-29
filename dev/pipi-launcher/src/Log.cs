using System;
using System.IO;
using System.Text;

namespace PipiLauncher
{
    /// <summary>스레드 안전 로그. %APPDATA%\.pipi-launcher\launcher.log (2MB 넘으면 .old 로 회전)</summary>
    static class Log
    {
        static readonly object Lock = new object();
        public static event Action<string> OnLine;

        public static void Info(string msg) => Write("INFO", msg);
        public static void Warn(string msg) => Write("WARN", msg);
        public static void Error(string msg, Exception ex = null) => Write("ERROR", ex == null ? msg : msg + "\r\n" + ex);

        static void Write(string level, string msg)
        {
            string line = $"[{DateTime.Now:yyyy-MM-dd HH:mm:ss}] [{level}] {msg}";
            lock (Lock)
            {
                try
                {
                    Directory.CreateDirectory(Paths.Root);
                    string file = Path.Combine(Paths.Root, "launcher.log");
                    if (File.Exists(file) && new FileInfo(file).Length > 2 * 1024 * 1024)
                    {
                        string old = file + ".old";
                        if (File.Exists(old)) File.Delete(old);
                        File.Move(file, old);
                    }
                    File.AppendAllText(file, line + "\r\n", Encoding.UTF8);
                }
                catch { /* 로그 실패는 무시 */ }
            }
            try { OnLine?.Invoke(line); } catch { }
        }
    }
}
