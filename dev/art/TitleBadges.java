import java.awt.*;
import java.awt.font.TextLayout;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/**
 * 칭호 명패: java -Djava.awt.headless=true dev/art/TitleBadges.java <texture dir> <preview dir>
 * big  title_<id>.png        = FRAMES cells (W x CELL) below each other, art in the top H px, the rest empty (room for the name below it)
 * small title_<id>_s.png     = one badge for chat / tab list / window cards, 30 px high (3x)
 */
public class TitleBadges {
    static final int W = 248, H = 80, CELL = 104, FRAMES = 12, SS = 4;
    static final String[] IDS = {"rich", "power", "warden", "sorrow", "ahamkara"};
    static final String[] TEXT = {"섬의 부호", "섬의 최강자", "최초의 파수꾼 사냥꾼", "최초로 왕좌를 꺾은 자", "최초로 소원을 이룬 자"};
    static final double CX = W / 2.0;
    static Graphics2D g;
    static double t;   // 0..1, loops

    // ---------------------------------------------------------------- brushes
    static Color c(int rgb, double a) { return new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) Math.round(255 * Math.clamp(a, 0, 1))); }
    static Color c(int rgb) { return c(rgb, 1); }
    static double wave(double phase) { return .5 + .5 * Math.sin(2 * Math.PI * (t + phase)); }
    static Path2D poly(double... p) { Path2D s = new Path2D.Double(); s.moveTo(p[0], p[1]); for (int i = 2; i < p.length; i += 2) s.lineTo(p[i], p[i + 1]); s.closePath(); return s; }
    static Shape mirror(Shape s) { return new AffineTransform(-1, 0, 0, 1, W, 0).createTransformedShape(s); }
    static Paint grad(double y0, double y1, int... rgb) {
        float[] f = new float[rgb.length]; Color[] k = new Color[rgb.length];
        for (int i = 0; i < f.length; i++) { f[i] = i / (float) (f.length - 1); k[i] = c(rgb[i]); }
        return new LinearGradientPaint(0, (float) y0, 0, (float) y1, f, k);
    }
    static void fill(Shape s, Paint p) { g.setPaint(p); g.fill(s); }
    static void line(Shape s, double w, Paint p) { g.setPaint(p); g.setStroke(new BasicStroke((float) w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_MITER, 6)); g.draw(s); }
    static void edged(Shape s, Paint fill, int edge) { line(s, 2.4, c(edge)); fill(s, fill); }
    static void glow(double x, double y, double r, int rgb, double a) {
        g.setPaint(new RadialGradientPaint((float) x, (float) y, (float) r, new float[]{0, .35f, 1}, new Color[]{c(rgb, a), c(rgb, a * .45), c(rgb, 0)}));
        g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
    }
    /** wide soft light that ends inside the picture */
    static void halo(double y, double rx, double ry, int rgb, double a) { AffineTransform o = g.getTransform(); g.translate(CX, y); g.scale(1, ry / rx); glow(0, 0, rx, rgb, a); g.setTransform(o); }
    static void star(double x, double y, double r, int rgb, double a) {
        if (a <= .02) return;
        glow(x, y, r * 1.1, rgb, a * .7);
        double k = r * .13;
        fill(poly(x, y - r, x + k, y - k, x + r, y, x + k, y + k, x, y + r, x - k, y + k, x - r, y, x - k, y - k), c(0xffffff, a));
    }
    static void gem(double x, double y, double w, double h, int light, int mid, int dark) {
        edged(poly(x, y - h, x + w, y, x, y + h, x - w, y), c(mid), 0x140a10);
        fill(poly(x, y - h, x + w, y, x, y), c(light)); fill(poly(x, y - h, x - w, y, x, y), c(mid));
        fill(poly(x, y + h, x + w, y, x, y), c(mid)); fill(poly(x, y + h, x - w, y, x, y), c(dark));
        fill(poly(x, y - h * .75, x - w * .45, y - h * .1, x - w * .1, y - h * .15), c(0xffffff, .75));
    }
    static Shape textShape(String s, double size, double cx, double cy) {
        Font f = new Font("Noto Sans KR", Font.BOLD, 100);
        Shape o = new TextLayout(s, f, g.getFontRenderContext()).getOutline(null);
        Rectangle2D b = o.getBounds2D();
        double k = size / 100;
        AffineTransform a = new AffineTransform(); a.translate(cx, cy); a.scale(k, k); a.translate(-b.getCenterX(), -b.getCenterY());
        return a.createTransformedShape(o);
    }
    static void text(String s, double size, double cx, double cy, Paint fill, int edge, int glow, double glowA) {
        Shape o = textShape(s, size, cx, cy);
        for (int i = 5; i > 0; i--) line(o, 2 + i * 2.2, c(glow, glowA * .16));
        line(o, size * .24, c(edge));
        fill(AffineTransform.getTranslateInstance(0, size * .06).createTransformedShape(o), c(edge));
        line(o, size * .035, fill);   // a little bolder
        fill(o, fill);
    }
    /** light band running over what is already painted inside the shape */
    static void shine(Shape area, double a, double phase) {
        double p = (t + phase) % 1 * 1.7 - .35, x = p * W;
        Shape old = g.getClip(); g.clip(area);
        g.setPaint(new LinearGradientPaint((float) x - 22, 0, (float) x + 22, 14, new float[]{0, .5f, 1}, new Color[]{c(0xffffff, 0), c(0xffffff, a), c(0xffffff, 0)}));
        g.fill(new Rectangle2D.Double(x - 70, 0, 140, H)); g.setClip(old);
    }
    static Shape plate(double x0, double y0, double y1, double cut) { double x1 = W - x0, m = (y0 + y1) / 2; return poly(x0 + cut, y0, x1 - cut, y0, x1, m, x1 - cut, y1, x0 + cut, y1, x0, m); }

    // ---------------------------------------------------------------- emblems (drawn around 0,0 inside about +-16)
    static void crown(boolean broken, int hi, int mid, int lo, int jewel) {
        Path2D s = broken ? poly(-17, 9, -20, -8, -10, 0, -6, -13, -2, -4, 1, -8, 3, -1, 7, -3, 11, 1, 19, -9, 17, 9)
                          : poly(-17, 9, -21, -9, -10, 0, 0, -15, 10, 0, 21, -9, 17, 9);
        edged(s, grad(-14, 10, hi, mid, lo), 0x1a0c08);
        fill(poly(-17, 9, -21, -9, -15, -3, -12, 9), c(0xffffff, .28));
        edged(new Rectangle2D.Double(-18, 7, 36, 6), grad(7, 13, hi, mid, lo), 0x1a0c08);
        if (!broken) { for (double[] q : new double[][]{{-21, -10}, {0, -16}, {21, -10}}) { edged(new Ellipse2D.Double(q[0] - 2.6, q[1] - 2.6, 5.2, 5.2), c(hi), 0x1a0c08); } }
        for (int i = -1; i <= 1; i++) gem(i * 11, 10, 2.6, 2.6, 0xffffff, jewel, 0x40102a);
        gem(0, 1, 3.6, 4.6, 0xffd0e0, jewel, 0x40102a);
    }
    static void sword(double x, double y, double angle, double len) {
        AffineTransform o = g.getTransform(); g.translate(x, y); g.rotate(Math.toRadians(angle));
        edged(poly(-4.5, 0, -4.5, -len + 9, 0, -len, 4.5, -len + 9, 4.5, 0), grad(-len, 0, 0xffffff, 0xaab4c4, 0x596274), 0x0c0a10);
        fill(poly(0, 0, 0, -len + 1, 3.8, -len + 9, 3.8, 0), c(0x39404f, .75));
        line(new Line2D.Double(0, -len + 12, 0, -3), 1.3, c(0xff3a2a, .9));
        edged(poly(-13, -2, -10, -5, 10, -5, 13, -2, 10, 3, -10, 3), grad(-5, 3, 0xffb347, 0xb0321c, 0x5c0f10), 0x0c0a10);
        edged(new Rectangle2D.Double(-2.4, 3, 4.8, 13), c(0x2a1518), 0x0c0a10); gem(0, 18, 3.6, 3.6, 0xffb0a0, 0xe02a20, 0x6a0a10);
        g.setTransform(o);
    }
    static void heart(double pulse) {
        glow(0, 0, 17 + 5 * pulse, 0x29dfeb, .55 + .35 * pulse);
        double k = 1 + .1 * pulse; AffineTransform o = g.getTransform(); g.scale(k, k);
        int[][] px = {{0, 1, 1, 0, 1, 1, 0}, {1, 3, 2, 1, 2, 2, 1}, {1, 2, 3, 2, 2, 2, 1}, {0, 1, 2, 2, 2, 1, 0}, {0, 0, 1, 2, 1, 0, 0}, {0, 0, 0, 1, 0, 0, 0}};
        int[] col = {0, 0x12909c, 0x35e4ee, 0xe8ffff};
        for (int pass = 0; pass < 2; pass++) for (int r = 0; r < 6; r++) for (int q = 0; q < 7; q++) if (px[r][q] > 0) {
            double x = -10.5 + q * 3, y = -8.5 + r * 3;
            fill(pass == 0 ? new Rectangle2D.Double(x - 1.4, y - 1.4, 5.8, 5.8) : new Rectangle2D.Double(x, y, 3.05, 3.05), c(pass == 0 ? 0x04141a : col[px[r][q]]));
        }
        g.setTransform(o);
    }
    /** one feather of the dragon's fan: root at 0,0, pointing up */
    static void feather(double len, double lit) {
        edged(poly(-3, 0, -8.5, -len * .55, -6, -len + 4, 0, -len, 6, -len + 4, 8.5, -len * .55, 3, 0), grad(-len, 0, 0xc8392f, 0x9a1f2c, 0x4e0f1e), 0x1c0610);
        for (int i = 1; i < 5; i++) { double y = -len * (.2 + i * .14); line(new Line2D.Double(0, y, -6, y - 4), .7, c(0x5a1020, .8)); line(new Line2D.Double(0, y, 6, y - 4), .7, c(0xe8705a, .5)); }
        line(new Line2D.Double(0, 0, 0, -len + 2), 1.8, c(0xe0a63c));
        double y = -len * .74;
        if (lit > .05) glow(0, y, 11, 0xffc23a, lit * .9);
        edged(poly(0, y - 7, 5.4, y, 0, y + 7, -5.4, y), c(0xe9b445), 0x2a1408);
        fill(poly(0, y - 4.6, 3.4, y, 0, y + 4.6, -3.4, y), c(0x2a1420)); fill(poly(0, y - 4.6, 3.4, y, 0, y + 4.6, -3.4, y), c(0xffdf6a, lit));
        fill(new Rectangle2D.Double(-.7, y - 3, 1.4, 6), c(0x180810));
    }

    // ---------------------------------------------------------------- the five badges
    static void rich() {
        halo(40, 122, 39, 0xffc83a, .4);
        for (int i = 0; i < 16; i++) {   // turning sun rays
            double a = (i + t) * Math.PI / 8, r = i % 2 == 0 ? 44 : 34;
            g.setPaint(new RadialGradientPaint((float) CX, 30, 46, new float[]{0, 1}, new Color[]{c(0xffe27a, .75), c(0xffc02a, 0)}));
            g.fill(poly(CX, 30, CX + r * Math.cos(a - .09), 30 + r * Math.sin(a - .09), CX + r * Math.cos(a + .09), 30 + r * Math.sin(a + .09)));
        }
        for (int side = 0; side < 2; side++) {   // gold laurel wings
            AffineTransform o = g.getTransform(); if (side == 1) { g.translate(W, 0); g.scale(-1, 1); }
            for (int i = 6; i >= 0; i--) {
                AffineTransform q = g.getTransform(); g.translate(45 - i * 4.6, 62 - i * 6.2); g.rotate(Math.toRadians(-66 + i * 9));
                edged(poly(0, 0, -5.4, -10, 0, -25 + i, 5.4, -10), grad(-24, 0, 0xfff4b0, 0xf0b52e, 0x8f560f), 0x3a1c06);
                fill(poly(0, -1, 0, -23 + i, 4.4, -10), c(0x8a4f0c, .5)); g.setTransform(q);
            }
            g.setTransform(o);
        }
        Shape out = plate(30, 29, 67, 13), in = plate(38, 34, 62, 9);
        edged(out, grad(29, 67, 0xfff7bf, 0xf3bd38, 0xa8660f, 0xffdc6a, 0x8a4f0c), 0x3a1c06);
        edged(in, grad(34, 62, 0x7a1020, 0x4a0818, 0x26040e), 0x5a2c06);
        for (int i = 0; i < 9; i++) for (int k = 0; k < 2; k++) glow(56 + i * 17, 41 + k * 14, 4, 0xff5a5a, .12);
        for (int s = -1; s <= 1; s += 2) {   // coins at the foot
            for (int i = 0; i < 4; i++) { double x = CX + s * (20 + i * 13), y = 68 + (i % 2) * 2.2;
                edged(new Ellipse2D.Double(x - 6.5, y - 4.2, 13, 8.4), grad(y - 4, y + 4, 0xfff2a0, 0xeab030, 0x9a5e10), 0x3a1c06); line(new Ellipse2D.Double(x - 3.8, y - 2.2, 7.6, 4.4), .9, c(0x9a5e10)); }
            gem(CX + s * (CX - 37), 48, 4.5, 6.5, 0xd8ffe8, 0x23c46a, 0x0a5a34);
        }
        gem(CX, 70, 8, 8.5, 0xffffff, 0x6fd8ff, 0x2a78c8);
        text(TEXT[0], 27, CX, 48, grad(35, 60, 0xffffff, 0xffef9a, 0xffc02c, 0xfff0a0), 0x3a1004, 0xffa82a, .9);
        shine(out, .75, 0);
        AffineTransform o = g.getTransform(); g.translate(CX, 19); g.scale(1.05, 1.05); crown(false, 0xfff6b8, 0xf2b730, 0x9a5a10, 0xe0204a); g.setTransform(o);
        double[][] sp = {{58, 26, 9, 0}, {190, 24, 8, .4}, {CX + 21, 8, 8, .7}, {92, 60, 6, .55}, {214, 60, 8, .2}, {30, 40, 7, .8}, {160, 34, 6, .1}, {CX - 22, 9, 6, .3}};
        for (double[] q : sp) { double a = Math.pow(wave(q[3]), 5); star(q[0], q[1], q[2] * (.5 + .5 * a), 0xffe88a, a); }
    }

    static void power() {
        halo(40, 122, 39, 0xe01a10, .4 + .15 * wave(0));
        Random r = new Random(5);
        for (int i = 0; i < 26; i++) {   // flames behind the plate
            double x = 34 + i * 7.2, ph = r.nextDouble(), h = 13 + 15 * Math.pow(wave(ph), 1.3) + (Math.abs(x - CX) < 40 ? 4 : 0), sway = 3 * Math.sin(2 * Math.PI * (t + ph));
            Path2D f = new Path2D.Double(); f.moveTo(x - 7, 38); f.quadTo(x - 6, 32 - h * .3, x + sway, 34 - h); f.quadTo(x + 6, 32 - h * .3, x + 7, 38); f.closePath();
            fill(f, new LinearGradientPaint(0, (float) (34 - h), 0, 38, new float[]{0, .45f, 1}, new Color[]{c(0xff2a10, .15), c(0xff4a14, .8), c(0xffc040, .95)}));
        }
        
        for (int s = 0; s < 2; s++) {   // black steel wings
            Shape[] w = {poly(52, 34, 20, 18, 30, 34, 4, 34, 24, 44, 8, 52, 28, 54, 18, 68, 46, 62), poly(52, 38, 34, 30, 38, 40, 20, 41, 34, 47, 26, 53, 50, 56)};
            for (int i = 0; i < 2; i++) { Shape q = s == 0 ? w[i] : mirror(w[i]); edged(q, i == 0 ? grad(18, 68, 0x5a6070, 0x23252e, 0x0c0c12) : grad(30, 56, 0x8c1a16, 0x4a0c10, 0x20060a), i == 0 ? 0x050408 : 0x9aa2b4); }
        }
        sword(99, 76, -43, 97); sword(W - 99, 76, 43, 97);
        Shape out = poly(40, 31, 100, 31, 108, 26, 140, 26, 148, 31, 208, 31, 216, 48, 206, 65, 146, 65, 124, 76, 102, 65, 42, 65, 32, 48);
        Shape in = poly(44, 36, 204, 36, 210, 48, 202, 60, 46, 60, 38, 48);
        edged(out, grad(26, 74, 0xe4e9f2, 0x7a8292, 0x2c303c, 0x8d95a6, 0x1c1e28), 0x050408);
        edged(in, grad(36, 60, 0x2a0a10, 0x120508, 0x2c080c), 0x050408);
        Shape old = g.getClip(); g.clip(in);
        for (int i = 0; i < 9; i++) {   // glowing cracks
            double x = 44 + i * 19.5, y = 38 + r.nextDouble() * 6; Path2D k = new Path2D.Double(); k.moveTo(x, y);
            for (int j = 0; j < 4; j++) k.lineTo(x += r.nextDouble() * 13 - 5, y += 5.5);
            line(k, 2.6, c(0xff2410, .25 + .25 * wave(i * .13))); line(k, .8, c(0xffa060, .5 + .4 * wave(i * .13)));
        }
        g.setClip(old);
        for (double x : new double[]{50, 198}) { edged(new Ellipse2D.Double(x - 2, 31.6, 4, 4), c(0xc8d0de), 0x050408); edged(new Ellipse2D.Double(x - 2, 60.6, 4, 4), c(0xc8d0de), 0x050408); }
        text(TEXT[1], 26, CX, 48.5, grad(35, 61, 0xffffff, 0xffe9dc, 0xff9a70, 0xff2f1c), 0x140206, 0xff2a14, .75 + .5 * wave(.2));
        shine(out, .5, .5);
        // horned crest
        for (int s = 0; s < 2; s++) { Shape h = poly(118, 25, 104, 22, 95, 11, 96, 1, 103, 11, 112, 15, 120, 16); edged(s == 0 ? h : mirror(h), grad(1, 25, 0xf4f0e8, 0x8a8f9c, 0x30323c), 0x050408); }
        edged(poly(CX, 7, CX + 11, 14, CX + 9, 26, CX, 32, CX - 9, 26, CX - 11, 14), grad(7, 32, 0x9aa2b2, 0x3a3e4a, 0x14151c), 0x050408);
        glow(CX, 19, 13, 0xff2a14, .5 + .4 * wave(.1)); gem(CX, 19, 5.5, 7.5, 0xffc0a0, 0xff3420, 0x7a0810);
        for (int i = 0; i < 16; i++) {   // embers
            double p = (t + r.nextDouble()) % 1, x = 24 + r.nextDouble() * 200 + 5 * Math.sin(6 * p + i), y = 40 - p * 38, a = Math.sin(Math.PI * p);
            glow(x, y, 4, 0xff5a1a, a * .7); fill(new Rectangle2D.Double(x - .9, y - .9, 1.8, 1.8), c(0xffd890, a));
        }
    }

    static void warden() {
        halo(40, 122, 39, 0x0fb6c4, .35);
        for (int i = 0; i < 2; i++) {   // sonic rings from the heart
            double p = (t + i * .5) % 1, a = (1 - p) * .6; line(new Ellipse2D.Double(CX - 16 - p * 78, 16 - 8 - p * 22, 32 + p * 156, 16 + p * 44), 1.8, c(0x4af0f8, a));
        }
        Random r = new Random(11);
        for (int s = 0; s < 2; s++) {   // horns: dark blocks, glowing rods like the boss
            Shape h = poly(74, 32, 56, 26, 44, 14, 40, 14, 40, 22, 50, 32, 60, 38), h2 = poly(60, 27, 58, 16, 63, 16, 68, 30);
            for (Shape q : new Shape[]{h, h2}) edged(s == 0 ? q : mirror(q), grad(10, 38, 0x2a5560, 0x12303a, 0x081a22), 0x02090d);
            double[][] rods = {{39, 1, 4.6, 14}, {57, 5, 4.2, 12}, {30, 14, 3.8, 11}};
            for (int i = 0; i < 3; i++) { double[] q = rods[i]; double x = s == 0 ? q[0] : W - q[0] - q[2], lit = .6 + .4 * wave(i * .3 + s * .1);
                glow(x + q[2] / 2, q[1] + q[3] / 2, 12, 0x2fe6f0, .55 * lit); edged(new Rectangle2D.Double(x, q[1], q[2], q[3]), grad(q[1], q[1] + q[3], 0xe8ffff, 0x4aeef6, 0x149aa8), 0x02090d); }
            if (s == 0) edged(poly(28, 24, 42, 22, 46, 34, 32, 32), c(0x12303a), 0x02090d); else edged(mirror(poly(28, 24, 42, 22, 46, 34, 32, 32)), c(0x12303a), 0x02090d);
        }
        for (int i = 0; i < 13; i++) {   // sculk drips
            double x = 28 + i * 16, h = 4 + r.nextDouble() * 9, w = 4 + r.nextInt(3) * 2; edged(new Rectangle2D.Double(x - w / 2, 62, w, h), grad(62, 72, 0x0f3440, 0x071a22), 0x02090d);
            if (i % 3 == 1) { glow(x, 62 + h, 6, 0x2fe6f0, .7 * wave(i * .17)); fill(new Rectangle2D.Double(x - 1.2, 61 + h, 2.4, 2.4), c(0xaaffff, .4 + .6 * wave(i * .17))); }
        }
        Path2D out = new Path2D.Double();   // blocky plate
        double[] p = {14, 38, 20, 38, 20, 33, 34, 33, 34, 30, 98, 30, 98, 27, 150, 27, 150, 30, 214, 30, 214, 33, 228, 33, 228, 38, 234, 38, 234, 58, 228, 58, 228, 63, 214, 63, 214, 66, 34, 66, 34, 63, 20, 63, 20, 58, 14, 58};
        out = poly(p); edged(out, grad(27, 66, 0x2c6b78, 0x14404c, 0x0a242e), 0x02090d);
        Shape in = poly(20, 40, 26, 40, 26, 36, 222, 36, 222, 40, 228, 40, 228, 56, 222, 56, 222, 60, 26, 60, 26, 56, 20, 56);
        edged(in, grad(36, 60, 0x06222c, 0x031218, 0x062028), 0x38b9c6);
        for (int i = 0; i < 46; i++) { double x = 22 + r.nextInt(68) * 3, y = 38 + r.nextInt(7) * 3; fill(new Rectangle2D.Double(x, y, 3, 3), c(i % 3 == 0 ? 0x0c4250 : 0x082c38, .8)); }
        for (int i = 0; i < 18; i++) { double x = 18 + r.nextInt(70) * 3, y = r.nextBoolean() ? 31.5 : 61.5, a = wave(r.nextDouble()); fill(new Rectangle2D.Double(x, y, 2.6, 2.6), c(0x3ce8f2, a)); }
        text(TEXT[2], 19.5, CX, 48.5, grad(38, 59, 0xffffff, 0xc8ffff, 0x4beaf4, 0x1cc0d0), 0x01161c, 0x1fdcea, .55 + .55 * wave(0));
        shine(in, .35, .3);
        // ribs around the heart
        for (int s = 0; s < 2; s++) for (int i = 0; i < 3; i++) { double y = 8 + i * 7; Shape b = poly(CX - 6, y + 1, CX - 17 + i, y - 3, CX - 22 + i * 2, y + 1, CX - 21 + i * 2, y + 6, CX - 17 + i, y + 2, CX - 6, y + 5); edged(s == 0 ? b : mirror(b), grad(y - 3, y + 6, 0xeee6c8, 0xb5a98a, 0x6a6452), 0x02090d); }
        AffineTransform o = g.getTransform(); g.translate(CX, 17); g.scale(1.12, 1.12); heart(Math.pow(wave(0), 3)); g.setTransform(o);
    }

    static void sorrow() {
        halo(40, 122, 39, 0x8a3ae0, .4);
        Random r = new Random(21);
        for (int layer = 0; layer < 2; layer++) {   // torn mourning cloth
            Path2D q = new Path2D.Double(); q.moveTo(26 + layer * 8, 40);
            q.lineTo(222 - layer * 8, 40);
            int n = 22; for (int i = 0; i <= n; i++) { double x = 224 - layer * 8 - i * (200 - layer * 16) / (double) n, sway = 2.2 * Math.sin(2 * Math.PI * (t + i * .09 + layer * .3)); q.lineTo(x + sway, i % 2 == 0 ? 67 + r.nextDouble() * 4 : 71 + r.nextDouble() * 8 - layer * 3); }
            q.closePath(); edged(q, layer == 0 ? grad(50, 80, 0x2a1244, 0x3c1a5e, 0x160824) : grad(50, 78, 0x4a2272, 0x6a349c, 0x2a1048), 0x0a0412);
        }
        for (int s = 0; s < 2; s++) {   // crystals
            double[][] k = {{26, 62, 15, 26, -16}, {38, 60, 11, 40, -7}, {16, 62, 9, 18, -34}, {49, 58, 9, 26, 6}};
            for (double[] q : k) { AffineTransform o = g.getTransform(); if (s == 1) { g.translate(W, 0); g.scale(-1, 1); } g.translate(q[0], q[1]); g.rotate(Math.toRadians(q[4])); double w = q[2] / 2, h = q[3];
                edged(poly(-w, 0, -w, -h * .7, 0, -h, w, -h * .7, w, 0), grad(-h, 0, 0xf0d8ff, 0xb070f0, 0x5a2a9a), 0x0a0412); fill(poly(0, 0, 0, -h, w, -h * .7, w, 0), c(0x3a1470, .5)); fill(poly(-w * .7, -2, -w * .7, -h * .66, -w * .2, -h * .8, -w * .2, -2), c(0xffffff, .3)); g.setTransform(o); }
            glow(s == 0 ? 36 : W - 36, 34, 22, 0xb060ff, .3 + .25 * wave(.2 + s * .3));
        }
        Shape out = poly(34, 32, 96, 32, 104, 28, 144, 28, 152, 32, 214, 32, 222, 40, 216, 48, 222, 57, 214, 65, 34, 65, 26, 57, 32, 48, 26, 40);
        Shape in = poly(37, 36, 211, 36, 216, 41, 211, 48, 216, 56, 211, 61, 37, 61, 32, 56, 37, 48, 32, 41);
        edged(out, grad(28, 65, 0xe9e2f4, 0x9a8cb4, 0x4a3c66, 0x8c7ca8, 0x2c2044), 0x0a0412);
        edged(in, grad(36, 61, 0x2a1240, 0x140722, 0x2a103e), 0x0a0412);
        Shape old = g.getClip(); g.clip(in);
        for (int i = 0; i < 7; i++) { double p = (t + i / 7.0) % 1, x = 40 + i * 28 + 8 * Math.sin(2 * Math.PI * (p + i * .3)); glow(x, 62 - p * 28, 11, 0x9a50f0, .3 * Math.sin(Math.PI * p)); }
        g.setClip(old);
        text(TEXT[3], 18.6, CX, 49, grad(39, 59, 0xffffff, 0xf2e0ff, 0xcf9cff, 0x9a5cf0), 0x12041e, 0xa050ff, .8);
        shine(out, .4, .6);
        // the broken crown, its snapped point floating beside it
        glow(CX, 16, 30, 0xb060ff, .45);
        AffineTransform o = g.getTransform(); g.translate(CX, 19); g.rotate(Math.toRadians(-7)); crown(true, 0xf4eefc, 0xa898c4, 0x4c3c6c, 0xb040ff); g.setTransform(o);
        o = g.getTransform(); g.translate(CX + 12, 5 + 1.8 * Math.sin(2 * Math.PI * t)); g.rotate(Math.toRadians(28 + 5 * Math.sin(2 * Math.PI * t))); edged(poly(-4, 5, -1, 1, 1, 4, 5, 3, 1, -8), grad(-8, 5, 0xf4eefc, 0xa898c4, 0x4c3c6c), 0x0a0412); g.setTransform(o);
        for (int i = 0; i < 3; i++) {   // falling tears
            double p = (t + i / 3.0) % 1, x = new double[]{70, CX, 178}[i], y = 60 + p * 17, a = Math.min(1, 3 * (1 - p)) * Math.min(1, p * 6); Path2D d = new Path2D.Double(); d.moveTo(x, y - 6); d.quadTo(x + 4.5, y + 1, x, y + 3); d.quadTo(x - 4.5, y + 1, x, y - 6);
            glow(x, y, 8, 0xc890ff, a * .6); fill(d, c(0xf0dcff, a));
        }
    }

    static void ahamkara() {
        halo(40, 122, 39, 0xe05a1a, .4);
        for (int i = 10; i >= 0; i--) {   // the fan, eyes lighting up one after another
            int k = i % 2 == 0 ? 5 - i / 2 : 5 + (i + 1) / 2; if (k > 10) continue;
            double a = (k - 5) * 13.5, lit = Math.pow(wave(-Math.abs(k - 5) * .1), 3);
            AffineTransform o = g.getTransform(); g.translate(CX + (k - 5) * 5.2, 50); g.rotate(Math.toRadians(a)); g.scale(1.02, 1); feather(46 + Math.abs(k - 5) * 2.6, lit); g.setTransform(o);
        }
        for (int s = 0; s < 2; s++) {   // bone claws over the ends
            Shape arm = poly(8, 40, 22, 34, 36, 36, 36, 62, 22, 64, 8, 58);
            edged(s == 0 ? arm : mirror(arm), grad(34, 64, 0xa8262c, 0x6a1420, 0x330a14), 0x1c0610);
            for (int i = 0; i < 3; i++) { double y = 37 + i * 9; Shape b = poly(30, y, 14, y - 2, 2, y + 3, 14, y + 5, 30, y + 6); edged(s == 0 ? b : mirror(b), grad(y - 2, y + 6, 0xf4e8cc, 0xc8b48c, 0x7a6748), 0x1c0610); }
        }
        Shape out = poly(26, 33, 40, 33, 40, 30, 208, 30, 208, 33, 222, 33, 222, 64, 208, 64, 208, 67, 40, 67, 40, 64, 26, 64);
        Shape in = poly(32, 37, 216, 37, 216, 60, 32, 60);
        edged(out, grad(30, 67, 0xffe9a0, 0xd99a30, 0x8a5418, 0xe0a63c, 0x6a3a10), 0x1c0610);
        edged(in, grad(37, 60, 0x3a0c1c, 0x1c0610, 0x3c0c18), 0x2a1006);
        for (int i = 0; i < 11; i++) { double x = 44 + i * 16; fill(poly(x, 61, x + 4, 63.5, x, 66, x - 4, 63.5), c(i % 2 == 0 ? 0xa8262c : 0x2c5ca0)); }
        Random r = new Random(8);
        for (int i = 0; i < 14; i++) {   // wishes: gold cubes rising
            double p = (t + r.nextDouble()) % 1, x = 16 + r.nextDouble() * 216, y = 72 - p * 62, a = Math.sin(Math.PI * p), k = 1.6 + r.nextDouble() * 1.6;
            AffineTransform o = g.getTransform(); g.translate(x, y); g.rotate(p * 3 + i); glow(0, 0, 7, 0xffb020, a * .6); fill(new Rectangle2D.Double(-k, -k, 2 * k, 2 * k), c(0xffd45a, a)); fill(new Rectangle2D.Double(-k, -k, 2 * k, k * .8), c(0xfff6c0, a)); g.setTransform(o);
        }
        text(TEXT[4], 18.8, CX, 48.8, grad(38, 59, 0xffffff, 0xfff0b8, 0xffc850, 0xff8a30), 0x240608, 0xff8a20, .85);
        shine(out, .5, .15);
        // bone brow with the wish stone
        for (int s = 0; s < 2; s++) { Shape h = poly(CX - 4, 31, CX - 20, 28, CX - 32, 18, CX - 24, 20, CX - 12, 20, CX - 4, 23); edged(s == 0 ? h : mirror(h), grad(18, 31, 0xf8eed4, 0xc8b48c, 0x7a6748), 0x1c0610); }
        double pulse = wave(.25); glow(CX, 24, 17 + 4 * pulse, 0xff8ae0, .5 + .35 * pulse); gem(CX, 24, 7, 9, 0xffffff, 0xff9ae6, 0xb03a9a);
    }

    static void paint(int i) { switch (i) { case 0 -> rich(); case 1 -> power(); case 2 -> warden(); case 3 -> sorrow(); default -> ahamkara(); } }

    // ---------------------------------------------------------------- small badge
    static final int[][] PLATE = {{0xfff2a8, 0xe8ac2c, 0x8a5010}, {0xdde3ee, 0x6a7284, 0x23262f}, {0x4ad8e2, 0x1f6d7a, 0x0a2a34}, {0xe6dcf6, 0x8a78ac, 0x3a2a58}, {0xffe49a, 0xd08e2a, 0x74420f}};
    static final int[][] FIELD = {{0x7a1020, 0x30050f}, {0x3c0c10, 0x100406}, {0x07303a, 0x03141a}, {0x34164e, 0x140722}, {0x5a1020, 0x240810}};
    static final int[][] LETTER = {{0xffffff, 0xffe98a, 0xffbc28}, {0xffffff, 0xffd8c4, 0xff5a38}, {0xffffff, 0xa8fbff, 0x2fd8e4}, {0xffffff, 0xecd4ff, 0xb478ff}, {0xffffff, 0xffeaa8, 0xffb040}};
    static BufferedImage small(int i) {
        double size = 17.5;
        g = new BufferedImage(1, 1, 2).createGraphics();
        double tw = textShape(TEXT[i], size, 0, 0).getBounds2D().getWidth();
        int w = (int) Math.ceil(tw + 46), h = 30;
        t = .25;
        return render(w, h, () -> {
            edged(poly(10, 3.5, w - 9, 3.5, w - 2, 15, w - 9, 26.5, 10, 26.5), grad(3, 27, PLATE[i]), 0x0c0608);
            fill(poly(12, 6.5, w - 10.5, 6.5, w - 5.5, 15, w - 10.5, 23.5, 12, 23.5), grad(6, 24, FIELD[i]));
            g.setPaint(new LinearGradientPaint(20, 0, w, 0, new float[]{0, .5f, 1}, new Color[]{c(LETTER[i][2], 0), c(LETTER[i][2], .28), c(LETTER[i][2], 0)})); g.fill(new Rectangle2D.Double(20, 7, w - 28, 16));
            text(TEXT[i], size, 30 + tw / 2, 15.2, grad(7, 24, LETTER[i]), 0x0c0406, LETTER[i][2], .25);
            AffineTransform o = g.getTransform(); g.translate(14, 15);
            switch (i) {
                case 0 -> { g.scale(.62, .68); g.translate(0, 1); crown(false, 0xfff6b8, 0xf2b730, 0x9a5a10, 0xe0204a); }
                case 1 -> { g.scale(.42, .42); sword(-17, 19, 42, 52); sword(17, 19, -42, 52); }
                case 2 -> { g.scale(.95, .95); heart(.5); }
                case 3 -> { g.scale(.62, .74); g.rotate(-.12); crown(true, 0xf4eefc, 0xa898c4, 0x4c3c6c, 0xb040ff); }
                default -> { for (int k : new int[]{-2, 2, -1, 1, 0}) { AffineTransform q = g.getTransform(); g.translate(0, 12); g.rotate(Math.toRadians(k * 27)); g.scale(.46, .5); feather(44, 1); g.setTransform(q); } g.scale(.6, .6); gem(0, 14, 6, 7, 0xffffff, 0xff9ae6, 0xb03a9a); }
            }
            g.setTransform(o);
        });
    }

    static BufferedImage render(int w, int h, Runnable paint) {
        BufferedImage big = new BufferedImage(w * SS, h * SS, BufferedImage.TYPE_INT_ARGB_PRE);
        g = big.createGraphics(); g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON); g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); g.scale(SS, SS);
        paint.run();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int[] s = new int[4];
            for (int j = 0; j < SS; j++) for (int i = 0; i < SS; i++) { int[] q = big.getRaster().getPixel(x * SS + i, y * SS + j, (int[]) null); for (int k = 0; k < 4; k++) s[k] += q[k]; }
            if (s[3] == 0) continue;
            int a = s[3] / (SS * SS); if (a == 0) continue;
            out.setRGB(x, y, a << 24 | Math.min(255, s[0] * 255 / s[3]) << 16 | Math.min(255, s[1] * 255 / s[3]) << 8 | Math.min(255, s[2] * 255 / s[3]));
        }
        return out;
    }

    public static void main(String[] a) throws Exception {
        File tex = new File(a[0]), pre = new File(a[1]); tex.mkdirs(); pre.mkdirs();
        BufferedImage sheet = new BufferedImage(3 * W * 2 + 60, 5 * (H * 2 + 20) + 20, 1); Graphics2D q = sheet.createGraphics(); q.setColor(new Color(0x5f7f8f)); q.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        for (int i = 0; i < IDS.length; i++) {
            BufferedImage strip = new BufferedImage(W, CELL * FRAMES, BufferedImage.TYPE_INT_ARGB);
            for (int f = 0; f < FRAMES; f++) {
                t = f / (double) FRAMES; int id = i; BufferedImage m = render(W, H, () -> paint(id));
                strip.getRaster().setRect(0, f * CELL, m.getRaster());
                strip.setRGB(W - 1, f * CELL, strip.getRGB(W - 1, f * CELL) | 0x01000000);   // keeps every frame the same width in the font
                if (f == 0 || f == 5) q.drawImage(m, 20 + (f == 0 ? 0 : 1) * (W * 2 + 10), 20 + i * (H * 2 + 20), W * 2, H * 2, null);
            }
            ImageIO.write(strip, "png", new File(tex, "title_" + IDS[i] + ".png"));
            BufferedImage s = small(i); if (s.getWidth() > 256) throw new IllegalStateException("too wide " + s.getWidth());
            ImageIO.write(s, "png", new File(tex, "title_" + IDS[i] + "_s.png")); System.out.println(IDS[i] + " small " + s.getWidth());
            q.drawImage(s, 40 + 2 * (W * 2 + 10), 70 + i * (H * 2 + 20), s.getWidth() * 3 / 2, 45, null);
        }
        ImageIO.write(sheet, "png", new File(pre, "title_badges.png"));
    }
}
