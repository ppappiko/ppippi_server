using System;
using System.Diagnostics;
using System.Drawing;
using System.Drawing.Text;
using System.IO;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Forms;

namespace PipiLauncher
{
    class MainForm : Form
    {
        readonly ServerConfig cfg = ServerConfig.Load();
        readonly UserSettings settings = UserSettings.Load();
        readonly CancellationTokenSource life = new CancellationTokenSource();
        Session session;
        ModManifest manifest;
        bool busy;

        readonly RichTextBox news = new RichTextBox();
        readonly Label accountName = new Label();
        readonly LinkLabel accountLink = new LinkLabel();
        readonly Label serverInfo = new Label();
        readonly Label status = new Label();
        readonly PipiProgress bar = new PipiProgress();
        readonly Button play;
        readonly Button gear;

        public MainForm()
        {
            SuspendLayout();
            AutoScaleDimensions = new SizeF(96F, 96F);
            AutoScaleMode = AutoScaleMode.Dpi;
            Text = cfg.ServerName + " 런처";
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.CenterScreen;
            ClientSize = new Size(960, 560);
            BackColor = Theme.Bg;
            ForeColor = Theme.Text;
            Font = Theme.F(10f);
            DoubleBuffered = true;
            try { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); } catch { }
            Theme.MakeDraggable(this, this);

            // 제목 표시줄 버튼
            var close = Theme.MakeButton("✕", Theme.Bg, Theme.Dim, 11f);
            close.SetBounds(918, 0, 42, 34);
            close.FlatAppearance.MouseOverBackColor = Color.FromArgb(0xc4, 0x2b, 0x1c);
            close.Click += (s, e) => Close();
            var min = Theme.MakeButton("—", Theme.Bg, Theme.Dim, 11f);
            min.SetBounds(876, 0, 42, 34);
            min.Click += (s, e) => WindowState = FormWindowState.Minimized;
            Controls.Add(close);
            Controls.Add(min);

            // 소식
            var newsPanel = new Panel { BackColor = Theme.Panel, Bounds = new Rectangle(32, 186, 600, 252) };
            var newsTitle = new Label { Text = "소식", Font = Theme.F(11f, FontStyle.Bold), ForeColor = Theme.Accent, AutoSize = true, Location = new Point(14, 10), BackColor = Theme.Panel };
            news.SetBounds(14, 38, 572, 202);
            news.BorderStyle = BorderStyle.None;
            news.BackColor = Theme.Panel;
            news.ForeColor = Theme.Text;
            news.ReadOnly = true;
            news.TabStop = false;
            news.ScrollBars = RichTextBoxScrollBars.Vertical;
            news.DetectUrls = true;
            news.LinkClicked += (s, e) => OpenUrl(e.LinkText);
            news.Text = "소식을 불러오는 중…";
            newsPanel.Controls.Add(newsTitle);
            newsPanel.Controls.Add(news);
            Controls.Add(newsPanel);

            // 계정 / 서버
            var side = new Panel { BackColor = Theme.Panel, Bounds = new Rectangle(648, 186, 280, 252) };
            side.Controls.Add(new Label { Text = "계정", Font = Theme.F(11f, FontStyle.Bold), ForeColor = Theme.Accent, AutoSize = true, Location = new Point(14, 10) });
            accountName.SetBounds(14, 44, 252, 30);
            accountName.Font = Theme.F(13f, FontStyle.Bold);
            accountName.Text = "로그인 필요";
            accountLink.SetBounds(14, 78, 252, 22);
            accountLink.LinkColor = Theme.Accent;
            accountLink.ActiveLinkColor = Theme.Accent2;
            accountLink.Text = "Microsoft 계정으로 로그인";
            accountLink.LinkClicked += async (s, e) => await AccountClicked();
            side.Controls.Add(accountName);
            side.Controls.Add(accountLink);
            side.Controls.Add(new Label { Text = "서버", Font = Theme.F(11f, FontStyle.Bold), ForeColor = Theme.Accent, AutoSize = true, Location = new Point(14, 128) });
            serverInfo.SetBounds(14, 158, 252, 84);
            serverInfo.ForeColor = Theme.Dim;
            side.Controls.Add(serverInfo);
            Controls.Add(side);

            // 하단
            status.SetBounds(32, 456, 600, 22);
            status.ForeColor = Theme.Dim;
            status.Text = "준비 완료";
            bar.SetBounds(32, 482, 600, 28);
            bar.SetValue(0);
            play = Theme.MakeButton("플레이", Theme.Accent, Color.FromArgb(0x2a, 0x1e, 0x05), 20f);
            play.SetBounds(648, 456, 216, 64);
            play.Click += async (s, e) => await PlayClicked();
            gear = Theme.MakeButton("⚙", Theme.PanelHi, Theme.Text, 18f);
            gear.SetBounds(872, 456, 56, 64);
            gear.Click += (s, e) => OpenSettings();
            Controls.Add(status);
            Controls.Add(bar);
            Controls.Add(play);
            Controls.Add(gear);

