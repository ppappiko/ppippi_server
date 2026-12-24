package dev.pipi.life;

import java.util.*;
import java.util.random.RandomGenerator;

/**
 * 주식장 rules without any Bukkit: six companies, one step a minute. Every step multiplies a price by something that is 1 on average (random walk, news,
 * the all-or-nothing crisis of the riskiest company), so nobody can earn from a pattern and gold does not grow by itself; it only changes hands with luck.
 *   소문: the price jumps at once with the rumour; RESOLVE minutes later it proves true (60%, on in the same way) or false (40%, back and further).
 *   위기: only the last company; after CRISIS minutes it is delisted (50%, shares worth nothing, a new company takes its place) or doubles (50%).
 *   A price 5 times over / under its start is split 1 -> 5 / merged 5 -> 1, which changes no one's worth (left-over shares are paid out).
 */
final class StockMarket {
    static final int KEEP = 480, RESOLVE = 3, CRISIS = 5, RISKY = 5;
    static final String[] RISK = {"안정", "안정", "보통", "보통", "위험", "매우 위험"};
    static final double[] SIGMA = {.004, .005, .009, .010, .018, .030}, NEWS = {.04, .05, .09, .10, .17, .25};
    private static final double[] BASE = {10000, 5000, 20000, 8000, 3000, 1000};
    private static final String[] NAMES = {"삐삐대장간", "별빛농장", "광산조합", "펫모아", "연금술연구소", "용둥지탐험대"};
    static final String[] NEWCOMERS = {"용둥지탐험대", "심해보물단", "하늘섬개발", "고대유물상회", "번개마차", "유령선해운", "폭죽공방", "구름목장"};
    /** per company: good rumours, bad rumours */
    private static final String[][][] RUMOURS = {
        {{"대장간에 왕실 주문이 들어왔다는 소문", "새 제련법을 찾아냈다는 소문"}, {"대장간 화로가 고장 났다는 소문", "쇠를 잘못 들여왔다는 소문"}},
        {{"올해 농사가 대풍년이라는 소문", "황금 당근이 자랐다는 소문"}, {"밭에 메뚜기 떼가 왔다는 소문", "우물이 말랐다는 소문"}},
        {{"새 다이아 광맥을 찾았다는 소문", "광부들이 신기록을 세웠다는 소문"}, {"갱도가 무너졌다는 소문", "광석이 가짜였다는 소문"}},
        {{"새로운 펫이 나온다는 소문", "펫 분양 줄이 끝이 없다는 소문"}, {"펫들이 단체로 가출했다는 소문", "사료값이 폭등했다는 소문"}},
        {{"젊어지는 물약을 만들었다는 소문", "연구소가 큰 투자를 받았다는 소문"}, {"연구소에서 폭발이 났다는 소문", "물약에서 부작용이 나왔다는 소문"}},
        {{"보물 지도를 손에 넣었다는 소문", "거대한 보물 상자를 실어 왔다는 소문"}, {"탐사대가 길을 잃었다는 소문", "대장이 돈을 들고 사라졌다는 소문"}}};

    static final class Company {
        String name; double price, base; /** a minute each: open, high, low, close */ final ArrayDeque<int[]> history = new ArrayDeque<>();
        int rumour, sign, crisis;                 // minutes left of a rumour / a crisis, 0 = none
        int shown() { return (int) Math.max(1, Math.round(price)); }
        /** Closes the minute that opened at a price; within it the price swung a little further than its two ends. */
        void remember(int open, double sigma, RandomGenerator r) {
            int close = shown(), top = Math.max(open, close), low = Math.min(open, close);
            if (r != null) { top = (int) Math.round(top * (1 + Math.abs(r.nextGaussian()) * sigma * .55)); low = (int) Math.max(1, Math.round(low * (1 - Math.min(.5, Math.abs(r.nextGaussian()) * sigma * .55)))); }
            history.addLast(new int[]{open, top, low, close});
            while (history.size() > KEEP) history.removeFirst();
        }
    }
    enum Kind { NEWS, WARNING, DELIST, SAVED, SPLIT, MERGE }
    record Event(int company, Kind kind, String text) {}

