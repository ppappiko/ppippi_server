package dev.pipi.life;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 통곡의 왕좌 1관문 「군체 저지」 (hall 1), 2026-11-28 사용자 그림대로 다시 짠 판: 구역 없이 넓은 맵 하나.
 *  - 남쪽 U자 제단 안의 가호 마법진(연두)에 4초 서 있으면 가호를 받고 시작. 플레이어는 마법진 남쪽에 입장한다.
 *    가호 60초 -> 저주 -> 사망. 제단 안 눈물 성배를 가호자 + 일반 인원이 함께 치면 성배 주변 모두의 가호가 뒤바뀐다.
 *  - 몬스터는 빨간 원 5곳 중 랜덤 위치에 마법진이 떠오르며 소환된다: 2초마다 1마리 (g1.wave-seconds / wave-count).
 *  - 한 페이즈 (2026-12-22 사용자 영상대로): 통곡 기사 2 (가호자만) -> 가호 돌리기 (성배) -> 통곡 수정 -> 통곡 기사 1 ->
 *    비탄의 거인 2 (빛나는 거인 = 가호자 / 일반 거인 = 일반 인원) -> 가호 돌리기 -> 통곡 수정 -> 남은 적을 모두 쓰러뜨리면 페이즈 끝.
 *    가호 돌리기는 성배에서 가호가 바뀌거나 g1.swap-seconds 가 지나면 넘어간다. 페이즈 4번이면 클리어.
 *  - 통곡 수정: 왼쪽 · 가운데 · 오른쪽에 한 번에 하나씩 (인원 / 2 개, 최대 3개 = 2명씩 한 팀), 1블록 크기, 1~3블록 높이, 체력 1:
 *    보호막 안에서 가호자 + 일반 인원이 동시에 한 대씩 치면 깨진다. 제한 시간 안에 못 깨면 전멸.
 */
final class SorrowSwarm extends SorrowKit {
    private enum St { WAIT, KNIGHTS, SWAP1, CRYSTAL1, KNIGHT3, OGRES, SWAP2, CRYSTAL2, MOP, BREAK }

    private St st = St.WAIT;
    private long stAt, nextWave;
    private int phase, pending;
    private long lastSwap = -1;
    private boolean waves;
    private ItemDisplay lordBody, handL, handR;

    SorrowSwarm(RaidSorrow raid, RaidSorrow.Session s, World w, int n) {
        super(raid, s, w, n, 1, "§d통곡의 왕좌 · 1관문");
    }

    private Location at(double[] xz, double up) { return SorrowMap.g1(w, xz[0], xz[1], up); }

    @Override public Location spawn(int i, int nn) { return SorrowMap.hallSpawn(w, gate, i, nn); }
    @Override Location padSpot() { return at(SorrowMap.G1_PAD, SorrowMap.G1_DAIS); }   // 단상 위
    /** No zones in this hall: one wide field. */
    @Override int zoneOf(Location l) { return -1; }

    @Override public void begin(List<Player> on) {
        for (Player p : on) bar.addPlayer(p);
        scrubVeil();   // 1관문에는 장벽이 없다 (old builds may have left some)
        spawnBowl(at(SorrowMap.G1_BOWL, SorrowMap.G1_DAIS), "눈물 성배", false, Math.max(3, rd("vessel-range")), false, near -> lastSwap = ft);
        Location lord = at(SorrowMap.G1_LORD, 4);
        lordBody = prop("sorrow_body", Material.WITHER_SKELETON_SKULL, lord, 2.6f);
        handL = prop("sorrow_hand_l", Material.BONE, lord, 1.3f);
        handR = prop("sorrow_hand_r", Material.BONE, lord, 1.3f);
        say("감히 내 왕좌에 발을 들이는가… 가호를 쥐어 보아라. 그 순간부터다.");
        all("§a단상 위 가호 마법진§7에 4초 서 있으면 가호를 받고 전투가 시작됩니다. 가호자는 §a✦ 빛나는 적§7만, 나머지는 §f일반 적§7만 공격할 수 있습니다.");
        all("§7가호는 60초 뒤 저주로 바뀝니다. 그 전에 단상의 §b눈물 성배§7를 가호자와 일반 인원이 함께 쳐서 서로 바꾸세요.");
        for (Player p : on) p.sendTitle("§a가호 마법진", "§7단상 위 초록 마법진에 4초 서 있으면 시작합니다", 10, 60, 15);
    }

