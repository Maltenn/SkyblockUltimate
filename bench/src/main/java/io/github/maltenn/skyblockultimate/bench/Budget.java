package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The most one feature may cost each time something happens, on average over the recordings.
 *
 * <p>The bytes are the real check: they come out nearly the same on every machine, and wasteful
 * code shows in them. They are about twice what the costliest feature took when the budget was
 * made, last set on 2026-12-25 (#1374). The times only catch disasters (a runaway expression, a loop in a loop), because a busy
 * build machine is easily ten times slower; they are the fastest of several rounds ({@link Bench#shares}), and on a
 * slow machine the limits grow with how much slower a fixed piece of work ran in those rounds ({@link Pace}).
 */
final class Budget {
    record Limit(int micros, int bytes) {
    }

    /** By kind of work, as {@link Bench} names it. Joining and changing island happen on a loading screen. */
    static final Map<String, Limit> LIMITS = Map.ofEntries(
            Map.entry("tick", new Limit(60, 500)),
            Map.entry("frame after tick", new Limit(60, 500)),
            Map.entry("fact action bar", new Limit(60, 500)),
            Map.entry("fact entities", new Limit(700, 10_000)),
            Map.entry("fact chat, busy", new Limit(400, 3_500)),
            Map.entry("fact scoreboard", new Limit(200, 1_500)),
            Map.entry("fact tab list", new Limit(1_000, 11_000)),
            Map.entry("fact menu contents", new Limit(1_500, 8_000)),
            Map.entry("fact menu opened", new Limit(800, 3_500)),
            Map.entry("slots after tick", new Limit(150, 1_000)),
            Map.entry("tooltip", new Limit(150, 1_200)));

    /**
     * For the made-up {@link Scenes}. The bytes are a little above the costliest feature on 2026-12-23 without the
     * compiler's escape analysis, which is the most a slow machine can show; the times are about ten times normal.
     */
    static final Map<String, Limit> SCENES = Map.ofEntries(
            Map.entry("inventory change", new Limit(400, 5_500)),
            Map.entry("player slots", new Limit(150, 1_000)),
            Map.entry("player slots unchanged", new Limit(100, 500)),
            Map.entry("player slots, menu", new Limit(250, 3_000)),
            Map.entry("player slots, menu unchanged", new Limit(100, 500)),
            Map.entry("diana tick", new Limit(150, 2_500)),
            Map.entry("diana frame", new Limit(100, 5_500)),
            Map.entry("diana mobs", new Limit(250, 6_000)),
            Map.entry("diana inventory", new Limit(400, 5_500)),
            Map.entry("diana held item", new Limit(1_000, 40_000)),
            Map.entry("diana chat", new Limit(700, 9_500)),
            Map.entry("diana burrow", new Limit(700, 7_500)),
            Map.entry("diana spade", new Limit(2_500, 40_000)),
            Map.entry("diana prices", new Limit(600, 13_000)),
            Map.entry("rift tick", new Limit(60, 600)),
            Map.entry("rift frame", new Limit(100, 4_500)),
            Map.entry("rift mobs", new Limit(200, 2_500)),
            Map.entry("rift inventory", new Limit(400, 9_000)),
            Map.entry("rift time", new Limit(100, 1_000)),
            Map.entry("rift sidebar", new Limit(100, 2_000)),
            Map.entry("rift chat", new Limit(150, 2_500)));

    /**
     * For {@link AreaScenes}, made the same way (#1258). {@code panel} holds for every panel
     * beside the menu together and for each feature alone.
     */
    static final Map<String, Limit> AREAS = Map.ofEntries(
            Map.entry("hunting box", new Limit(4_100, 44_500)),
            Map.entry("hunting box, slots", new Limit(145, 500)),
            Map.entry("hunting box, panel", new Limit(1_700, 24_500)),
            Map.entry("attributes", new Limit(4_500, 40_000)),
            Map.entry("attributes, slots", new Limit(145, 630)),
            Map.entry("attributes, panel", new Limit(1_500, 15_500)),
            Map.entry("confirm fusion", new Limit(600, 11_000)),
            Map.entry("confirm fusion, slots", new Limit(100, 500)),
            Map.entry("confirm fusion, panel", new Limit(300, 9_700)),
            Map.entry("fusion box", new Limit(3_100, 17_000)),
            Map.entry("fusion box, slots", new Limit(225, 500)),
            Map.entry("fusion box, panel", new Limit(1_050, 13_000)),
            Map.entry("forest tree", new Limit(1_350, 20_500)),
            Map.entry("forest tree, slots", new Limit(155, 2_050)),
            Map.entry("forest tree, panel", new Limit(1_850, 24_000)),
            Map.entry("bestiary", new Limit(1_450, 24_000)),
            Map.entry("bestiary, slots", new Limit(850, 2_000)),
            Map.entry("bestiary, panel", new Limit(1_650, 23_500)),
            Map.entry("mountain tree", new Limit(1_000, 19_000)),
            Map.entry("mountain tree, slots", new Limit(185, 5_100)),
            Map.entry("mountain tree, panel", new Limit(2_500, 48_500)),
            Map.entry("croesus", new Limit(590, 18_500)),
            Map.entry("croesus, slots", new Limit(205, 5_100)),
            Map.entry("croesus, panel", new Limit(890, 11_000)),
            Map.entry("party finder", new Limit(890, 20_500)),
            Map.entry("party finder, slots", new Limit(100, 630)),
            Map.entry("party finder, panel", new Limit(1_250, 11_000)),
            Map.entry("kuudra inventory", new Limit(340, 5_500)),
            Map.entry("kuudra tick", new Limit(200, 1_150)),
            Map.entry("kuudra mobs", new Limit(220, 3_300)),
            Map.entry("kuudra purse", new Limit(790, 9_000)),
            Map.entry("kuudra frame", new Limit(125, 3_900)),
            Map.entry("isle purse", new Limit(260, 13_500)),
            Map.entry("isle frame", new Limit(100, 1_400)),
            Map.entry("sludge tick", new Limit(100, 500)),
            Map.entry("sludge mobs", new Limit(440, 4_500)),
            Map.entry("crowd tick", new Limit(100, 500)),
            Map.entry("crowd mobs", new Limit(100, 2_350)),
            Map.entry("dungeon tick", new Limit(100, 600)),
            Map.entry("dungeon map tick", new Limit(100, 3_600)),
            Map.entry("dungeon map frame", new Limit(190, 9_000)),
            Map.entry("dungeon sidebar", new Limit(520, 5_200)),
            Map.entry("dungeon mobs", new Limit(240, 10_500)),
            Map.entry("dungeon frame", new Limit(190, 5_100)),
            Map.entry("garden tick", new Limit(100, 500)),
            Map.entry("garden harvest", new Limit(660, 16_000)),
            Map.entry("garden frame", new Limit(100, 1_450)),
            Map.entry("mining tick", new Limit(100, 500)),
            Map.entry("mined block", new Limit(185, 4_200)),
            Map.entry("mining frame", new Limit(100, 1_900)),
            Map.entry("souls tick", new Limit(100, 900)),
            Map.entry("soul found", new Limit(700, 36_000)),
            Map.entry("souls frame", new Limit(100, 10_500)));

    /**
     * For {@link Warps}: what one feature may take to stop and start again on an island, all of it in one frame. The
     * costliest took 111,000 bytes on 2026-12-25 (a card for each of 24 remembered tab list sections), the next 80,000.
     */
    static final Limit WARP = new Limit(12_000, 140_000);
    /** What a feature may take of a warp on average, over all that start: 5,000 to 5,900 bytes on 2026-12-25. */
    static final int WARP_EACH = 7_500;

    /** For {@link PlayScenes}, made the same way. */
    static final Map<String, Limit> PLAY = Map.ofEntries(
            Map.entry("role tick", new Limit(240, 1_500)),
            Map.entry("role mobs", new Limit(200, 900)),
            Map.entry("role sidebar", new Limit(1_200, 5_000)),
            Map.entry("role frame", new Limit(120, 2_600)),
            Map.entry("own tick", new Limit(100, 500)),
            Map.entry("own sidebar", new Limit(1_600, 7_000)),
            Map.entry("own chat", new Limit(600, 12_000)),
            Map.entry("own frame", new Limit(100, 650)),
            Map.entry("replace line", new Limit(110, 600)),
            Map.entry("translate tooltip", new Limit(100, 3_000)),
            Map.entry("marks unchanged", new Limit(100, 100)),
            Map.entry("marks moved", new Limit(100, 5_000)),
            Map.entry(GuideScenes.MOBS, new Limit(100, 750)),
            Map.entry(GuideScenes.FRAME, new Limit(100, 800)));

    /** For {@link MomentScenes}, made the same way. */
    static final Map<String, Limit> MOMENTS = Map.ofEntries(
            Map.entry("build frame", new Limit(200, 1_800)),
            Map.entry("build mobs", new Limit(540, 3_350)),
            Map.entry("build tick", new Limit(200, 500)),
            Map.entry("commission frame", new Limit(200, 3_900)),
            Map.entry("commission particle", new Limit(200, 500)),
            Map.entry("commission mobs", new Limit(200, 2_950)),
            Map.entry("commission tab", new Limit(1_720, 27_000)),
            Map.entry("commission tick", new Limit(200, 2_500)),
            Map.entry("dragon flame", new Limit(220, 2_100)),
            Map.entry("dragon frame", new Limit(200, 4_350)),
            Map.entry("dragon mobs", new Limit(200, 700)),
            Map.entry("dragon tick", new Limit(200, 500)),
            Map.entry("egg chat", new Limit(200, 2_200)),
            Map.entry("egg frame", new Limit(200, 7_500)),
            Map.entry("egg mobs", new Limit(200, 1_250)),
            Map.entry("egg tick", new Limit(200, 500)),
            Map.entry("goldor block", new Limit(660, 10_000)),
            Map.entry("goldor frame", new Limit(200, 4_100)),
            Map.entry("goldor mobs", new Limit(460, 8_000)),
            Map.entry("goldor tick", new Limit(200, 500)),
            Map.entry("hotspot frame", new Limit(200, 500)),
            Map.entry("hotspot mobs", new Limit(270, 3_000)),
            Map.entry("hotspot particle", new Limit(200, 500)),
            Map.entry("hotspot tick", new Limit(200, 500)),
            Map.entry("hover", new Limit(700, 14_000)),
            Map.entry("hover unchanged", new Limit(200, 650)),
            Map.entry("nest frame", new Limit(200, 950)),
            Map.entry("nest mobs", new Limit(200, 750)),
            Map.entry("nest sidebar", new Limit(270, 3_050)),
            Map.entry("nest tick", new Limit(200, 500)),
            Map.entry("puzzle boulder", new Limit(770, 58_000)),
            Map.entry("puzzle creeper", new Limit(580, 12_500)),
            Map.entry("puzzle frame", new Limit(200, 2_050)),
            Map.entry("puzzle ice fill", new Limit(1_030, 38_000)),
            Map.entry("puzzle ice path", new Limit(1_220, 33_500)),
            Map.entry("puzzle tick", new Limit(200, 500)),
            Map.entry("shaft frame", new Limit(200, 500)),
            Map.entry("shaft mobs", new Limit(200, 700)),
            Map.entry("shaft tick", new Limit(200, 500)));
    /** For every terminal: its repaint, the marks on its slots, and what stands beside it. */
    static final Map<String, Limit> TERMINALS = Map.of("", new Limit(200, 10_500),
            ", slots", new Limit(200, 1_800), ", panel", new Limit(510, 6_500));

    /**
     * One limit for every guide and one for every island by the last word of the work, so that a new guide or island
     * has one as well. Made the same way.
     */
    static final Map<String, Limit> GUIDES = Map.of("still", new Limit(120, 1_000), "walk", new Limit(450, 2_400),
            "off", new Limit(350, 2_350));
    static final Map<String, Limit> ISLANDS = Map.of("tick", new Limit(100, 600), "mobs", new Limit(450, 3_600),
            "frame", new Limit(100, 1_100), "inventory", new Limit(700, 9_500));
    /**
     * For one line of chat, whatever it says. It is heard once a round, so a pause of the machine is all there is to its
     * time: only a disaster counts. The costliest saves a long list for each of several drops.
     */
    static final Limit LINE = new Limit(10_000, 95_000);

    /** Work of one feature that already cost far more than the rest. Make it cheaper and drop its line; add none. */
    record Own(String work, String owner) {
    }

    static final Map<Own, Limit> OWN = Map.of();

    private Budget() {
    }

    /** Every owner over a limit, in words; empty when all is well. */
    static List<String> over(Bench.Shares shares) {
        List<String> out = new ArrayList<>();
        over(LIMITS, shares, out);
        over(SCENES, shares, out);
        over(AREAS, shares, out);
        over(PLAY, shares, out);
        over(MOMENTS, shares, out);
        Map<String, Limit> tour = new TreeMap<>();
        shares.counts().keySet().forEach(work -> limit(work).ifPresent(limit -> tour.put(work, limit)));
        over(tour, shares, out);
        shares.owners().keySet().stream().filter(Warps::isWarp).forEach(work -> {
            over(Map.of(work, WARP), shares, out);
            long each = (long) shares.owners().get(work).stream().filter(Budget::onClientThread)
                    .mapToLong(CostMeter.Cost::bytes).average().orElse(0) / shares.counts().get(work);
            if (each > WARP_EACH) {
                out.add(String.format(Locale.ROOT, "all features, each \"%s\": %,d bytes a feature of %,d",
                        work, each, WARP_EACH));
            }
        });
        return out;
    }

    private static Optional<Limit> limit(String work) {
        if (work.startsWith(MomentScenes.TERMINAL)) {
            int comma = work.indexOf(',');
            return Optional.ofNullable(TERMINALS.get(comma < 0 ? "" : work.substring(comma)));
        }
        String kind = work.substring(work.lastIndexOf(' ') + 1);
        return Optional.ofNullable(work.startsWith(TourScenes.LINE) ? LINE : work.startsWith(TourScenes.AT) ? ISLANDS.get(kind)
                : work.startsWith(GuideScenes.GUIDE) ? GUIDES.get(kind) : null);
    }

    /** Files are loaded and saved on a thread of their own in the game. Here everything runs on one. */
    static boolean onClientThread(CostMeter.Cost cost) {
        return !cost.owner().equals(ReplayHarness.BACKGROUND);
    }

    private static void over(Map<String, Limit> limits, Bench.Shares shares, List<String> out) {
        limits.forEach((work, common) -> {
            long count = shares.counts().getOrDefault(work, 0L);
            for (CostMeter.Cost cost : shares.owners().getOrDefault(work, List.of())) {
                if (!onClientThread(cost)) {
                    continue;
                }
                Limit limit = OWN.getOrDefault(new Own(work, cost.owner().toString()), common);
                double micros = cost.nanos() / 1e3 / count;
                long bytes = cost.bytes() / count;
                double allowed = limit.micros() * shares.slowness();
                if (micros > allowed || bytes > limit.bytes()) {
                    out.add(String.format(Locale.ROOT, "%s, each \"%s\": %.1f us of %.0f, %,d bytes of %,d",
                            cost.owner(), work, micros, allowed, bytes, limit.bytes()));
                }
            }
        });
    }
}