            UpdateServerInfo();
            ResumeLayout(false);
        }

        float Sc => DeviceDpi / 96f;

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            var g = e.Graphics;
            g.TextRenderingHint = TextRenderingHint.AntiAliasGridFit;
            float s = Sc;
            // 작은 제목
            TextRenderer.DrawText(g, cfg.ServerName + " 런처", Theme.F(9f), new Point((int)(14 * s), (int)(9 * s)), Theme.Dim);
            // 헤더: 마스코트 + 로고 글자
            Mascot.Draw(g, (int)(40 * s), (int)(52 * s), Math.Max(1, (int)(7 * s)));
            using (var big = Theme.F(36f, FontStyle.Bold))
            {
                TextRenderer.DrawText(g, cfg.ServerName, big, new Point((int)(172 * s) + 3, (int)(56 * s) + 3), Color.FromArgb(0x5a, 0x3a, 0x08));
                TextRenderer.DrawText(g, cfg.ServerName, big, new Point((int)(172 * s), (int)(56 * s)), Theme.Accent);
            }
            TextRenderer.DrawText(g, "전용 런처  ·  마인크래프트 " + cfg.MinecraftVersion + " NeoForge", Theme.F(11f), new Point((int)(178 * s), (int)(128 * s)), Theme.Dim);
            using (var pen = new Pen(Theme.PanelHi, Math.Max(1, s))) g.DrawLine(pen, 32 * s, 170 * s, 928 * s, 170 * s);
        }

        protected override async void OnShown(EventArgs e)
        {
            base.OnShown(e);
            if (string.IsNullOrWhiteSpace(cfg.MsClientId))
                SetStatus("⚠ 로그인 앱 ID(msClientId)가 설정되지 않았습니다 - 운영자 설정 필요");
            var newsTask = LoadNewsAsync();
            if (TokenStore.Load() != null)
            {
                // 저장된 로그인이 있으면 복원이 끝날 때까지 '로그인 필요'를 보여주지 않고 플레이도 잠근다
                accountName.Text = string.IsNullOrEmpty(settings.LastUser) ? "자동 로그인 중…" : settings.LastUser;
                accountLink.Text = "자동 로그인 중…";
                SetBusy(true, "로그인 확인 중…");
                SetStatus("저장된 계정으로 자동 로그인하는 중…");
                session = await RestoreWithRetryAsync();
                SetBusy(false);
                SetStatus(session != null ? "로그인됨: " + session.Name : "자동 로그인에 실패했어요. 플레이를 누르면 다시 시도합니다");
            }
            UpdateAccount();
            await newsTask;
        }

        /// <summary>
        /// 저장된 토큰으로 복원. 부팅 직후엔 인터넷이 늦게 잡히는 경우가 있어 몇 번 다시 시도한다.
        /// (실패해도 저장된 토큰은 지우지 않는다 - 로그아웃할 때만 지움)
        /// </summary>
        async Task<Session> RestoreWithRetryAsync()
        {
            for (int i = 0; i < 4; i++)
            {
                try
                {
                    var s = await Auth.TryRestoreAsync(cfg.MsClientId, life.Token);
                    if (s != null) return s;
                }
                catch (OperationCanceledException) { throw; }
                catch (Exception ex) { Log.Warn("자동 로그인 실패: " + ex.Message); }
                if (TokenStore.Load() == null) return null;
                await Task.Delay(2500, life.Token);
            }
            return null;
        }

        async Task LoadNewsAsync()
        {
            try
            {
                manifest = await ModSync.FetchAsync(cfg, life.Token);
                var items = manifest?.News;
                if (!string.IsNullOrWhiteSpace(cfg.NewsUrl))
                {
                    try { items = ModManifest.ParseNews(Json.ParseObj("{\"n\":" + await Net.GetStringAsync(cfg.NewsUrl, life.Token, true) + "}").Arr("n")); }
                    catch (Exception ex) { Log.Warn("소식 받기 실패: " + ex.Message); }
                }
                ShowNews(items, manifest == null || manifest.FromCache);
                UpdateServerInfo();
            }
            catch (Exception ex) { Log.Warn("소식 로드 실패: " + ex.Message); ShowNews(null, true); }
        }

        void ShowNews(System.Collections.Generic.List<NewsItem> items, bool offline)
        {
            news.Clear();
            if (items == null || items.Count == 0)
            {
                Append(offline ? "소식을 불러오지 못했습니다.\n인터넷 연결을 확인해 주세요. 플레이는 가능할 수 있어요.\n" : "아직 새 소식이 없어요. 서버에서 만나요!\n", Theme.Dim, Theme.F(10f));
                return;
            }
            foreach (var n in items)
            {
                if (!string.IsNullOrEmpty(n.Date)) Append(n.Date + "\n", Theme.Accent2, Theme.F(8.5f));
                Append(n.Title + "\n", Theme.Text, Theme.F(11.5f, FontStyle.Bold));
                if (!string.IsNullOrEmpty(n.Body)) Append(n.Body + "\n", Theme.Dim, Theme.F(10f));
                Append("\n", Theme.Dim, Theme.F(6f));
            }
            news.SelectionStart = 0;
            news.ScrollToCaret();
        }

        void Append(string text, Color c, Font f)
        {
            news.SelectionStart = news.TextLength;
            news.SelectionLength = 0;
            news.SelectionColor = c;
            news.SelectionFont = f;
            news.AppendText(text);
        }

        void UpdateServerInfo()
        {
            string host = !string.IsNullOrWhiteSpace(manifest?.Host) ? manifest.Host : cfg.ServerHost;
            int port = manifest != null && manifest.Port > 0 ? manifest.Port : cfg.ServerPort;
            serverInfo.Text = $"{cfg.ServerName}\n주소: {host}:{port}\n모드팩: {(string.IsNullOrEmpty(manifest?.PackVersion) ? "-" : manifest.PackVersion)}";
        }

        void UpdateAccount()
        {
            if (session != null)
            {
                accountName.Text = session.Name;
                accountLink.Text = "로그아웃";
                settings.LastUser = session.Name;
                try { settings.Save(); } catch { }
            }
            else
            {
                accountName.Text = "로그인 필요";
                accountLink.Text = "Microsoft 계정으로 로그인";
            }
        }

        void SetStatus(string s) => status.Text = s;

        void SetBusy(bool b, string playText = "플레이")
        {
            busy = b;
            play.Enabled = !b;
            gear.Enabled = !b;
            accountLink.Enabled = !b;
            play.Text = playText;
            play.BackColor = b ? Theme.PanelHi : Theme.Accent;
        }

        async Task AccountClicked()
        {
            if (busy) return;
            if (session != null)
            {
                if (MessageBox.Show(this, "로그아웃할까요?\n저장된 로그인 정보가 이 PC에서 삭제됩니다.", "로그아웃", MessageBoxButtons.YesNo, MessageBoxIcon.Question) != DialogResult.Yes) return;
                TokenStore.Clear();
                session = null;
                UpdateAccount();
                return;
            }
            await LoginAsync();
        }

        async Task<bool> LoginAsync()
        {
            SetBusy(true, "로그인 중…");
            try
            {
                SetStatus("Microsoft 로그인 준비 중…");
                var info = await Auth.StartDeviceCodeAsync(cfg.MsClientId, life.Token);
                using (var dlg = new LoginForm(cfg, info))
                {
                    dlg.ShowDialog(this);
                    if (dlg.Error != null) throw dlg.Error;
                    session = dlg.Result;
                }
                UpdateAccount();
                SetStatus(session != null ? "로그인 완료: " + session.Name : "로그인이 취소되었습니다");
                return session != null;
            }
            catch (Exception ex) when (!(ex is OperationCanceledException))
            {
                Log.Error("로그인 실패", ex);
                SetStatus("로그인 실패");
                MessageBox.Show(this, ex.Message, "로그인 실패", MessageBoxButtons.OK, MessageBoxIcon.Warning);
                return false;
            }
            finally { SetBusy(false); }
        }

        async Task PlayClicked()
        {
            if (busy) return;
            if (session == null && TokenStore.Load() != null)
            {
                // 시작할 때 자동 로그인이 실패했어도(인터넷 지연 등) 저장된 계정으로 한 번 더
                SetBusy(true, "로그인 확인 중…");
                SetStatus("저장된 계정으로 다시 로그인하는 중…");
                session = await RestoreWithRetryAsync();
                SetBusy(false);
                UpdateAccount();
            }
            if (session == null && !await LoginAsync()) return;

            SetBusy(true, "준비 중…");
            var progress = new Progress<InstallProgress>(p =>
            {
                SetStatus(p.Fraction >= 0 && p.Fraction < 1 ? $"{p.Stage}  {(int)(p.Fraction * 100)}%" : p.Stage);
                bar.Text = p.Detail;
                bar.SetValue(p.Fraction);
            });
            try
            {
                // 토큰 만료가 가까우면 갱신
                if (!session.IsFresh)
                {
                    SetStatus("로그인 갱신 중…");
                    var renewed = await Auth.TryRestoreAsync(cfg.MsClientId, life.Token);
                    if (renewed == null) { session = null; UpdateAccount(); SetBusy(false); if (!await LoginAsync()) return; SetBusy(true, "준비 중…"); }
                    else session = renewed;
                }

                SetBusy(true, "설치 중…");
                var installer = new GameInstaller(cfg, progress, life.Token);
                var inst = await Task.Run(() => installer.RunAsync(), life.Token);

                SetStatus("모드 확인 중…");
                manifest = await ModSync.FetchAsync(cfg, life.Token);
                UpdateServerInfo();
                if (manifest == null)
                {
                    var r = MessageBox.Show(this, "서버 모드 목록을 받지 못했습니다.\n모드 없이 실행하면 서버에 접속할 수 없을 수 있어요.\n그래도 실행할까요?", "모드 목록 없음", MessageBoxButtons.YesNo, MessageBoxIcon.Warning);
                    if (r != DialogResult.Yes) return;
                }
                else
                {
                    if (manifest.FromCache) Log.Warn("오프라인: 저장된 모드 목록 사용");
                    var m = manifest;
                    await Task.Run(() => ModSync.SyncAsync(m, progress, life.Token), life.Token);
                }

                SetBusy(true, "실행 중…");
                SetStatus("마인크래프트를 시작합니다… 서버에 자동으로 접속해요");
                bar.Text = "";
                bar.SetValue(1);
                var started = DateTime.Now;
                var proc = GameLauncher.Start(session, cfg, settings, inst, manifest);
                await Task.Delay(1500);
                WindowState = FormWindowState.Minimized;
                await Task.Run(() => proc.WaitForExit());
                int code = proc.ExitCode;
                Log.Info("게임 종료 (exit " + code + ")");
                // 최소화된 창을 확실히 앞으로 (Windows 포커스 제한 우회: 잠깐 TopMost)
                Show();
                WindowState = FormWindowState.Normal;
                TopMost = true;
                Activate();
                BringToFront();
                TopMost = false;
                SetStatus("게임이 종료되었습니다 · 다시 하려면 플레이를 누르세요");
                if (code != 0)
                {
                    string when = (DateTime.Now - started).TotalSeconds < 30 ? "실행 직후 " : "";
                    if (MessageBox.Show(this, $"게임이 {when}비정상 종료되었습니다 (코드 {code}).\n로그 폴더를 열까요?", "게임 종료", MessageBoxButtons.YesNo, MessageBoxIcon.Warning) == DialogResult.Yes)
                        OpenFolder(Paths.Logs);
                }
            }
            catch (OperationCanceledException) { SetStatus("취소되었습니다"); }
            catch (Exception ex)
            {
                Log.Error("플레이 실패", ex);
                SetStatus("오류: " + ex.Message.Split('\n')[0]);
                MessageBox.Show(this, ex.Message + "\n\n자세한 내용은 설정 → 로그 폴더 열기에서 launcher.log 를 확인해 주세요.", "실행 실패", MessageBoxButtons.OK, MessageBoxIcon.Error);
            }
            finally
            {
                SetBusy(false);
                bar.Text = "";
                bar.SetValue(0);
            }
        }

        void OpenSettings()
        {
            using (var f = new SettingsForm(settings, session != null))
            {
                if (f.ShowDialog(this) != DialogResult.OK) return;
                if (f.LoggedOut) { TokenStore.Clear(); session = null; UpdateAccount(); }
                if (f.ModsReset) SetStatus("모드를 다음 플레이 때 다시 받습니다");
            }
        }

        public static void OpenFolder(string dir)
        {
            try { Directory.CreateDirectory(dir); Process.Start("explorer.exe", "\"" + dir + "\""); } catch { }
        }

        public static void OpenUrl(string url)
        {
            if (!(url.StartsWith("https://") || url.StartsWith("http://"))) return;
            try { Process.Start(new ProcessStartInfo(url) { UseShellExecute = true }); } catch { }
        }

        protected override void OnFormClosing(FormClosingEventArgs e)
        {
            if (busy && e.CloseReason == CloseReason.UserClosing &&
                MessageBox.Show(this, "설치 또는 실행 준비 중입니다. 정말 닫을까요?", "삐삐서버", MessageBoxButtons.YesNo, MessageBoxIcon.Question) != DialogResult.Yes)
            { e.Cancel = true; return; }
            life.Cancel();
            base.OnFormClosing(e);
        }
    }
}
