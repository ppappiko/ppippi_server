package dev.pipi.life;

import java.util.Arrays;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The south wall of the 주식장: a candle chart for each of the six companies (3 x 2, 16 blocks wide each), one candle a minute, the last BARS minutes.
 * Red = the price rose, blue = it fell. Seen from the north: x falls towards the right, so time runs towards smaller x.
 */
final class StockWall {
    static final int BARS = 40;
    static final float LEFT = 105, CELL = 16, WIDE = 12.4f, LOW = .35f, TALL = 4.3f, STEP = WIDE / BARS;
    private static final float FACE = 126;
    private static final class Chart { TextDisplay head, high, low, now; BlockDisplay line; final BlockDisplay[] body = new BlockDisplay[BARS], wick = new BlockDisplay[BARS]; }
    private final Chart[] charts = new Chart[6];
    private static final Material[] ICON = {Material.ANVIL, Material.WHEAT, Material.DIAMOND_PICKAXE, Material.BONE, Material.BREWING_STAND, Material.DRAGON_EGG};
    private TextDisplay news;

    /** Left end and floor of a chart. */
    static float left(int i) { return LEFT - i % 3 * CELL - .75f; }
    static float floor(int i) { return i < 3 ? 46.05f : 40.1f; }
    static float height(double price, int lo, int hi) { return LOW + (hi == lo ? .5f : (float) ((price - lo) / (hi - lo))) * (TALL - LOW); }
    /** Lowest and highest price of the bars on show. */
    static int[] range(List<int[]> bars) { int lo = Integer.MAX_VALUE, hi = 0; for (int[] b : bars) { lo = Math.min(lo, b[2]); hi = Math.max(hi, b[1]); } return new int[]{lo, hi}; }
    static List<int[]> shown(List<int[]> all) { return all.subList(Math.max(0, all.size() - BARS), all.size()); }

    static Transformation box(float x, float y, float w, float h) { return new Transformation(new Vector3f(x, y, 0), new Quaternionf(), new Vector3f(w, h, .02f), new Quaternionf()); }
    static Transformation body(int[] b, int k, int lo, int hi) {
        float a = height(b[0], lo, hi), c = height(b[3], lo, hi);
        return box(-(k + .86f) * STEP, Math.min(a, c) - .02f, STEP * .72f, Math.abs(a - c) + .04f);
    }
    static Transformation wick(int[] b, int k, int lo, int hi) { float a = height(b[2], lo, hi); return box(-(k + .5f) * STEP - .025f, a, .05f, height(b[1], lo, hi) - a + .01f); }

