package dev.pipi.life;

import java.util.*;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * 통곡의 왕좌 2관문 「비탄의 허상」 (the hall it shares with 3관문).
 *  2026-12-22 사용자 설명대로 다시 짠 판:
 *  - 시작: 삼각형 맵의 세 꼭짓점(방)에 비탄의 허상이 하나씩 서 있다. 세 허상을 동시에 (g2.decoy.sync-ticks 안에, 2명이면 둘) 치면
 *    가짜 둘은 사라지고 진짜 하나가 남으며, 방마다 장막이 내려와 건너갈 수 없다. 남은 허상의 방이 보스방, 시계 방향 다음 방이 가호방, 그다음이 일반방.
 *  - 한 사이클:
 *    1. 가호방에 가호 장판이 생긴다. 가호를 받으면 사람이 있는 모든 방에서 마법사 -> 마법사 -> 오우거 순서로 나온다.
 *       모든 방의 오우거를 잡으면 가호방|일반방 경계의 마녀의 그릇이 켜지고, 가호를 넘기면 그 경계의 장막이 걷힌다.
 *    2. 다시 모든 방에서 마법사 -> 마법사 -> 오우거. 다 잡으면 일반방|보스방 경계의 그릇이 켜지고, 보스방에 가호를 넘기면 모든 장막이 사라지고
 *       허상이 돌아다닌다.
 *    3. 가호자 + 일반 인원이 함께 치면 보호막이 벗겨지고 허상이 10초 그로기 (g2.decoy.groggy-seconds), 15초 뒤 (shield-back-seconds)
 *       정신을 차리며 보호막이 돌아온다. 보호막을 벗길 때 친 가호자의 가호는 쓰인다 (사라짐). 다른 가호자가 있으면 다시 벗길 수 있다.
 *       허상은 일반 적이라 가호 없는 사람이 피해를 준다.
 *  - 가호자가 아무도 없으면 처음처럼 세 방에 허상이 다시 나타난다 (진짜의 체력은 그대로): 셋을 동시에 치고 1부터 반복. 진짜를 잡으면 클리어.
 */
final class SorrowDecoy extends SorrowKit {
    private enum St { OPEN, DECOYS, ROLES, S1, S2, S3, RESET }
    private static final double ORB_R = SorrowKit.ORB_R, DECOY_REACH = 4.5, DECOY_SPLASH = 8;

    private St st = St.OPEN;
    private long stAt, nextTrickle, vulnerableEnd = -1;
    private int boss = -1, bless, plain, cycle;
    private Shulker lordHb;
    private ItemDisplay lordBody, handL, handR;
    private Mob decoy, s1Ogre;
    private final Set<UUID> roomOgres = new HashSet<>();
    private final Map<UUID, ItemDisplay> bubbles = new HashMap<>();
    private final List<Set<Long>> boundCols = new ArrayList<>();
    private boolean openedHit;
    private final long[] decoyHit = {-9999, -9999, -9999};   // 세 허상을 동시에 쳤는지
    private double keptHp = -1;                                // 다시 나타난 허상 셋 중 진짜가 이어받는 체력
    private final int[] stage = new int[3];                    // 방마다 0 마법사, 1 마법사, 2 오우거, 3 끝
    private final UUID[] waveMob = new UUID[3];
    private final long[] nextWave = new long[3];
    private boolean wavesOn;
    private long groggyEnd = -1;
    private int nextBoss = -1;   // 막겜 방은 페이즈마다 옮겨 간다: 보스방 -> 중간방(일반방) -> 가호방
    private final Bowl[] witch = new Bowl[3];   // 마녀의 구체: 세 경계 가운데에 항상 서 있고, 쓸 차례에만 활성

    SorrowDecoy(RaidSorrow raid, RaidSorrow.Session s, World w, int n) {
        super(raid, s, w, n, 2, "§d통곡의 왕좌 · 2관문");
        for (int k = 0; k < 3; k++) {
            Set<Long> set = new HashSet<>();
            for (int[] c : SorrowMap.veilColumns(gate, true, 1 << k)) set.add(((long) c[0] << 32) ^ (c[1] & 0xffffffffL));
            boundCols.add(set);
        }
    }

    @Override public Location spawn(int i, int nn) { return SorrowMap.hallSpawn(w, gate, i, nn); }

    @Override Location padSpot() {
        int room = bless;
        if (st == St.OPEN || st == St.DECOYS || boss < 0) return hallAt(90, 5, 0);
        if (playersIn(room).isEmpty()) for (int z = 0; z < 3; z++) if (!playersIn(z).isEmpty()) { room = z; break; }
        return hallAt(SorrowMap.ZONE[room] + 18, SorrowMap.ZONE_R - 8, 0);
    }

