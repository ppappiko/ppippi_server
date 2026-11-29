using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Runtime.InteropServices;
using System.Windows.Forms;

namespace PipiLauncher
{
    static class Theme
    {
        public static readonly Color Bg = Color.FromArgb(0x1b, 0x1f, 0x2a);
        public static readonly Color Panel = Color.FromArgb(0x25, 0x2b, 0x3a);
        public static readonly Color PanelHi = Color.FromArgb(0x30, 0x37, 0x4a);
        public static readonly Color Accent = Color.FromArgb(0xff, 0xcc, 0x33);
        public static readonly Color Accent2 = Color.FromArgb(0xff, 0x9f, 0x1c);
        public static readonly Color Text = Color.FromArgb(0xf2, 0xf2, 0xf2);
        public static readonly Color Dim = Color.FromArgb(0x9a, 0xa3, 0xb5);
        public static readonly Color Danger = Color.FromArgb(0xff, 0x6b, 0x6b);

        public static Font F(float size, FontStyle st = FontStyle.Regular) => new Font("Malgun Gothic", size, st, GraphicsUnit.Point);

        public static Button MakeButton(string text, Color bg, Color fg, float size = 10f)
        {
            var b = new Button
            {
                Text = text, FlatStyle = FlatStyle.Flat, BackColor = bg, ForeColor = fg,
                Font = F(size, FontStyle.Bold), Cursor = Cursors.Hand, UseVisualStyleBackColor = false, TabStop = false,
            };
            b.FlatAppearance.BorderSize = 0;
            b.FlatAppearance.MouseOverBackColor = ControlPaint.Light(bg, 0.15f);
            b.FlatAppearance.MouseDownBackColor = ControlPaint.Dark(bg, 0.05f);
            return b;
        }

        // ── 테두리 없는 창 드래그
        [DllImport("user32.dll")] static extern bool ReleaseCapture();
        [DllImport("user32.dll")] static extern IntPtr SendMessage(IntPtr h, int msg, int w, int l);
        public static void MakeDraggable(Control c, Form f)
        {
            c.MouseDown += (s, e) =>
            {
                if (e.Button != MouseButtons.Left) return;
                ReleaseCapture();
                SendMessage(f.Handle, 0xA1 /*WM_NCLBUTTONDOWN*/, 2 /*HTCAPTION*/, 0);
            };
        }
    }

    /// <summary>
    /// 삐삐서버 마스코트 '삐삐' (오리지널 픽셀 병아리). tools/make-icon.mjs 와 같은 도안.
    /// </summary>
    static class Mascot
    {
        public static readonly string[] Grid =
        {
            "......yYYy......",
            ".......YY.......",
            "....YYYYYYYY....",
            "...YYYYYYYYYY...",
            "..YYYYYYYYYYYY..",
            "..YYKKYYYYKKYY..",
            "..YYKWYYYYKWYY..",
            "..YPPYOOOOYPPY..",
            "..YYYYYOOYYYYY..",
            "..yYYYYYYYYYYy..",
            ".yyYYYYYYYYYYyy.",
            ".yyYYYYYYYYYYyy.",
            "..yYYYYYYYYYYy..",
            "...yyYYYYYYyy...",
            "....OO....OO....",
            "...OOO....OOO...",
        };

        public static Color? ColorOf(char c)
        {
            switch (c)
            {
                case 'Y': return Color.FromArgb(0xff, 0xd2, 0x3f);
                case 'y': return Color.FromArgb(0xf0, 0xb0, 0x10);
                case 'O': return Color.FromArgb(0xff, 0x8c, 0x1a);
                case 'K': return Color.FromArgb(0x22, 0x22, 0x22);
                case 'W': return Color.White;
                case 'P': return Color.FromArgb(0xff, 0x9a, 0xa2);
                default: return null;
            }
        }

        static bool Filled(int x, int y) => y >= 0 && y < 16 && x >= 0 && x < 16 && Grid[y][x] != '.';

        public static void Draw(Graphics g, int ox, int oy, int px)
        {
            var outline = new SolidBrush(Color.FromArgb(0x4a, 0x32, 0x10));
            for (int y = -1; y <= 16; y++)
                for (int x = -1; x <= 16; x++)
                {
                    if (Filled(x, y)) continue;
                    if (Filled(x - 1, y) || Filled(x + 1, y) || Filled(x, y - 1) || Filled(x, y + 1))
                        g.FillRectangle(outline, ox + x * px, oy + y * px, px, px);
                }
            for (int y = 0; y < 16; y++)
                for (int x = 0; x < 16; x++)
                {
                    var c = ColorOf(Grid[y][x]);
                    if (c == null) continue;
                    using (var b = new SolidBrush(c.Value)) g.FillRectangle(b, ox + x * px, oy + y * px, px, px);
                }
            outline.Dispose();
        }
    }

    /// <summary>둥근 모서리 진행 바 (텍스트 포함)</summary>
    class PipiProgress : Control
    {
        double value = 0;
        bool indeterminate;
        readonly Timer anim = new Timer { Interval = 30 };
        int phase;

        public PipiProgress()
        {
            DoubleBuffered = true;
            SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.UserPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
            anim.Tick += (s, e) => { phase = (phase + 6) % 2000; Invalidate(); };
            Font = Theme.F(9f);
        }

        public void SetValue(double v)
        {
            indeterminate = v < 0;
            anim.Enabled = indeterminate && Visible;
            value = Math.Max(0, Math.Min(1, v));
            Invalidate();
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            using (var bg = new SolidBrush(Theme.PanelHi)) using (var p = Round(r, Height / 2)) g.FillPath(bg, p);
            Rectangle fill;
            if (indeterminate)
            {
                int w = Math.Max(Height, Width / 4);
                int x = (int)(phase / 2000.0 * (Width + w)) - w;
                fill = new Rectangle(Math.Max(0, x), 0, Math.Min(w, Width - Math.Max(0, x)) - 1, Height - 1);
            }
            else fill = new Rectangle(0, 0, (int)((Width - 1) * value), Height - 1);
            if (fill.Width > 2)
            {
                g.SetClip(Round(r, Height / 2));
                using (var br = new LinearGradientBrush(new Rectangle(0, 0, Width, Height), Theme.Accent, Theme.Accent2, 0f))
                using (var p = Round(fill, Height / 2)) g.FillPath(br, p);
                g.ResetClip();
            }
            if (!string.IsNullOrEmpty(Text))
                TextRenderer.DrawText(g, Text, Font, r, Theme.Text, TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis);
        }

        protected override void OnTextChanged(EventArgs e) { base.OnTextChanged(e); Invalidate(); }

        public static GraphicsPath Round(Rectangle r, int radius)
        {
            int d = Math.Max(1, Math.Min(radius * 2, Math.Min(r.Width, r.Height)));
            var p = new GraphicsPath();
            p.AddArc(r.X, r.Y, d, d, 180, 90);
            p.AddArc(r.Right - d, r.Y, d, d, 270, 90);
            p.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90);
            p.AddArc(r.X, r.Bottom - d, d, d, 90, 90);
            p.CloseFigure();
            return p;
        }

        protected override void Dispose(bool disposing) { if (disposing) anim.Dispose(); base.Dispose(disposing); }
    }
}