    void spawn(Casino hall, World w) {
        for (int i = 0; i < charts.length; i++) {
            Chart c = charts[i] = new Chart();
            float x = left(i), y = floor(i);
            block(hall, w, x, y, .03f, Material.GRAY_CONCRETE, box(-14.75f, 0, 15, 5.8f));
            block(hall, w, x, y, .06f, Material.BLACK_CONCRETE, box(-14.67f, .08f, 14.84f, 5.64f));
            for (int k = 0; k < 4; k++) block(hall, w, x, y, .08f, Material.GRAY_CONCRETE, box(-WIDE, LOW + k * (TALL - LOW) / 3, WIDE, .02f));
            c.line = block(hall, w, x, y, .10f, Material.YELLOW_CONCRETE, box(-WIDE, 1, WIDE, 0));
            for (int k = 0; k < BARS; k++) { c.wick[k] = block(hall, w, x, y, .13f, Material.REDSTONE_BLOCK, box(0, 1, 0, 0)); c.body[k] = block(hall, w, x, y, .16f, Material.REDSTONE_BLOCK, box(0, 1, 0, 0)); }
            c.head = hall.text(new Location(w, x - 7.9, y + 4.66, FACE - .1, 180, 0), 3.8f, "");
            ItemStack icon = new ItemStack(ICON[i]);
            hall.prop(new Location(w, x - .75, y + 5.12, FACE - .2, 180, 0), ItemDisplay.class, d -> { d.setItemStack(icon); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI); d.setBrightness(new Display.Brightness(15, 15)); d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(1, 1, .05f), new Quaternionf())); });
            c.high = hall.text(new Location(w, x - 13.55, y + TALL - .2, FACE - .1, 180, 0), 1.7f, "");
            c.low = hall.text(new Location(w, x - 13.55, y + LOW - .2, FACE - .1, 180, 0), 1.7f, "");
            c.now = hall.text(new Location(w, x - 13.55, y + 2, FACE - .2, 180, 0), 1.8f, "");
        }
        hall.text(new Location(w, 51, 42.6, FACE - .06, 180, 0), 2.5f, "§6§l그래프 보는 법\n\n§c빨강§f 올랐어요\n§9파랑§f 내렸어요\n§7막대 하나 = 1분\n§7얇은 선 = 고가와 저가\n§e노란 줄 = 지금 가격\n\n§f벽을 우클릭해서 거래");
        news = hall.text(new Location(w, 111.5, 41.6, FACE - .06, 180, 0), 2.4f, "");
        news.setLineWidth(165);
    }
    private static BlockDisplay block(Casino hall, World w, float x, float y, float out, Material what, Transformation shape) {
        return hall.prop(new Location(w, x, y, FACE - out), BlockDisplay.class, d -> { d.setBlock(what.createBlockData()); d.setBrightness(new Display.Brightness(15, 15)); d.setTransformation(shape); });
    }

    void update(StockExchange stocks) {
        for (int i = 0; i < charts.length; i++) {
            Chart c = charts[i];
            if (c == null || !c.head.isValid()) continue;
            var company = stocks.market.list[i];
            List<int[]> bars = shown(List.copyOf(company.history));
            int[] r = range(bars);
            float y = floor(i);
            for (int k = 0; k < BARS; k++) {
                if (k >= bars.size()) { move(c.body[k], box(-(k + .5f) * STEP, LOW, 0, 0)); move(c.wick[k], box(-(k + .5f) * STEP, LOW, 0, 0)); continue; }
                int[] b = bars.get(k);
                var paint = (b[3] >= b[0] ? Material.REDSTONE_BLOCK : Material.LIGHT_BLUE_CONCRETE).createBlockData();
                c.body[k].setBlock(paint); c.wick[k].setBlock(paint);
                move(c.body[k], body(b, k, r[0], r[1])); move(c.wick[k], wick(b, k, r[0], r[1]));
            }
            float now = height(company.shown(), r[0], r[1]);
            move(c.line, box(-WIDE, now - .015f, WIDE, .03f));
            c.now.teleport(new Location(c.now.getWorld(), left(i) - 13.55, y + now - .2, FACE - .2, 180, 0));
            c.now.setText("§e§l" + TownSystems.fmt(company.shown()));
            boolean top = now > TALL - .5f, bottom = now < LOW + .5f;                              // the price of now goes before the ends of the scale
            c.high.setText(top ? "" : "§7" + TownSystems.fmt(r[1])); c.low.setText(bottom ? "" : "§7" + TownSystems.fmt(r[0]));
            c.head.setText("§f§l" + company.name + " §e" + TownSystems.fmt(company.shown()) + " " + (company.crisis > 0 ? "§c§l위기 " + company.crisis + "분" : stocks.changeText(i)));
        }
        if (news != null && news.isValid()) {
            List<String> all = stocks.news();
            news.setText("§6§l주식 소식\n\n" + (all.isEmpty() ? "§7아직 소식이 없어요" : "§f" + String.join("\n\n§7", all.subList(0, Math.min(3, all.size())))));
        }
    }
    private static void move(BlockDisplay d, Transformation to) { d.setInterpolationDelay(0); d.setInterpolationDuration(12); d.setTransformation(to); }
    void clear() { Arrays.fill(charts, null); news = null; }
}