    /** minutes since the market opened for the first time (the last bar of a company closed in this one) */
    long minutes;
    final Company[] list = new Company[NAMES.length];
    StockMarket() { for (int i = 0; i < list.length; i++) list[i] = company(NAMES[i], BASE[i]); }
    private static Company company(String name, double price) { Company c = new Company(); c.name = name; c.price = c.base = price; c.remember(c.shown(), 0, null); return c; }

    /** One minute. The caller applies DELIST / SPLIT / MERGE to the shares people hold. */
    List<Event> step(RandomGenerator r) {
        List<Event> out = new ArrayList<>();
        for (int i = 0; i < list.length; i++) {
            Company c = list[i];
            int open = c.shown();
            c.price *= Math.exp(SIGMA[i] * r.nextGaussian() - SIGMA[i] * SIGMA[i] / 2);
            if (c.crisis > 0) {
                if (--c.crisis == 0) {
                    if (r.nextBoolean()) {
                        String old = c.name, next;
                        do next = NEWCOMERS[r.nextInt(NEWCOMERS.length)]; while (next.equals(old));
                        list[i] = company(next, BASE[i]);
                        out.add(new Event(i, Kind.DELIST, old + "이(가) 상장폐지되어 주식이 사라졌습니다. 빈자리에 " + next + "이(가) 상장했습니다."));
                        continue;
                    }
                    c.price *= 2;
                    out.add(new Event(i, Kind.SAVED, c.name + ", 위기를 넘기고 주가가 2배로 뛰었습니다!"));
                }
            } else if (c.rumour > 0) {
                if (--c.rumour == 0) {
                    boolean yes = r.nextInt(10) < 6;
                    c.price *= yes ? 1 + c.sign * NEWS[i] : 1 - c.sign * NEWS[i] * 1.5;
                    out.add(new Event(i, Kind.NEWS, c.name + " 소문, " + (yes ? "사실로 밝혀졌습니다! 주가 " : "헛소문이었습니다! 주가 ") + (yes == c.sign > 0 ? "급등" : "급락")));
                }
            } else if (i == RISKY && r.nextInt(300) == 0) {
                c.crisis = CRISIS;
                out.add(new Event(i, Kind.WARNING, c.name + " 상장폐지 위기! " + CRISIS + "분 뒤 주식이 사라지거나 2배가 됩니다."));
            } else if (r.nextInt(30) == 0) {
                c.sign = r.nextBoolean() ? 1 : -1;
                c.rumour = RESOLVE;
                c.price *= 1 + c.sign * NEWS[i] / 2;
                String[] pool = RUMOURS[i][c.sign > 0 ? 0 : 1];
                out.add(new Event(i, Kind.NEWS, c.name + ", " + pool[r.nextInt(pool.length)] + "이 돕니다. 진짜일까요?"));
            }
            if (c.price > c.base * 5 || c.price < c.base / 5) {
                boolean split = c.price > c.base;
                c.price = split ? c.price / 5 : c.price * 5;
                for (int[] bar : c.history) for (int k = 0; k < 4; k++) bar[k] = split ? Math.max(1, Math.round(bar[k] / 5f)) : bar[k] * 5;
                open = split ? Math.max(1, Math.round(open / 5f)) : open * 5;
                out.add(new Event(i, split ? Kind.SPLIT : Kind.MERGE, c.name + (split ? " 주식 1주가 5주로 나뉘었습니다." : " 주식 5주가 1주로 합쳐졌습니다.") + " 가진 돈의 가치는 그대로입니다."));
            }
            c.remember(open, SIGMA[i], r);
        }
        minutes++;
        return out;
    }
}
