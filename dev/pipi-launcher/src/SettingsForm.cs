using System;
using System.Drawing;
using System.Windows.Forms;

namespace PipiLauncher
{
    class SettingsForm : Form
    {
        readonly UserSettings settings;
        readonly TrackBar ram = new TrackBar();
        readonly Label ramLabel = new Label();
        public bool LoggedOut, ModsReset;

        public SettingsForm(UserSettings settings, bool loggedIn)
        {
            this.settings = settings;
            SuspendLayout();
            AutoScaleDimensions = new SizeF(96F, 96F);
            AutoScaleMode = AutoScaleMode.Dpi;
            Text = "설정";
            FormBorderStyle = FormBorderStyle.None;
            StartPosition = FormStartPosition.CenterParent;
            ClientSize = new Size(440, 360);
            BackColor = Theme.Panel;
            ForeColor = Theme.Text;
            Font = Theme.F(10f);
            ShowInTaskbar = false;
            Theme.MakeDraggable(this, this);

            var title = new Label { Text = "⚙ 설정", Font = Theme.F(14f, FontStyle.Bold), ForeColor = Theme.Accent, AutoSize = true, Location = new Point(24, 18) };
            Theme.MakeDraggable(title, this);

            var ramTitle = new Label { Text = "게임 메모리(RAM)", AutoSize = true, Location = new Point(24, 64) };
            int maxSteps = Math.Max(2, UserSettings.MaxRam() / 512);
            ram.Minimum = 2;                // 1GB
            ram.Maximum = maxSteps;
            ram.TickFrequency = 2;
            ram.SmallChange = 1;
            ram.LargeChange = 2;
            ram.Value = Math.Max(ram.Minimum, Math.Min(ram.Maximum, settings.RamMb / 512));
            ram.SetBounds(20, 88, 330, 45);
            ram.BackColor = Theme.Panel;
            ram.ValueChanged += (s, e) => UpdateRam();
            ramLabel.SetBounds(356, 92, 70, 24);
            ramLabel.Font = Theme.F(11f, FontStyle.Bold);
            ramLabel.ForeColor = Theme.Accent;
            var ramHint = new Label { Text = $"PC 메모리 {UserSettings.PhysicalRamMb() / 1024.0:0.#}GB · 권장 4~6GB", ForeColor = Theme.Dim, AutoSize = true, Location = new Point(24, 134) };
            UpdateRam();

            Button B(string t, int x, int y, Action a)
            {
                var b = Theme.MakeButton(t, Theme.PanelHi, Theme.Text, 9.5f);
                b.SetBounds(x, y, 190, 36);
                b.Click += (s, e) => a();
                Controls.Add(b);
                return b;
            }
            B("게임 폴더 열기", 24, 172, () => MainForm.OpenFolder(Paths.GameDir));
            B("로그 폴더 열기", 226, 172, () => MainForm.OpenFolder(Paths.Root));
            B("모드 다시 받기", 24, 216, () =>
            {
                if (MessageBox.Show(this, "모드를 지우고 다음 플레이 때 다시 받을까요?", "모드 다시 받기", MessageBoxButtons.YesNo, MessageBoxIcon.Question) != DialogResult.Yes) return;
                ModSync.ResetMods();
                ModsReset = true;
                MessageBox.Show(this, "완료! 다음 플레이 때 다시 받습니다.", "모드 다시 받기");
            });
            var logout = B("로그아웃", 226, 216, () =>
            {
                if (MessageBox.Show(this, "로그아웃할까요?\n저장된 로그인 정보가 이 PC에서 삭제됩니다.", "로그아웃", MessageBoxButtons.YesNo, MessageBoxIcon.Question) != DialogResult.Yes) return;
                LoggedOut = true;
                Save();
            });
            logout.Enabled = loggedIn;

            var save = Theme.MakeButton("저장", Theme.Accent, Color.FromArgb(0x2a, 0x1e, 0x05), 10.5f);
            save.SetBounds(226, 300, 92, 38);
            save.Click += (s, e) => Save();
            var cancel = Theme.MakeButton("취소", Theme.PanelHi, Theme.Text, 10.5f);
            cancel.SetBounds(324, 300, 92, 38);
            cancel.Click += (s, e) => { DialogResult = DialogResult.Cancel; Close(); };
            var ver = new Label { Text = "삐삐서버 런처 v1.0", ForeColor = Theme.Dim, AutoSize = true, Location = new Point(24, 312) };

            Controls.AddRange(new Control[] { title, ramTitle, ram, ramLabel, ramHint, save, cancel, ver });
            ResumeLayout(false);
        }

        void UpdateRam() => ramLabel.Text = (ram.Value * 512 / 1024.0).ToString("0.#") + "GB";

        void Save()
        {
            settings.RamMb = ram.Value * 512;
            try { settings.Save(); } catch (Exception e) { Log.Warn("설정 저장 실패: " + e.Message); }
            DialogResult = DialogResult.OK;
            Close();
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            using (var p = new Pen(Theme.Accent, 2)) e.Graphics.DrawRectangle(p, 1, 1, ClientSize.Width - 2, ClientSize.Height - 2);
        }
    }
}
