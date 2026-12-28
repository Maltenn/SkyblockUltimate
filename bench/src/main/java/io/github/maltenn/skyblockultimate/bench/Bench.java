package io.github.maltenn.skyblockultimate.bench;

import com.sun.management.ThreadMXBean;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.core.item.SlotOverlayRegistry;
import io.github.maltenn.skyblockultimate.core.item.TooltipRegistry;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * Replays the live recordings through every feature, wired as in the game, and prints what each
 * kind of work costs on the client thread: time and allocated bytes. Every feature is on.
 *
 * <p>The recordings hold few chat lines and no entities, so both are made up: a busy lobby's chat,
 * and {@value #MOBS} mobs with name tags that walk, sent five times a second as the game does.
 */
public final class Bench {
    private static final int WARMUP = 5;
    private static final int MEASURED = 3;
    private static final int FRAMES_PER_TICK = 3;
    private static final int MOBS = 60;
    private static final int OWNERS = 8;
    private static final int LINES = 20;
    private static final int MEMORY_ROUNDS = 8;
    private static final int IDLE_BYTES = 2_000;
    private static CostMeter meter;
    private static Pace pace;
    private static final int PACE_EVERY = 1_000;
    private static long measured;
    /** Changes every made-up mob and player, so a round never sees the ones before it again. */
    private static int strangers;
    private static final ThreadMXBean THREAD = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    /** Lines most features do not care about, which is what most chat is. */
    private static final List<Facts.Chat> CHAT = Stream.of(
            "[MVP+] SomePlayer: selling hyperion, visit me",
            "[245] ♫ [VIP] Another_One: lf party f7 need tank",
            "Party > [MVP++] Leader: ready in a minute",
            "Guild > [VIP+] Member [Off]: gg on the drop",
            "Co-op > [MVP] Friend: put the logs in the chest",
            "From [MVP+] SomePlayer: hey are you free later",
            "You have 3 unclaimed auctions",
            "There are blocks in the way!",
            "This ability is on cooldown for 3s.",
            "Your Implosion hit 4 enemies for 1,234,567.8 damage.",
            "RARE DROP! Enchanted Diamond (+212% ✯ Magic Find)",
            "[Bazaar] Bought 64x Enchanted Coal for 12,345 coins!",
            "[NPC] Jerry: Your Skyblock Profile is not looking so good.",
            "-----------------------------------------------------",
            "Warping...",
            "").map(t -> new Facts.Chat(new GameText(t, t), false)).toList();
    private static final Logger ROOT = Logger.getLogger("");

    private Bench() {
    }

    public static void main(String[] args) throws IOException {
        ROOT.setLevel(Level.WARNING);
        long start = System.nanoTime();
        List<ModuleDescriptor> loaded = modules();
        long descriptors = System.nanoTime();
        List<Recording> recordings = recordings(Path.of(args[0]));
        Path folder = Files.createTempDirectory("sbu-bench");
        try {
            long before = System.nanoTime();
            ReplayHarness cold = harness(folder, 0);
            long built = System.nanoTime();
            cold.play(recordings.getLast());
            System.out.printf(Locale.ROOT, "Startup, cold: module list %.0f ms, kernel and services %.0f ms (%d features)%n",
                    (descriptors - start) / 1e6, (built - before) / 1e6,
                    loaded.stream().mapToInt(m -> m.features().size()).sum());
            run(recordings, folder);
        } finally {
            try (Stream<Path> files = Files.walk(folder)) {
                files.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
            }
        }
    }

    static List<Recording> recordings(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.sorted().map(Recording::read).toList();
        }
    }

    static List<ModuleDescriptor> modules() {
        List<ModuleDescriptor> modules = new ArrayList<>();
        ServiceLoader.load(ModuleProvider.class).forEach(p -> modules.addAll(p.modules()));
        return modules;
    }

    static final long START = Instant.parse("2026-12-14T18:00:00Z").toEpochMilli();

    private static ReplayHarness harness(Path folder, int run) {
        long[] millis = {START};
        return ReplayHarness.withServices(folder.resolve("run-" + run),
                () -> Instant.ofEpochMilli(millis[0] += 1), f -> true,
                modules().toArray(ModuleDescriptor[]::new));
    }

    private static void run(List<Recording> recordings, Path folder) {
        Map<String, Cost> costs = new TreeMap<>();
        Counter painter = new Counter();
        for (int i = 0; i < WARMUP + MEASURED; i++) {
            if (i == WARMUP) {
                costs.clear();
            }
            ReplayHarness harness = harness(folder, i + 1);
            for (Recording recording : recordings) {
                replay(harness, recording, painter, costs);
            }

            if (!harness.errors().isEmpty()) {
                System.out.println("ERRORS " + harness.errors().size() + ": " + harness.errors().getFirst());
            }
        }
        Shares shares = shares(recordings, folder.resolve("metered"), 0);
        shares.print();
        Shares scenes = scenes(folder.resolve("scenes"), 2);
        scenes.print();
        Shares tour = tour(folder.resolve("tour"), 1);
        tour.print();
        unseen(List.of(shares, scenes, tour));
        Shares warps = Warps.shares(folder.resolve("warps"), 3);
        Warps.print(warps);
        Stream.of(shares, scenes, tour, warps).flatMap(some -> Budget.over(some).stream())
                .forEach(over -> System.out.println("OVER BUDGET " + over));
        memory(recordings, folder.resolve("memory"));
        System.out.printf(Locale.ROOT, "%n%-18s %8s %10s %10s %10s%n", "work", "count", "mean us", "worst us", "bytes");
        costs.forEach((name, cost) -> System.out.printf(Locale.ROOT, "%-18s %8d %10.2f %10.0f %10d%n", name,
                cost.count / MEASURED, cost.nanos / 1e3 / cost.count, cost.worst / 1e3, cost.bytes / cost.count));
    }

    /**
     * Who each kind of work was for: how often it happened, and what every owner took of it.
     *
     * @param slowness how many times slower than normal the machine was then ({@link Pace})
     */
    record Shares(Map<String, Long> counts, Map<String, List<CostMeter.Cost>> owners, double slowness) {
        Shares(Map<String, Long> counts, Map<String, List<CostMeter.Cost>> owners) {
            this(counts, owners, 1);
        }

        private void print() {
            System.out.printf("%n%-18s %-38s %9s %9s%n", "work", "costliest", "mean us", "bytes");
            owners.forEach((work, list) -> (work.startsWith(TourScenes.LINE) ? Stream.<CostMeter.Cost>empty() : list.stream())
                    .sorted(Comparator.comparingLong((CostMeter.Cost c) -> -c.bytes() / 4 - c.nanos())).limit(OWNERS)
                    .forEach(cost -> System.out.printf(Locale.ROOT, "%-18s %-38s %9.2f %9d%n", work, cost.owner(),
                            cost.nanos() / 1e3 / counts.get(work), cost.bytes() / counts.get(work))));
            // The panel limit covers all providers together. Show the remainder separately so
            // a costly provider cannot be mistaken for layout work. Sum before rounding.
            owners.forEach((work, list) -> {
                if (!work.endsWith(", panel")) return;
                long bytes = 0;
                for (var cost : list) {
                    bytes += cost.owner().equals(AreaScenes.PANELS) ? cost.bytes() : -cost.bytes();
                }
                System.out.printf(Locale.ROOT, "%-18s %-38s %9s %9d%n", work, "registry and layout only",
                        "", bytes / counts.get(work));
            });
            // Nearly two thousand lines of chat: the costliest are enough.
            owners.entrySet().stream().filter(line -> line.getKey().startsWith(TourScenes.LINE))
                    .flatMap(line -> line.getValue().stream().filter(cost -> !cost.owner().equals(ReplayHarness.BACKGROUND))
                            .map(cost -> Map.entry(line.getKey(), cost)))
                    .sorted(Comparator.comparingLong(entry -> -entry.getValue().bytes())).limit(LINES)
                    .forEach(entry -> System.out.printf(Locale.ROOT, "%-38s %9.2f %9d  %s%n", entry.getValue().owner(),
                            entry.getValue().nanos() / 1e3, entry.getValue().bytes(), entry.getKey()));
        }
    }

    /** The features that nothing above made do more than a few checks: their cost is not known, and no budget holds for them. */
    private static void unseen(List<Shares> all) {
        Map<String, Long> bytes = new TreeMap<>();
        modules().forEach(module -> module.features().forEach(feature -> bytes.put(feature.id().toString(), 0L)));
        all.forEach(shares -> shares.owners().values().forEach(costs -> costs.forEach(cost ->
                bytes.computeIfPresent(cost.owner().toString(), (id, sum) -> sum + cost.bytes()))));
        List<String> idle = bytes.entrySet().stream().filter(e -> e.getValue() < IDLE_BYTES).map(Map.Entry::getKey).toList();
        System.out.printf(Locale.ROOT, "%nFeatures that did next to nothing: %d of %d%n%s%n", idle.size(), bytes.size(),
                String.join(" ", idle));
    }

    /**
     * Replays everything {@code warmup} times and once more, each time in a new game and with the meter on, which
     * slows it down. The bytes are the last round's. The time is each owner's fastest round: work that is really slow
     * is slow every time, while a pause of the machine (another process, the garbage collector) hits one round, and
     * some kinds of work happen so rarely that a pause of a few milliseconds is more than their whole budget.
     */
    static Shares shares(List<Recording> recordings, Path folder, int warmup) {
        return shares(recordings, folder, warmup, game -> {});
    }

    static Shares shares(List<Recording> recordings, Path folder, int warmup,
                         java.util.function.Consumer<ReplayHarness> setup) {
        List<Shares> rounds = new ArrayList<>();
        for (int i = 0; i <= warmup; i++) {
            ReplayHarness harness = harness(folder, i);
            setup.accept(harness);
            rounds.add(round((painter, table) -> recordings.forEach(r -> replay(harness, r, painter, table))));
        }
        return fastest(rounds);
    }

    /** {@link #shares(List, Path, int)} for the made-up {@link Scenes}, with {@code extra} modules beside the mod's own. */
    static Shares scenes(Path folder, int warmup, ModuleDescriptor... extra) {
        return played(folder, warmup, START, Scenes::play, extra);
    }

    /** The same for {@link GuideScenes} and {@link TourScenes}. */
    static Shares tour(Path folder, int warmup, ModuleDescriptor... extra) {
        return tour(folder, warmup, START, extra);
    }

    /** The same, begun at another hour of the SkyBlock calendar: what runs then costs something then. */
    static Shares tour(Path folder, int warmup, long start, ModuleDescriptor... extra) {
        return played(folder, warmup, start, Scenes::tour, extra);
    }

    private interface Play {
        void in(ReplayHarness game, long[] millis, Painter painter, Map<String, Cost> table);
    }

    private static Shares played(Path folder, int warmup, long start, Play play, ModuleDescriptor... extra) {
        List<ModuleDescriptor> modules = new ArrayList<>(modules());
        modules.addAll(List.of(extra));
        List<Shares> rounds = new ArrayList<>();
        for (int i = 0; i <= warmup; i++) {
            long[] millis = {start};
            ReplayHarness game = ReplayHarness.withServices(folder.resolve("run-" + i),
                    () -> Instant.ofEpochMilli(millis[0]), f -> true, modules.toArray(ModuleDescriptor[]::new));
            rounds.add(round((painter, table) -> play.in(game, millis, painter, table)));
            // There is no game to play a sound here.
            var errors = game.errors().stream().filter(error -> !error.startsWith("problem: Sound unavailable")).toList();
            if (!errors.isEmpty()) {
                throw new IllegalStateException("A scene failed: " + errors);
            }
        }
        return fastest(rounds);
    }

    static Shares round(BiConsumer<Painter, Map<String, Cost>> play) {
        Map<String, Cost> table = new TreeMap<>();
        pace = new Pace();
        meter = CostMeter.start();
        try {
            play.accept(new Counter(), table);
            pace.sample();
            Map<String, Long> counts = new TreeMap<>();
            Map<String, List<CostMeter.Cost>> owners = new TreeMap<>();
            table.forEach((work, cost) -> {
                counts.put(work, cost.count);
                owners.put(work, work.endsWith(", panel") ? together(AreaScenes.PANELS, meter.costs(work))
                        : work.equals("diana held item") ? together(Scenes.HELD, meter.costs(work)) : meter.costs(work));
            });
            return new Shares(counts, owners, pace.slowness());
        } finally {
            CostMeter.stop();
            meter = null;
            pace = null;
        }
    }

    /**
     * {@code all} is what everyone takes together: for {@link AreaScenes#PANELS} all panels, layout included, for
     * {@link Scenes#HELD} all who read the item in the hand. The features stay in the list.
     */
    private static List<CostMeter.Cost> together(Id all, List<CostMeter.Cost> costs) {
        List<CostMeter.Cost> out = new ArrayList<>(costs);
        out.removeIf(cost -> cost.owner().equals(all));
        out.addFirst(new CostMeter.Cost(all, costs.stream().mapToLong(CostMeter.Cost::calls).sum(),
                costs.stream().mapToLong(CostMeter.Cost::nanos).sum(), costs.stream().mapToLong(CostMeter.Cost::bytes).sum()));
        return out;
    }

    /**
     * Looks twice when somebody was over budget, and keeps the faster time of each. One pause of the machine or a compiler
     * that comes late makes few calls look slow, seldom the same ones twice; the bytes are those of the second look.
     */
    static Shares lookedAt(java.util.function.IntFunction<Shares> look) {
        Shares first = look.apply(0);
        return Budget.over(first).isEmpty() ? first : fastest(List.of(first, look.apply(1)));
    }

    /** The last round, with every owner's shortest time of all rounds. */
    static Shares fastest(List<Shares> rounds) {
        Shares last = rounds.getLast();
        Map<String, List<CostMeter.Cost>> owners = new TreeMap<>();
        last.owners().forEach((work, costs) -> owners.put(work, costs.stream().map(cost -> {
            long nanos = rounds.stream().flatMap(round -> round.owners().getOrDefault(work, List.of()).stream())
                    .filter(other -> other.owner().equals(cost.owner())).mapToLong(CostMeter.Cost::nanos).min().orElseThrow();
            return new CostMeter.Cost(cost.owner(), cost.calls(), nanos, cost.bytes());
        }).toList()));
        return new Shares(last.counts(), owners, rounds.stream().mapToDouble(Shares::slowness).min().orElse(1));
    }

    /** Plays the same hours over and over in one game, each time with new mobs and players: what is kept must level off. */
    private static void memory(List<Recording> recordings, Path folder) {
        ReplayHarness harness = harness(folder, 0);
        Counter painter = new Counter();
        StringBuilder line = new StringBuilder("Memory kept after each round, MB (the recordings and games before"
                + " this one are most of it, `:bench:longSession` has the mod alone):");
        for (int round = 1; round <= MEMORY_ROUNDS; round++) {
            strangers = round;
            for (Recording recording : recordings) {
                replay(harness, recording, painter, new TreeMap<>());
            }
            System.gc();
            Runtime runtime = Runtime.getRuntime();
            line.append(String.format(Locale.ROOT, " %.1f", (runtime.totalMemory() - runtime.freeMemory()) / 1e6));
        }
        strangers = 0;
        System.out.println();
        System.out.println(line);
        if (harness.hud() == null) {
            throw new AssertionError(); // keeps the harness alive until the last measurement
        }
    }

    private static void replay(ReplayHarness harness, Recording recording, Painter painter, Map<String, Cost> costs) {
        long tick = 0;
        HudSpace space = HudSpace.of(960, 540, 2, harness.hud().layout());
        for (TimedFact timed : recording.facts()) {
            // Long idle stretches add nothing: cap them so the table shows play, not waiting.
            tick = Math.max(tick, timed.tick() - 40);
            for (; tick < timed.tick(); tick++) {
                measure(costs, "tick", () -> harness.ticks(1));
                if (tick % 20 == 0) {
                    Fact line = chat(tick);
                    measure(costs, "fact chat, busy", () -> harness.accept(line));
                }
                if (tick % 4 == 0 && harness.session().context().onSkyblock()) {
                    Facts.Entities crowd = crowd(tick);
                    measure(costs, "fact entities", () -> harness.accept(crowd));
                }
                harness.kernel().services().get(SkyblockState.class).menu()
                        .ifPresent(menu -> menuFrames(harness, menu, costs));
                for (int f = 0; f < FRAMES_PER_TICK; f++) {
                    measure(costs, f == 0 ? "frame after tick" : "frame unchanged",
                            () -> harness.hud().frame(painter, space, Map.of(), null));
                }
            }
            measure(costs, "fact " + name(timed.fact()), () -> harness.accept(timed.fact()));
            if (timed.fact() instanceof Facts.Location && harness.session().context().onSkyblock()) {
                var tab = new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                        List.of(GameText.of("Info"), GameText.of("Skills: 55.3"),
                                GameText.of("Commissions:"), GameText.of(" Goblin Slayer: 40%")));
                measure(costs, "fact tab list", () -> harness.accept(tab));
            }
        }
    }

    private static String name(Fact fact) {
        return fact instanceof Facts.Chat chat && chat.actionBar() ? "action bar"
                : fact.getClass().getSimpleName().replaceAll("(?<=[a-z])(?=[A-Z])", " ").toLowerCase(Locale.ROOT);
    }

    /** The items of the open menu, made once per menu as the game's item reader does. */
    private static final Map<MenuItem, Optional<SkyblockItem>> ITEMS = new IdentityHashMap<>();
    private static Menu itemsOf;

    /** What an open menu asks for: every slot's marks each frame, and the tooltip of one item. */
    private static void menuFrames(ReplayHarness harness, Menu menu, Map<String, Cost> costs) {
        if (itemsOf != menu) {
            itemsOf = menu;
            ITEMS.clear();
            menu.items().forEach(slot -> ITEMS.put(slot, item(slot)));
        }
        SlotOverlayRegistry overlays = harness.services().slotOverlays();
        for (int f = 0; f < FRAMES_PER_TICK; f++) {
            measure(costs, f == 0 ? "slots after tick" : "slots unchanged", () -> slots(overlays, menu));
        }
        ITEMS.values().stream().flatMap(Optional::stream).findFirst().ifPresent(item -> measure(costs, "tooltip",
                () -> {
                    TooltipRegistry tooltips = harness.services().tooltips();
                    tooltips.ownedEdits(item, false);
                    tooltips.priceCard(item);
                    tooltips.ownedLinesBesideCard(item, false);
                }));
    }

    /** The calls {@code ItemHooks.drawSlots} makes for a menu's own slots. */
    private static void slots(SlotOverlayRegistry overlays, Menu menu) {
        Optional<Menu> open = Optional.of(menu);
        for (int i = 0; i < menu.slots(); i++) {
            Optional<MenuItem> slot = menu.item(i);
            if (slot.isEmpty() || overlays.menuSlotDecoration(slot.get(), menu).isPresent()) {
                continue;
            }
            Optional<SkyblockItem> item = ITEMS.get(slot.get());
            if (item.isPresent()) {
                overlays.decoration(item.get(), open);
            } else {
                overlays.iconDecoration(slot.get().name(), slot.get().lore(), open);
            }
        }
    }

    private static Optional<SkyblockItem> item(MenuItem slot) {
        return slot.skyblockId().flatMap(id -> ItemReader.read(Map.of("id", id), slot.name(), slot.lore(), slot.count()));
    }

    private static Fact chat(long tick) {
        Facts.Chat line = CHAT.get((int) (tick / 20 % CHAT.size()));
        if (strangers == 0) {
            return line;
        }
        String text = line.text().plain().replaceFirst("(?<=] )\\w+", "Stranger" + strangers + "_" + tick);
        return new Facts.Chat(new GameText(text, text), false);
    }

    private static Facts.Entities crowd(long tick) {
        List<Facts.SeenEntity> seen = new ArrayList<>();
        // A new crowd every ten seconds while strangers come by.
        int id = 1000 + (strangers == 0 ? 0 : (int) ((strangers * 100_000L + tick / 200) * MOBS * 2));
        for (int i = 0; i < MOBS; i++) {
            double x = i % 10 * 3 + Math.sin((tick + i) / 20.0);
            double z = i / 10 * 3.0;
            seen.add(new Facts.SeenEntity(id + i, "mob", "Zombie", x, 70, z, 0.6, 1.95));
            seen.add(new Facts.SeenEntity(id + MOBS + i, "name_tag",
                    "[Lv15] Zombie " + (100 + (tick / 20 + i) % 100) + "/200❤", x, 72, z, 0, 0));
        }
        return new Facts.Entities("Player", 10, 70, 10, seen);
    }

    static void measure(Map<String, Cost> costs, String name, Runnable work) {
        Cost cost = costs.computeIfAbsent(name, n -> new Cost());
        if (meter != null) {
            meter.work(name);
        }
        long bytes = THREAD.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        work.run();
        long nanos = System.nanoTime() - start;
        cost.bytes += THREAD.getCurrentThreadAllocatedBytes() - bytes;
        cost.nanos += nanos;
        cost.worst = Math.max(cost.worst, nanos);
        cost.count++;
        if (pace != null && ++measured % PACE_EVERY == 0) {
            pace.sample();
        }
    }

    /** Lays a preset under the settings, as a player with it has. Until then a harness is on Balanced. */
    static ReplayHarness preset(ReplayHarness game, String level) {
        var presets = game.kernel().presets();
        presets.begin(level.equals(Presets.EVERYTHING), problem -> {
            throw new IllegalStateException(problem);
        });
        presets.pick(level);
        presets.setLayout(game.hud().layout());
        game.kernel().features().refresh();
        return game;
    }

    /**
     * What a player with a preset pays, over the live recordings and with only the features on that are on for them:
     * microseconds and bytes for each tick and each frame after one.
     */
    static Map<String, double[]> cost(List<Recording> recordings, Path folder, String level, int rounds) {
        Map<String, double[]> out = new TreeMap<>();
        for (int i = 0; i < rounds; i++) {
            long[] millis = {START};
            ReplayHarness game = preset(ReplayHarness.withServices(folder.resolve(level + "-" + i),
                    () -> Instant.ofEpochMilli(millis[0] += 1), modules().toArray(ModuleDescriptor[]::new)), level);
            Map<String, Cost> table = new TreeMap<>();
            Painter painter = new Counter();
            recordings.forEach(recording -> replay(game, recording, painter, table));
            for (String work : List.of("tick", "frame after tick", "frame unchanged", "fact entities")) {
                Cost cost = table.get(work);
                double micros = cost.nanos / 1e3 / cost.count;
                double[] before = out.get(work);
                out.put(work, new double[] {before == null ? micros : Math.min(before[0], micros), cost.bytes / (double) cost.count});
            }
        }
        return out;
    }

    static final class Cost {
        private long count;
        private long nanos;
        private long worst;
        private long bytes;
    }

    static Painter nothing() {
        return new Counter();
    }

    /** Takes the drawing calls and draws nothing. */
    private static final class Counter implements Painter {
        private long calls;

        @Override
        public void fillRect(float x, float y, float width, float height, float radius, int argb) {
            calls++;
        }

        @Override
        public void strokeRect(float x, float y, float width, float height, float lineWidth, float radius, int argb) {
            calls++;
        }

        @Override
        public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
            calls++;
        }

        @Override
        public void item(String itemId, float x, float y, float size) {
            calls++;
        }

        @Override
        public void pushClip(float x, float y, float width, float height) {
            calls++;
        }

        @Override
        public void popClip() {
            calls++;
        }

        @Override
        public void pushTransform(float translateX, float translateY, float scale) {
            calls++;
        }

        @Override
        public void popTransform() {
            calls++;
        }
    }
}