    @Override int zoneOf(Location l) { return SorrowMap.zoneAt(gate, l.getX(), l.getZ()); }
    @Override boolean autoPad() { return openedHit && (st == St.DECOYS || st == St.S1); }
    @Override int holderTarget(int alive) { return st == St.S1 ? 1 : SorrowBlessing.target(alive); }
    @Override boolean trimHolders() { return false; }

    @Override public void begin(List<Player> on) {
        for (Player p : on) bar.addPlayer(p);
        scrubVeil();
        SorrowMap.clearHubDais(w, gate);   // 가운데 제단 없음
        for (int k = 0; k < 3; k++) {
            witch[k] = spawnBowl(orbAt(k), "마녀의 구체", true, 4, true, null);
            witch[k].keep = true;
            setActive(witch[k], false);
        }
        Location lord = hallAt(0, 0, 2.5);
        lordBody = prop("sorrow_body", Material.WITHER_SKELETON_SKULL, lord, 3.2f);
        handL = prop("sorrow_hand_l", Material.BONE, lord, 1.6f);
        handR = prop("sorrow_hand_r", Material.BONE, lord, 1.6f);
        lordHb = w.spawn(hallAt(0, 0, 1.2), Shulker.class, e -> {
            e.addScoreboardTag(RaidSorrow.VESSEL);
            e.addScoreboardTag(NOAIM);   // 유도 스킬이 가운데 군주 판정으로 끌려가지 않게
            e.setAI(false);
            e.setSilent(true);
            e.setGravity(false);
            e.setPersistent(false);
            e.setRemoveWhenFarAway(false);
            e.setInvisible(true);
            e.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false, false));
            e.setCustomName("§5비탄의 망령 군주");
            var sc = e.getAttribute(Attribute.GENERIC_SCALE);
            if (sc != null) sc.setBaseValue(2.4);
        });
        props.add(lordHb);
        spawnDecoys();
        say("허상들아, 나를 대신해 울어라. …감히 나를 칠 수 있겠느냐?");
        all("§7세 방의 §5비탄의 허상§7을 §f동시에§7 치면 시작합니다. 가짜 둘은 사라지고 진짜 하나만 남습니다.");
        titleAll("§5비탄의 허상", "§7세 허상을 동시에 치세요");
    }

    private void spawnDecoys() {
        Arrays.fill(decoyHit, -9999);
        for (int z = 0; z < 3; z++) {
            Mob d = spawnMob("decoy", hallAt(SorrowMap.ZONE[z], SorrowMap.ZONE_R, 0), false, z);
            d.max = d.hp = Math.max(1, gd("hp.decoy-per-player") * Math.max(1, n));
            d.shield = true;
            d.e.setGlowing(true);
            d.e.setAI(false);   // 서 있기만 한다: 셋을 동시에 치면 시작
            nameMob(d);
        }
    }

    /** 세 허상 중 몇 개를 sync-ticks 안에 쳤는지. 2명이면 둘, 혼자 시험이면 하나로 충분하다. */
    private boolean allHit() {
        int need = s.solo ? 1 : Math.max(1, Math.min(3, alive().size())), got = 0;
        long win = Math.max(20, gi("decoy.sync-ticks"));
        for (long at : decoyHit) if (ft - at <= win) got++;
        return got >= need;
    }

    private void to(St next) { st = next; stAt = ft; }

    @Override void onOtherHit(Entity t, Player p, double dmg) {
        if (lordHb == null || !t.getUniqueId().equals(lordHb.getUniqueId())) return;
        hint(p, st == St.OPEN ? "§7세 방의 §5허상§7을 동시에 치면 시작합니다" : "§7군주에게는 지금 공격이 통하지 않습니다. §5허상§7을 쫓으세요");
    }

    // ------------------------------------------------------------------ decoy shield
    private boolean pairNear(Entity t, long win) {
        Map<UUID, Long> m = b.hits.get(t.getUniqueId());
        if (m == null) return false;
        boolean h = false, o = false;
        for (Player p : alive()) {
            Long at = m.get(p.getUniqueId());
            if (at == null || ft - at > win) continue;
            if (s.solo) return true;
            if (b.holder(p)) h = true; else o = true;
        }
        return h && o;
    }

    @Override boolean onMobHit(Mob m, Player p, double dmg) {
        if (!m.kind.equals("decoy")) return false;
        if (st == St.OPEN) {
            decoyHit[Math.max(0, Math.min(2, m.zone))] = ft;
            if (!allHit()) {
                w.playSound(m.e.getLocation(), Sound.ITEM_SHIELD_BLOCK, SoundCategory.HOSTILE, .8f, .9f);
                hint(p, "§7세 허상을 §f동시에§7 쳐야 합니다 §8(3초 안에)");
                return true;
            }
            openedHit = true;
            w.playSound(m.e.getLocation(), Sound.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.HOSTILE, 2f, .8f);
            chooseBoss(m);
            return true;
        }
        if (!m.shield) {
            if (st == St.S3) return false; // vulnerable: normal mob, only non-holders hurt it
            immuneX(p, m);
            hint(p, "§7지금은 허상에게 공격이 통하지 않습니다");
            return true;
        }
        boolean canBreak = st == St.DECOYS || st == St.S3;
        if (!canBreak) { immuneX(p, m); w.playSound(m.e.getLocation(), Sound.ITEM_SHIELD_BLOCK, SoundCategory.HOSTILE, .8f, .8f); hint(p, "§7허상의 보호막은 장막이 모두 걷힌 뒤에 벗길 수 있습니다"); return true; }
        if (flat(p.getLocation(), m.e.getLocation()) > DECOY_REACH) {
            Map<UUID, Long> marks = b.hits.get(m.e.getUniqueId());
            if (marks != null) marks.remove(p.getUniqueId());
            hint(p, "§5허상의 보호막§7은 §f보호막 안으로 들어가§7 쳐야 합니다");
            return true;
        }
        w.playSound(m.e.getLocation(), Sound.ITEM_SHIELD_BLOCK, SoundCategory.HOSTILE, 1f, .7f);
        if (!pairNear(m.e, Math.max(20, gi("decoy.sync-ticks")))) {
            hint(p, b.holder(p) ? "§7보호막은 §f일반 인원§7과 3초 안에 함께 쳐야 벗겨집니다" : "§7보호막은 §a가호자§7와 3초 안에 함께 쳐야 벗겨집니다");
            return true;
        }
        Map<UUID, Long> hitBy = b.hits.remove(m.e.getUniqueId());
        w.playSound(m.e.getLocation(), Sound.BLOCK_GLASS_BREAK, SoundCategory.HOSTILE, 2f, .6f);
        w.spawnParticle(Particle.BLOCK, m.e.getLocation().add(0, 1.5, 0), 60, .7, 1, .7, 0, Material.PURPLE_STAINED_GLASS.createBlockData(), true);
        if (st == St.S3) shieldBurst(m.e.getLocation());
        if (st == St.DECOYS) { chooseBoss(m); return true; }
        m.shield = false;
        m.e.setGlowing(false);
        m.e.setAI(false);
        nameMob(m);
        groggyEnd = ft + secs("decoy.groggy-seconds", 1);
        hive.pose(m.e, 3, (int) (groggyEnd - ft));
        vulnerableEnd = ft + secs("decoy.shield-back-seconds", 1);
        long win = Math.max(20, gi("decoy.sync-ticks"));
        List<String> lost = new ArrayList<>();
        for (Player q : alive()) {
            Long at = hitBy == null ? null : hitBy.get(q.getUniqueId());
            boolean used = s.solo ? flat(q.getLocation(), m.e.getLocation()) <= DECOY_SPLASH : at != null && ft - at <= win;
            if (b.holder(q) && used) { lost.add(q.getDisplayName()); b.drop(q, null); }
        }
        titleAll("§5허상 그로기!", "§7" + (groggyEnd - ft) / 20 + "초 동안 움직이지 못합니다 · 최대한 딜을 넣으세요");
        all("§a허상의 보호막이 벗겨졌습니다! §7가호 없는 사람이 공격하세요 §8(그로기 " + (groggyEnd - ft) / 20 + "초 · " + (vulnerableEnd - ft) / 20 + "초 뒤 보호막)"
            + (lost.isEmpty() ? "" : " §8· §7가호 사용: §f" + String.join(", ", lost)));
        say("크윽… 내 껍질이…");
        return true;
    }

    private void chooseBoss(Mob hitOne) {
        List<Mob> ds = new ArrayList<>();
        for (Mob m : mobs.values()) if (m.kind.equals("decoy")) ds.add(m);
        Mob keep = ds.get(rnd.nextInt(ds.size()));
        if (nextBoss >= 0) for (Mob m : ds) if (m.zone == nextBoss) keep = m;
        for (Mob m : ds) if (m != keep) kill(m, true);
        decoy = keep;
        if (keptHp > 0) decoy.hp = Math.min(decoy.max, keptHp);
        decoy.e.setGlowing(true);
        boss = decoy.zone;
        bless = (boss + 1) % 3;
        plain = (boss + 2) % 3;
        say(cycle == 0 ? "…하나는 진짜에 가깝지. 찾아낼 수 있을까?" : "또 찾아냈느냐. 이번엔 " + zoneName(boss) + "에 숨었건만.");
        Location c = decoy.e.getLocation();
        w.strikeLightningEffect(c);
        w.spawnParticle(Particle.REVERSE_PORTAL, c.clone().add(0, 1.5, 0), 160, 1, 1.5, 1, .1, null, true);
        titleAll("§5진짜는 " + zoneName(boss), "§7이번 페이즈의 막겜 방입니다 · 장막이 내려옵니다");
        startCycle();
    }

    // ------------------------------------------------------------------ cycle
    private boolean orbHole(int x, int z) {
        for (int k = 0; k < 3; k++)
            if (Math.hypot(x + .5 - SorrowMap.hx(gate, SorrowMap.BOUND[k], ORB_R), z + .5 - SorrowMap.hz(gate, SorrowMap.BOUND[k], ORB_R)) <= 1.4) return true;
        return false;
    }

    private void startCycle() {
        cycle++;
        to(St.S1);
        s1Ogre = null;
        roomOgres.clear();
        for (Bowl o : witch) if (o != null) { o.after = null; setActive(o, false); }
        decoy.shield = true;
        decoy.e.setGlowing(true);
        decoy.e.setAI(true);
        nameMob(decoy);
        decoy.e.teleport(decoy.home);
        List<int[]> cols = new ArrayList<>();
        for (int[] c : SorrowMap.veilColumns(gate, true, 7)) if (!orbHole(c[0], c[1])) cols.add(c);
        if (s.solo && zoneOf(alive().isEmpty() ? hallAt(0, 0, 0) : alive().get(0).getLocation()) != bless) {   // 혼자 시험: 가호방에서 시작
            Player p = alive().get(0);
            p.teleport(hallAt(SorrowMap.ZONE[bless], SorrowMap.ZONE_R, 0).add(0, .1, 0));
            p.sendMessage("§e[혼자 시험] §7가호방으로 옮겨졌습니다.");
        }
        wavesOn = false;
        Arrays.fill(stage, 0);
        Arrays.fill(waveMob, null);
        lowerVeil(null);
        raiseVeil(cols);
        b.cleanup();
        b = newBlessing();
        nextTrickle = ft + 60;
        titleAll("§f통곡의 장막", "§7방이 나뉘었습니다 · " + zoneName(bless) + "(가호방)의 장판에서 가호를 받으세요");
        all("§7사이클 " + cycle + ": §a" + zoneName(bless) + "(가호방)§7의 장판에서 가호를 받으면 모든 방에서 §f마법사 → 마법사 → 오우거§7가 나옵니다. 모든 방의 오우거를 잡으면 마녀의 그릇이 켜집니다.");
    }

    private void activateWitch(int k, double range, java.util.function.Consumer<List<Player>> after) {
        Bowl o = witch[k];
        if (o == null || !bowls.contains(o)) { o = witch[k] = spawnBowl(orbAt(k), "마녀의 그릇", true, range, true, null); o.keep = true; }
        o.range = range;
        o.after = after;
        o.readyAt = 0;
        setActive(o, true);
    }

    private Location orbAt(int boundary) { return hallAt(SorrowMap.BOUND[boundary], ORB_R, 0); }

    private void openBoundary(int k) {
        lowerVeil(c -> boundCols.get(k).contains(((long) c[0] << 32) ^ (c[2] & 0xffffffffL)));
        soundAll(Sound.BLOCK_BEACON_DEACTIVATE, 1f, .8f);
    }

    private void spawnOrb1() {
        int k = bless; // boundary bless|plain is BOUND[bless] since plain = bless + 1
        activateWitch(k, 4, near -> {
            openBoundary(k);
            all("§b" + zoneName(bless) + "|" + zoneName(plain) + " 사이의 장막이 걷혔습니다. §7다시 모든 방에서 마법사 → 마법사 → 오우거가 나옵니다.");
            to(St.S2);
            startWaves();
        });
        titleAll("§b마녀의 그릇", "§7" + zoneName(bless) + "와 " + zoneName(plain) + " 경계에서 가호를 넘기세요");
    }

    private void spawnRoomOgres() {
        for (int z = 0; z < 3; z++) {
            List<Player> here = playersIn(z);
            if (here.isEmpty()) continue;
            boolean h = false, o = false;
            for (Player p : here) { if (b.holder(p)) h = true; else o = true; }
            boolean blessedOgre = h && o ? rnd.nextBoolean() : h;
            Mob og = spawnMob("ogre", hallAt(SorrowMap.ZONE[z] + rnd.nextDouble(-10, 10), SorrowMap.ZONE_R + 6, 0), blessedOgre, z);
            roomOgres.add(og.e.getUniqueId());
            titleZone(z, blessedOgre ? "§a✦ 빛나는 거인" : "§f비탄의 거인", blessedOgre ? "§7가호자가 쓰러뜨리세요" : "§7가호 없는 사람이 쓰러뜨리세요");
        }
        if (roomOgres.isEmpty()) spawnOrb2();
    }

    private void spawnOrb2() {
        int k = plain; // boundary plain|boss is BOUND[plain]
        activateWitch(k, 5, near -> {
            lowerVeil(null);
            if (decoy != null) retarget(decoy);
        all("§b모든 장막이 사라졌습니다! §5허상§7이 돌아다닙니다. 가호자 + 일반 인원이 함께 쳐서 보호막을 벗기면 10초 그로기.");
            titleAll("§5허상을 쓰러뜨려라", "§7가호자 + 일반 인원이 함께 쳐서 보호막을 벗기세요");
            to(St.S3);
        });
        titleAll("§b마녀의 그릇", "§7" + zoneName(plain) + "와 " + zoneName(boss) + " 경계에서 보스방에 가호를 넘기세요");
    }

    /** 사람이 있는 방마다 마법사 -> 마법사 -> 오우거. 사람이 없는 방은 끝난 것으로 친다. */
    private void startWaves() {
        wavesOn = true;
        for (int z = 0; z < 3; z++) { waveMob[z] = null; stage[z] = playersIn(z).isEmpty() ? 3 : 0; nextWave[z] = ft + 40; }
        checkWaves();
    }

    @Override int huntZone(Mob m) { return m == decoy && st == St.S3 ? -1 : m.zone; }

    /** 진짜 허상은 사이클 내내 돌아다니며 플레이어를 노린다: 쫓을 사람이 없으면 제 방을 배회한다. */
    private Location roamTo;
    private void roam() {
        if (decoy == null || !decoy.e.isValid() || !decoy.e.hasAI()) { roamTo = null; return; }
        if (hive.targetOf(decoy.e) != null) { roamTo = null; return; }
        Location l = decoy.e.getLocation();
        if (roamTo == null || flat(l, roamTo) < 2 || ft % 200 == 0) {
            double deg = SorrowMap.ZONE[decoy.zone] + rnd.nextDouble(-28, 28);
            roamTo = st == St.S3 ? hallAt(rnd.nextDouble(360), rnd.nextDouble(8, 40), 0) : hallAt(deg, SorrowMap.ZONE_R + rnd.nextDouble(-12, 10), 0);
        }
        if (ft % 2 != 0) return;
        org.bukkit.util.Vector v = roamTo.toVector().subtract(l.toVector()).setY(0);
        if (v.lengthSquared() < 1e-3) return;
        v.normalize().multiply(.2);
        decoy.e.setVelocity(v.setY(decoy.e.getVelocity().getY()));
        l.setDirection(v);
        decoy.e.setRotation(l.getYaw(), 0);
        if (ft % 20 == 0) hive.pose(decoy.e, 1, 22);
    }

    /** 영상처럼 마법사 / 오우거와 함께 졸개 · 시종 (오우거 때는 기사까지) 이 같이 나온다. */
    private void escorts(int z, boolean h, boolean o) {
        int sg = stage[z], n = 0;
        List<String> kinds = new ArrayList<>();
        for (int i = 0; i < Math.max(0, gi("wave.runners")); i++) kinds.add("runner");
        for (int i = 0; i < Math.max(0, gi("wave.acolytes")) + (sg == 1 ? 1 : 0); i++) kinds.add("acolyte");
        if (sg >= 2) for (int i = 0; i < Math.max(0, gi("wave.ogre-knights")); i++) kinds.add("knight");
        if (playersIn(z).size() >= 3) kinds.add(rnd.nextBoolean() ? "runner" : "acolyte");
        for (String k : kinds) {
            boolean bl = h && o ? (n++ % 2 == 0) : h;
            Location at = hallAt(SorrowMap.ZONE[z] + rnd.nextDouble(-22, 22), SorrowMap.ZONE_R + rnd.nextDouble(-6, 12), 0);
            spawnMob(bl ? (k.equals("knight") ? "knight" : "servant") : k, at, bl, z);
        }
    }

    private void spawnWave(int z) {
        List<Player> here = playersIn(z);
        boolean h = false, o = false;
        for (Player p : here) { if (b.holder(p)) h = true; else o = true; }
        boolean ogre = stage[z] >= 2, blessedMob = h && o ? (ogre ? rnd.nextBoolean() : stage[z] == 0) : h;
        Mob m = spawnMob(ogre ? "ogre" : "wizard", hallAt(SorrowMap.ZONE[z] + rnd.nextDouble(-10, 10), SorrowMap.ZONE_R + 6, 0), blessedMob, z);
        waveMob[z] = m.e.getUniqueId();
        escorts(z, h, o);
        String name = ogre ? "오우거" : "마법사 " + (stage[z] + 1);
        titleZone(z, (blessedMob ? "§a✦ " : "§f") + name, blessedMob ? "§7가호자가 쓰러뜨리세요" : "§7가호 없는 사람이 쓰러뜨리세요");
    }

    private void checkWaves() {
        if (!wavesOn) return;
        for (int z = 0; z < 3; z++) {
            if (stage[z] < 3 && playersIn(z).isEmpty()) {   // 그 방 사람이 모두 쓰러짐: 그 방 몬스터는 거두고 끝난 것으로
                Mob m = waveMob[z] == null ? null : mobs.get(waveMob[z]);
                if (m != null) kill(m, true);
                waveMob[z] = null;
                stage[z] = 3;
            }
            if (stage[z] < 3 && waveMob[z] == null && ft >= nextWave[z]) spawnWave(z);
        }
        for (int z = 0; z < 3; z++) if (stage[z] < 3) return;
        wavesOn = false;
        all("§a모든 방의 오우거를 쓰러뜨렸습니다. §b마녀의 그릇§7이 켜집니다.");
        if (st == St.S1) spawnOrb1(); else if (st == St.S2) spawnOrb2();
    }

    @Override void onKill(Mob m) {
        if (m == decoy) { decoy = null; win("§62관문 돌파!", "§7통곡의 비석에서 3관문 · 비탄의 왕관에 도전할 수 있습니다"); return; }
        for (int z = 0; z < 3; z++) if (m.e.getUniqueId().equals(waveMob[z])) { waveMob[z] = null; stage[z]++; nextWave[z] = ft + 30; checkWaves(); return; }
    }

    @Override void step() {
        long k = ft - stAt;
        placeLord();
        switch (st) {
            case OPEN, DECOYS -> { }
            case ROLES -> { if (k >= 200) startCycle(); else if (k % 20 == 0 && k >= 140) titleAll("§f" + (200 - k) / 20, "§7각자 방으로"); }
            case S1 -> {
                trickle();
                veins();
                roam();
                if (!wavesOn && !anyActiveBowl() && !b.bless.isEmpty() && stage[0] + stage[1] + stage[2] == 0) startWaves();
                if (ft % 10 == 0) checkWaves();
            }
            case S2 -> {
                trickle();
                veins();
                roam();
                if (ft % 10 == 0) checkWaves();
            }
            case S3 -> {
                trickle();
                if (decoy == null) return;
                roam();
                if (!decoy.shield && groggyEnd > ft) groggyFx(decoy.e.getLocation());
                if (!decoy.shield && groggyEnd > 0 && ft >= groggyEnd) {
                    groggyEnd = -1;
                    decoy.e.setAI(true);
                    hive.pose(decoy.e, 0, 1);
                    Location c = decoy.e.getLocation();
                    w.playSound(c, Sound.ENTITY_RAVAGER_ROAR, SoundCategory.HOSTILE, 2f, .6f);
                    w.spawnParticle(Particle.SONIC_BOOM, c.clone().add(0, 1.4, 0), 1, 0, 0, 0, 0, null, true);
                    ring(c, 6);
                    all("§5허상이 정신을 차렸습니다. §7" + Math.max(0, (vulnerableEnd - ft) / 20) + "초 뒤 보호막이 돌아옵니다.");
                }
                if (!decoy.shield && ft >= vulnerableEnd) {
                    decoy.shield = true;
                    decoy.e.setGlowing(true);
                    decoy.e.setAI(true);
                    nameMob(decoy);
                    all("§5허상의 보호막이 다시 생겼습니다.");
                }
                if (decoy.shield && b.bless.isEmpty() && vulnerableEnd < ft - 40) {
                    to(St.RESET);
                    say("가호가 다 떨어졌느냐. 다시 흩어져라.");
                    titleAll("§7가호자가 없습니다", "§76초 뒤 세 방에 허상이 다시 나타납니다");
                }
            }
            case RESET -> { if (k >= 120) restartDecoys(); }
        }
        syncBubbles();
    }

    /** 보호막에 막힌 타격: 맞은 자리에 빨간 X. */
    private void immuneX(Player p, Mob m) {
        Location at = m.e.getLocation().add(0, 1.6, 0);
        org.bukkit.util.Vector to = p.getLocation().toVector().subtract(at.toVector()).setY(0);
        if (to.lengthSquared() > 1e-4) at.add(to.normalize().multiply(1.2));
        org.bukkit.util.Vector side = new org.bukkit.util.Vector(-to.getZ(), 0, to.getX());
        if (side.lengthSquared() > 1e-4) side.normalize(); else side = new org.bukkit.util.Vector(1, 0, 0);
        Particle.DustOptions red = new Particle.DustOptions(Color.fromRGB(255, 40, 50), 1f);
        for (double s = -.5; s <= .5; s += .1) {
            p.spawnParticle(Particle.DUST, at.clone().add(side.clone().multiply(s)).add(0, s, 0), 1, 0, 0, 0, 0, red);
            p.spawnParticle(Particle.DUST, at.clone().add(side.clone().multiply(s)).add(0, -s, 0), 1, 0, 0, 0, 0, red);
        }
    }

    /** 보호막이 깨지는 순간: 번개 + 보랏빛 충격파 + 하얀 섬광. */
    private void shieldBurst(Location c) {
        w.strikeLightningEffect(c);
        w.playSound(c, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, 1.6f, 1.3f);
        w.playSound(c, Sound.BLOCK_AMETHYST_BLOCK_BREAK, SoundCategory.HOSTILE, 2f, .5f);
        w.spawnParticle(Particle.FLASH, c.clone().add(0, 1.5, 0), 2, 0, 0, 0, 0, null, true);
        w.spawnParticle(Particle.END_ROD, c.clone().add(0, 1.5, 0), 120, .3, .6, .3, .45, null, true);
        w.spawnParticle(Particle.ELECTRIC_SPARK, c.clone().add(0, 1.5, 0), 120, 1.6, 1.6, 1.6, .4, null, true);
        Particle.DustOptions d = new Particle.DustOptions(Color.fromRGB(220, 140, 255), 1.6f);
        for (int i = 0; i < 72; i++) {
            double a = i * Math.PI / 36;
            for (double r = 1.5; r <= DECOY_REACH + 2; r += 1.5)
                w.spawnParticle(Particle.DUST, c.getX() + Math.cos(a) * r, c.getY() + .3, c.getZ() + Math.sin(a) * r, 1, 0, .05, 0, 0, d, true);
        }
    }

    /** 그로기 중: 무릎 꿇은 허상 위로 별 + 흩어지는 영혼. */
    private void groggyFx(Location c) {
        if (ft % 20 == 0) hive.pose(decoy.e, 3, (int) Math.max(1, groggyEnd - ft));
        if (ft % 3 != 0) return;
        double a = ft * .35;
        for (int k = 0; k < 3; k++) {
            double b = a + k * Math.PI * 2 / 3;
            w.spawnParticle(Particle.WAX_OFF, c.getX() + Math.cos(b) * .9, c.getY() + 3.1, c.getZ() + Math.sin(b) * .9, 1, 0, 0, 0, 0, null, true);
        }
        w.spawnParticle(Particle.SOUL, c.clone().add(0, 1.2, 0), 2, .6, .8, .6, .02, null, true);
    }

    /** 켜진 마녀의 그릇 쪽으로 각 방 바닥을 따라 초록 빛줄기가 흐른다. */
    private void veins() {
        if (ft % 6 != 0) return;
        Particle.DustOptions g = new Particle.DustOptions(Color.fromRGB(120, 255, 140), 1.2f);
        for (int k = 0; k < 3; k++) {
            Bowl o = witch[k];
            if (o == null || !bowls.contains(o) || !o.active) continue;
            Location to = orbAt(k);
            for (int z = 0; z < 3; z++) {
                Location from = hallAt(SorrowMap.ZONE[z], SorrowMap.ZONE_R, 0);
                double len = from.distance(to), head = (ft * .9) % Math.max(1, len);
                for (double s = Math.max(0, head - 6); s <= head; s += .5) {
                    double u = s / len, wob = Math.sin(s * .7 + z) * .6;
                    double x = from.getX() + (to.getX() - from.getX()) * u + wob, y = from.getY() + .15, zz = from.getZ() + (to.getZ() - from.getZ()) * u - wob;
                    w.spawnParticle(Particle.DUST, x, y, zz, 1, 0, 0, 0, 0, g, true);
                }
            }
        }
    }

    /** 가호가 다 떨어짐: 처음처럼 세 방에 허상이 다시 선다 (진짜의 체력은 이어받는다). */
    private void restartDecoys() {
        Mob old = decoy;
        keptHp = old == null ? -1 : old.hp;
        decoy = null;
        if (old != null) kill(old, true);
        for (Bowl o : witch) if (o != null) { o.after = null; setActive(o, false); }
        nextBoss = (boss + 2) % 3;   // 다음 막겜 방: 일반방(중간방) -> 그다음 가호방
        spawnDecoys();
        to(St.OPEN);
        titleAll("§5비탄의 허상", "§7세 방에 허상이 다시 나타났습니다 · 셋을 동시에 치세요");
        all("§7각자 방으로 흩어져 §5세 허상을 동시에§7 치세요. 진짜 허상의 체력은 그대로입니다.");
    }

    /** The decoy shield: a translucent membrane dome (radius = reach) that follows each shielded decoy; without the mod, glow + a particle ring. */
    private void syncBubbles() {
        Set<UUID> live = new HashSet<>();
        for (Mob m : mobs.values()) {
            if (!m.kind.equals("decoy")) continue;
            UUID id = m.e.getUniqueId();
            live.add(id);
            ItemDisplay bub = bubbles.get(id);
            if (m.shield && (bub == null || !bub.isValid())) {
                bub = SorrowKit.shieldBubble(w, bubbleAt(m), (float) DECOY_REACH, .8f);
                if (bub != null) { bubbles.put(id, bub); props.add(bub); }
            } else if (!m.shield && bub != null) { if (bub.isValid()) bub.remove(); bubbles.remove(id); bub = null; }
            if (bub != null && ft % 2 == 0) bub.teleport(bubbleAt(m));
            m.e.setGlowing(m.shield && bub == null);
            if (m.shield && bub == null && ft % 4 == 0) ring(m.e.getLocation(), DECOY_REACH);
        }
        bubbles.entrySet().removeIf(en -> { if (live.contains(en.getKey())) return false; if (en.getValue().isValid()) en.getValue().remove(); return true; });
    }

    private static Location bubbleAt(Mob m) { Location l = m.e.getLocation().add(0, .2, 0); l.setYaw(0); l.setPitch(0); return l; }

    private void ring(Location c, double r) {
        Particle.DustOptions d = new Particle.DustOptions(Color.fromRGB(190, 120, 255), 1.1f);
        for (int i = 0; i < 20; i++) {
            double a = i * Math.PI / 10 + ft * .04;
            w.spawnParticle(Particle.DUST, c.getX() + Math.cos(a) * r, c.getY() + .2, c.getZ() + Math.sin(a) * r, 1, 0, 0, 0, 0, d, true);
        }
    }

    /** Each room with players keeps a steady swarm its people can kill (blessed ones only where a holder is), as many as in 3관문. */
    private void trickle() {
        if (ft < nextTrickle) return;
        nextTrickle = ft + 30;
        for (int z = 0; z < 3; z++) {
            List<Player> here = playersIn(z);
            if (here.isEmpty()) continue;
            boolean h = false, o = false;
            for (Player p : here) { if (b.holder(p)) h = true; else o = true; }
            final int zz = z;
            int cur = count(m -> m.zone == zz && !m.kind.equals("ogre") && !m.kind.equals("decoy"));
            if (cur >= Math.max(2, gi("trickle-max") + here.size())) continue;   // 3관문처럼: 방마다 (설정값 + 방 인원)
            boolean blessedMob = h && o ? rnd.nextInt(3) == 0 : h;
            Location at = hallAt(SorrowMap.ZONE[z] + rnd.nextDouble(-25, 25), SorrowMap.ZONE_R + rnd.nextDouble(-10, 12), 0);
            spawnMob(blessedMob ? "servant" : trash(), at, blessedMob, z);
        }
    }

    private void placeLord() {
        if (ft % 2 != 0) return;
        double bob = Math.sin(ft / 14.0) * .25;
        Location feet = hallAt(0, 0, 2.5 + bob + (st == St.OPEN ? 0 : 5));
        feet.setYaw(0);
        if (lordBody != null && lordBody.isValid()) lordBody.teleport(feet.clone().add(0, 1, 0));
        for (int side = -1; side <= 1; side += 2) {
            ItemDisplay h = side < 0 ? handL : handR;
            if (h == null || !h.isValid()) continue;
            Location at = feet.clone().add(side * 1.7, 2.4 + Math.sin(ft / 9.0 + side) * .2, .4);
            at.setYaw(0);
            h.teleport(at);
        }
    }

    @Override String status(Player p) {
        if (boss < 0) return "";
        int z = zoneOf(p.getLocation());
        return "§7" + zoneName(z) + (z == boss ? " §5(보스방)" : z == bless ? " §a(가호방)" : " §7(일반방)");
    }

    @Override String barText() {
        return switch (st) {
            case OPEN -> "세 허상을 동시에 치세요";
            case DECOYS -> "허상의 보호막을 함께 벗기세요";
            case ROLES -> "각자 방으로";
            case S1, S2 -> "사이클 " + cycle + " · " + (st == St.S1 && b.bless.isEmpty() && !wavesOn ? "가호방 장판에서 가호 받기" : anyActiveBowl() ? "마녀의 그릇에서 가호 넘기기!" : "마법사 → 마법사 → 오우거 " + waveText());
            case S3 -> "허상 " + (decoy == null ? "" : decoy.shield ? "보호막 · 가호자 + 일반 인원이 함께" : groggyEnd > ft ? "그로기! " + Math.max(0, (groggyEnd - ft + 19) / 20) + "초" : "공격! 보호막까지 " + Math.max(0, (vulnerableEnd - ft + 19) / 20) + "초");
            case RESET -> "다시 각자 방으로";
        };
    }

    private String waveText() {
        StringBuilder sb = new StringBuilder();
        for (int z = 0; z < 3; z++) sb.append(z == 0 ? "§8(" : " ").append(stage[z] >= 3 ? "§a✔" : "§f" + (stage[z] + 1) + "/3");
        return sb.append("§8)").toString();
    }

    @Override double barProgress() { return decoy == null ? (st == St.OPEN ? 1 : 0) : decoy.hp / decoy.max; }
}