    @Override void onStarted() {
        say("가호를 쥐었구나. 그럼 시작하지.");
        startPhase();
    }

    private void to(St next) { st = next; stAt = ft; }
    private int phases() { return Math.max(1, gi("phases")); }

    /** Distinct random entries of a spot table. */
    private List<double[]> pick(double[][] spots, int count) {
        List<double[]> all = new ArrayList<>(Arrays.asList(spots));
        Collections.shuffle(all, rnd);
        return all.subList(0, Math.min(count, all.size()));
    }

    /** A mob rises out of a magic circle that lifts off the floor for a second, then the mob appears (zone -1: chases anyone). */
    private void summon(String kind, double[] spot, boolean blessed) {
        double a0 = rnd.nextDouble(Math.PI * 2), k0 = Math.sqrt(rnd.nextDouble()) * .75;   // somewhere inside the drawn ellipse
        Location base = SorrowMap.g1(w, spot[0] + Math.cos(a0) * spot[2] * k0, spot[1] + Math.sin(a0) * spot[3] * k0, 0);
        Color col = blessed ? Color.fromRGB(120, 255, 150) : Color.fromRGB(170, 110, 255);
        boolean big = kind.equals("knight") || kind.equals("ogre");
        double r = big ? 2.4 : 1.5;
        pending++;
        w.playSound(base, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.HOSTILE, 1.2f, .7f);
        new BukkitRunnable() {
            int t;
            @Override public void run() {
                if (!raid.current(s, SorrowSwarm.this)) { pending = Math.max(0, pending - 1); cancel(); return; }
                double y = .05 + t * .09;
                for (int i = 0; i < 20; i++) {
                    double a = i * Math.PI / 10 + t * .22;
                    w.spawnParticle(Particle.DUST, base.clone().add(Math.cos(a) * r, y, Math.sin(a) * r), 1, 0, 0, 0, 0, new Particle.DustOptions(col, 1.5f), true);
                    if (i % 4 == 0) w.spawnParticle(Particle.DUST, base.clone().add(Math.cos(-a) * r * .55, y, Math.sin(-a) * r * .55), 1, 0, 0, 0, 0, new Particle.DustOptions(col, 1.1f), true);
                }
                if (t % 4 == 0) w.spawnParticle(Particle.ENCHANT, base.clone().add(0, y, 0), 25, r * .5, .1, r * .5, .6, null, true);
                if (++t < 24) return;
                cancel();
                pending = Math.max(0, pending - 1);
                spawnMob(kind, base, blessed, -1);
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, base.clone().add(0, 1, 0), 30, .5, .8, .5, .03, null, true);
                w.playSound(base, Sound.ENTITY_EVOKER_CAST_SPELL, SoundCategory.HOSTILE, 1.5f, .7f);
            }
        }.runTaskTimer(raid.plugin, 0, 1);
    }

    private void startPhase() {
        phase++;
        soundAll(Sound.ENTITY_RAVAGER_ROAR, 1f, .5f);
        soundAll(Sound.BLOCK_BELL_RESONATE, 1f, .6f);
        titleAll("§5페이즈 " + phase + " / " + phases(), "§7통곡 기사가 나타납니다 · 가호자가 쓰러뜨리세요");
        to(St.KNIGHTS);
        waves = true;
        nextWave = ft + secs("wave-seconds", 1);
        for (double[] sp : pick(SorrowMap.G1_SPAWNS, 2)) summon("knight", sp, true);
        say(phase == 1 ? "내 기사들이 길을 막는다." : "…아직이다. 군단은 끝이 없다.");
    }

    /** Every wave-seconds: wave-count monsters at random summoning circles (about a third blessed). */
    private void wave() {
        int count = Math.max(1, gi("wave-count"));
        for (int i = 0; i < count; i++) {
            double[] sp = SorrowMap.G1_SPAWNS[rnd.nextInt(SorrowMap.G1_SPAWNS.length)];
            if (rnd.nextInt(3) == 0) summon("servant", sp, true);
            else summon(trash(), sp, false);
        }
    }

    private void spawnKnight3() {
        to(St.KNIGHT3);
        summon("knight", pick(SorrowMap.G1_SPAWNS, 1).get(0), true);
        titleAll("§5통곡 기사", "§7세 번째 기사 · 가호자가 쓰러뜨리세요");
        say("기사 하나가 더 남았다.");
    }

    /** 가호 돌리기: the vessel swap that the guide calls 버프돌리기. */
    private void swapStep(St next) {
        to(next);
        titleAll("§b가호 돌리기", "§7단상의 눈물 성배를 가호자 + 일반 인원이 함께 쳐서 가호를 넘기세요");
        all("§b가호 돌리기: §7성배에서 가호를 바꾸면 통곡 수정이 나옵니다 §8(" + secs("swap-seconds", 1) / 20 + "초 뒤에는 그냥 나옴)");
        soundAll(Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1.2f);
    }

    private void spawnOgres() {
        to(St.OGRES);
        boolean blessedFirst = rnd.nextBoolean();
        List<double[]> two = pick(SorrowMap.G1_SPAWNS, 2);
        summon("ogre", two.get(0), blessedFirst);
        summon("ogre", two.get(1), !blessedFirst);
        say("거인들아, 깨어나라.");
        titleAll("§5비탄의 거인", "§7빛나는 거인은 가호자, 일반 거인은 일반 인원");
    }

    /** 통곡 수정: 1 block, floating 1~3 blocks up at random gem marks, 1 HP (one synced hit from a holder + a plain player breaks it). */
    private void spawnCrystals(St next) {
        to(next);
        long life = Math.max(5, ri("crystal-seconds")) * 20L;
        for (double[] gm : sides(Math.max(1, Math.min(Math.max(1, gi("crystal-max")), alive().size() / 2)))) {
            Location loc = at(gm, 1 + rnd.nextDouble() * 2);
            Crystal c = spawnCrystal(loc, true, life, -1, () -> all("§a통곡 수정을 깼습니다."));
            c.max = c.hp = 1;
            var sc = c.hb.getAttribute(org.bukkit.attribute.Attribute.GENERIC_SCALE);
            if (sc != null) sc.setBaseValue(1.0);
            if (c.fx != null) {
                c.fx.teleport(loc.clone().add(0, .5, 0));
                c.fx.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(.8f, .8f, .8f), new Quaternionf()));
            }
        }
        titleAll("§a통곡 수정", "§7보호막 안에서 가호자 + 일반 인원이 동시에 한 대씩 치세요 (" + life / 20 + "초)");
        say("통곡이 차오른다. 깨지 못하면 모두 함께 울게 될 것이다.");
        soundAll(Sound.BLOCK_NOTE_BLOCK_BELL, 1f, .7f);
    }

    /** One gem mark from each side (left x < -10, middle, right x > 10), in random order, count of them. */
    private List<double[]> sides(int count) {
        List<List<double[]>> side = new ArrayList<>(List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
        for (double[] g : SorrowMap.G1_GEMS) side.get(g[0] < -10 ? 0 : g[0] > 10 ? 2 : 1).add(g);
        List<double[]> out = new ArrayList<>();
        for (List<double[]> s : side) if (!s.isEmpty()) out.add(s.get(rnd.nextInt(s.size())));
        Collections.shuffle(out, rnd);
        return out.subList(0, Math.min(count, out.size()));
    }

    @Override void onKill(Mob m) { }

    @Override void step() {
        long k = ft - stAt;
        if (waves && st != St.WAIT && ft >= nextWave) { nextWave = ft + secs("wave-seconds", 1); wave(); }
        placeLord();
        switch (st) {
            case WAIT -> { }
            case KNIGHTS -> { if (k > 30 && pending == 0 && count(m -> m.kind.equals("knight")) == 0) { all("§a통곡 기사를 쓰러뜨렸습니다."); swapStep(St.SWAP1); } }
            case SWAP1 -> { if (lastSwap >= stAt || k >= secs("swap-seconds", 1)) spawnCrystals(St.CRYSTAL1); }
            case CRYSTAL1 -> { if (crystals.isEmpty() && k > 20) { all("§a수정을 모두 깼습니다."); spawnKnight3(); } }
            case KNIGHT3 -> { if (k > 30 && pending == 0 && count(m -> m.kind.equals("knight")) == 0) { all("§a통곡 기사를 쓰러뜨렸습니다."); spawnOgres(); } }
            case OGRES -> { if (k > 30 && pending == 0 && count(m -> m.kind.equals("ogre")) == 0) { all("§a비탄의 거인을 쓰러뜨렸습니다."); swapStep(St.SWAP2); } }
            case SWAP2 -> { if (lastSwap >= stAt || k >= secs("swap-seconds", 1)) spawnCrystals(St.CRYSTAL2); }
            case CRYSTAL2 -> {
                if (crystals.isEmpty() && k > 20) {
                    to(St.MOP);
                    waves = false;
                    all("§a수정을 모두 깼습니다. §7남은 적을 모두 쓰러뜨리세요.");
                }
            }
            case MOP -> {
                if (pending == 0 && mobs.isEmpty()) {
                    if (phase >= phases()) { win("§61관문 돌파!", "§7통곡의 비석에서 2관문 · 비탄의 허상에 도전할 수 있습니다"); return; }
                    to(St.BREAK);
                    titleAll("§a페이즈 " + phase + " 완료", "§75초 뒤 다음 페이즈 · 지금 성배에서 가호를 정리하세요");
                }
            }
            case BREAK -> { if (k >= 100) startPhase(); }
        }
    }

    private void placeLord() {
        if (ft % 2 != 0) return;
        double bob = Math.sin(ft / 14.0) * .25;
        Location feet = at(SorrowMap.G1_LORD, 4 + bob);
        feet.setYaw(0);
        if (lordBody != null && lordBody.isValid()) lordBody.teleport(feet.clone().add(0, .8, 0));
        for (int side = -1; side <= 1; side += 2) {
            ItemDisplay h = side < 0 ? handL : handR;
            if (h == null || !h.isValid()) continue;
            Location hat = feet.clone().add(side * 1.4, 2 + Math.sin(ft / 9.0 + side) * .2, .4);
            hat.setYaw(0);
            h.teleport(hat);
        }
    }

    @Override String status(Player p) { return ""; }

    @Override String barText() {
        String what = switch (st) {
            case WAIT -> "단상 위 가호 마법진에 올라가세요";
            case KNIGHTS, KNIGHT3 -> "통곡 기사 " + count(m -> m.kind.equals("knight")) + "마리";
            case SWAP1, SWAP2 -> "가호 돌리기 · 눈물 성배";
            case OGRES -> "비탄의 거인 " + count(m -> m.kind.equals("ogre")) + "마리";
            case CRYSTAL1, CRYSTAL2 -> "통곡 수정을 깨세요 (" + crystals.size() + "개 남음)";
            case MOP -> "남은 적 " + mobs.size();
            case BREAK -> "다음 페이즈 준비";
        };
        return "페이즈 " + Math.max(1, phase) + "/" + phases() + " §8· §f" + what;
    }

    @Override double barProgress() {
        double part = switch (st) { case WAIT -> 0; case KNIGHTS -> .1; case SWAP1 -> .2; case CRYSTAL1 -> .3; case KNIGHT3 -> .45; case OGRES -> .55; case SWAP2 -> .7; case CRYSTAL2 -> .8; case MOP -> .92; case BREAK -> 1; };
        return (Math.max(0, phase - 1) + part) / phases();
    }
}
