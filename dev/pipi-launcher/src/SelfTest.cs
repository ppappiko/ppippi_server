using System;
using System.Diagnostics;
using System.IO;
using System.Threading;
using System.Threading.Tasks;

namespace PipiLauncher
{
    /// <summary>
    /// 개발용 자체 점검: 환경변수 PIPI_LAUNCHER_SELFTEST=1 + 인자 --selftest [manifest경로]
    /// 설치 → 모드 동기화 → (로그인 없이 테스트 계정으로) 게임 실행 → 90초 동안 살아 있는지 확인 후 종료.
    /// 결과는 launcher.log 의 "SELFTEST" 줄. 실제 서버 접속은 정품 인증이 없으므로 거부되는 게 정상.
    /// </summary>
    static class SelfTest
    {
        public static int Run(string manifestOverride)
        {
            try { return RunAsync(manifestOverride).GetAwaiter().GetResult(); }
            catch (Exception e) { Log.Error("SELFTEST FAIL", e); return 1; }
        }

        static async Task<int> RunAsync(string manifestOverride)
        {
            var cfg = ServerConfig.Load();
            if (!string.IsNullOrEmpty(manifestOverride)) cfg.ManifestUrl = manifestOverride;
            string lastStage = null;
            var progress = new SyncProgress(p =>
            {
                if (p.Stage != lastStage) { lastStage = p.Stage; Log.Info("SELFTEST stage: " + p.Stage + " " + p.Detail); }
            });
            var sw = Stopwatch.StartNew();
            var inst = await new GameInstaller(cfg, progress, CancellationToken.None).RunAsync();
            Log.Info($"SELFTEST install ok ({sw.Elapsed.TotalSeconds:0}s)");
            var m = await ModSync.FetchAsync(cfg, CancellationToken.None);
            if (m == null) throw new Exception("manifest 없음");
            await ModSync.SyncAsync(m, progress, CancellationToken.None);
            Log.Info("SELFTEST mods: " + string.Join(", ", Directory.GetFiles(Paths.Mods, "*.jar")));

            var fake = new Session { Name = "PipiSelfTest", Uuid = "00000000000000000000000000000000", AccessToken = "selftest-no-token", Xuid = "0", ExpiresUtc = DateTime.UtcNow.AddHours(1) };
            var us = UserSettings.Load();
            var p = GameLauncher.Start(fake, cfg, us, inst, m);
            for (int i = 0; i < 90 && !p.HasExited; i++) await Task.Delay(1000);
            if (p.HasExited) { Log.Error("SELFTEST FAIL: game exited early, code " + p.ExitCode); return 2; }
            p.Kill();
            Log.Info("SELFTEST OK: game alive after 90s");
            return 0;
        }

        class SyncProgress : IProgress<InstallProgress>
        {
            readonly Action<InstallProgress> a;
            public SyncProgress(Action<InstallProgress> a) { this.a = a; }
            public void Report(InstallProgress v) { lock (this) a(v); }
        }
    }
}
