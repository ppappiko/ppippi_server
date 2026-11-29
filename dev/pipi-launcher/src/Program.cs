using System;
using System.Threading;
using System.Windows.Forms;

namespace PipiLauncher
{
    static class Program
    {
        [STAThread]
        static int Main(string[] args)
        {
            if (args.Length > 0 && args[0] == "--selftest" && Environment.GetEnvironmentVariable("PIPI_LAUNCHER_SELFTEST") == "1")
                return SelfTest.Run(args.Length > 1 ? args[1] : null);
            if (args.Length > 1 && args[0] == "--screenshot" && Environment.GetEnvironmentVariable("PIPI_LAUNCHER_SELFTEST") == "1")
            {
                Application.EnableVisualStyles();
                using (var f = new MainForm())
                {
                    f.StartPosition = FormStartPosition.Manual;
                    f.Location = new System.Drawing.Point(-3000, -3000);
                    f.Show();
                    Application.DoEvents();
                    var t = DateTime.Now;
                    while ((DateTime.Now - t).TotalSeconds < 4) { Application.DoEvents(); Thread.Sleep(50); }
                    using (var bmp = new System.Drawing.Bitmap(f.Width, f.Height))
                    {
                        f.DrawToBitmap(bmp, new System.Drawing.Rectangle(0, 0, f.Width, f.Height));
                        bmp.Save(args[1], System.Drawing.Imaging.ImageFormat.Png);
                    }
                }
                return 0;
            }
            Run();
            return 0;
        }

        static void Run()
        {
            using (var mutex = new Mutex(true, "PipiLauncher.SingleInstance", out bool first))
            {
                if (!first)
                {
                    MessageBox.Show("삐삐서버 런처가 이미 실행 중입니다.", "삐삐서버", MessageBoxButtons.OK, MessageBoxIcon.Information);
                    return;
                }

                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);
                Application.SetUnhandledExceptionMode(UnhandledExceptionMode.CatchException);
                Application.ThreadException += (s, e) => Crash(e.Exception);
                AppDomain.CurrentDomain.UnhandledException += (s, e) => Crash(e.ExceptionObject as Exception);

                Log.Info("런처 시작 v1.0 / " + Environment.OSVersion);
                Application.Run(new MainForm());
            }
        }

        static void Crash(Exception e)
        {
            Log.Error("처리되지 않은 오류", e);
            MessageBox.Show("예상하지 못한 오류가 발생했습니다.\n\n" + e?.Message + "\n\n자세한 내용: %APPDATA%\\.pipi-launcher\\launcher.log",
                "삐삐서버 런처", MessageBoxButtons.OK, MessageBoxIcon.Error);
        }
    }
}
