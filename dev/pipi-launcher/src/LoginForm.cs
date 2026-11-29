using System;
using System.Drawing;
using System.Threading;
using System.Windows.Forms;

namespace PipiLauncher
{
    /// <summary>
    /// Microsoft 공식 로그인(디바이스 코드). 런처는 코드만 보여 주고, 사용자는 microsoft.com 공식 페이지에서 직접 로그인한다.
    /// </summary>
    class LoginForm : Form
    {
        readonly ServerConfig cfg;
        readonly DeviceCodeInfo info;
        readonly CancellationTokenSource cts = new CancellationTokenSource();
        readonly Label wait = new Label();
        public Session Result;
        public Exception Error;

        public LoginForm(ServerConfig cfg, DeviceCodeInfo info)
        {
            this.cfg = cfg;
            this.info = info;
            SuspendLayout();
            AutoScaleDimensions = new SizeF(96F, 96F);
            AutoScaleMode = AutoScaleMode.Dpi;
            Text = "Microsoft 로그인";
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.CenterParent;
            ClientSize = new Size(460, 320);
            BackColor = Theme.Panel;
            ForeColor = Theme.Text;
            Font = Theme.F(10f);
            ShowInTaskbar = false;
            Theme.MakeDraggable(this, this);

            var title = new Label { Text = "Microsoft 계정으로 로그인", Font = Theme.F(14f, FontStyle.Bold), ForeColor = Theme.Accent, AutoSize = true, Location = new Point(24, 20) };
            Theme.MakeDraggable(title, this);
            var guide = new Label
            {
                Text = "1. 열린 브라우저(microsoft.com/link)에 아래 코드를 입력하세요.\n2. Microsoft 계정으로 로그인하고 '허용'을 누르세요.\n비밀번호는 런처가 아닌 Microsoft 공식 페이지에만 입력합니다.",
                ForeColor = Theme.Dim, Location = new Point(24, 58), Size = new Size(412, 64),
            };
            var code = new Label
            {
                Text = info.UserCode, Font = new Font("Consolas", 28f, FontStyle.Bold), ForeColor = Theme.Text, BackColor = Theme.PanelHi,
                TextAlign = ContentAlignment.MiddleCenter, Bounds = new Rectangle(24, 128, 412, 70),
            };
            var copy = Theme.MakeButton("코드 복사", Theme.Accent, Color.FromArgb(0x2a, 0x1e, 0x05));
            copy.SetBounds(24, 212, 130, 38);
            copy.Click += (s, e) => { CopyCode(); wait.Text = "코드를 복사했어요. 브라우저에 붙여 넣으세요."; };
            var open = Theme.MakeButton("브라우저 열기", Theme.PanelHi, Theme.Text);
            open.SetBounds(164, 212, 130, 38);
            open.Click += (s, e) => MainForm.OpenUrl(info.VerificationUri);
            var cancel = Theme.MakeButton("취소", Theme.PanelHi, Theme.Text);
            cancel.SetBounds(306, 212, 130, 38);
            cancel.Click += (s, e) => { cts.Cancel(); Close(); };
            wait.SetBounds(24, 266, 412, 40);
            wait.ForeColor = Theme.Dim;
            wait.Text = "로그인을 기다리는 중…";

            Controls.AddRange(new Control[] { title, guide, code, copy, open, cancel, wait });
            ResumeLayout(false);
        }

        void CopyCode()
        {
            try { Clipboard.SetText(info.UserCode); } catch { }
        }

        protected override async void OnShown(EventArgs e)
        {
            base.OnShown(e);
            CopyCode();
            MainForm.OpenUrl(info.VerificationUri);
            try
            {
                Result = await Auth.CompleteDeviceCodeAsync(cfg.MsClientId, info, cts.Token);
                DialogResult = DialogResult.OK;
            }
            catch (OperationCanceledException) { }
            catch (Exception ex) { Error = ex; }
            if (!IsDisposed) Close();
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            using (var p = new Pen(Theme.Accent, 2)) e.Graphics.DrawRectangle(p, 1, 1, ClientSize.Width - 2, ClientSize.Height - 2);
        }

        protected override void OnFormClosing(FormClosingEventArgs e) { cts.Cancel(); base.OnFormClosing(e); }
    }
}
