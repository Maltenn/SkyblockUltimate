package io.github.maltenn.skyblockultimate.bench;

import com.sun.management.ThreadMXBean;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.management.JMException;
import javax.management.ObjectName;

/**
 * Hours of made-up play in one game, every feature on, to see what grows: memory, the time of a tick and the saved
 * files (docs/testing.md). The player warps every three minutes to another island and server, meets new players and
 * mobs, and reads every text the pattern catalogue has an example of, each time with other numbers and names.
 *
 * <p>Arguments: hours of play, and how many classes to name that grew most between a quarter of the way and the end.
 */
public final class LongSession {
    private static final int TICKS_PER_HOUR = 72_000;
    private static final int TICKS_PER_VISIT = 3_600;
    private static final int MOBS = 25;
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final List<String> MODES = List.of("hub", "dynamic", "garden", "mining_3", "crystal_hollows",
            "mineshaft", "combat_1", "combat_3", "crimson_isle", "kuudra", "dungeon", "dungeon_hub", "rift",
            "foraging_1", "foraging_2", "fishing_1", "farming_1", "winter", "mining_2", "foraging_3");
    /** One profile for the whole session. */
    private static final Pattern PROFILE_LINE = Pattern.compile("Profile ID|You are playing on|Your profile was");
    private static final Pattern DIGITS = Pattern.compile("[1-9]\\d*");
    private static final Pattern PLAYER = Pattern.compile("(?<=\\[(?:VIP|VIP\\+|MVP|MVP\\+|MVP\\+\\+)] )\\w{3,16}");

    private final Random random = new Random(1249);
    private final long[] millis = {Instant.parse("2026-12-14T18:00:00Z").toEpochMilli()};
    private final ReplayHarness game;
    private final ValuePublisher<SkyblockItem> hand;
    private final List<String> chat = new ArrayList<>();
    private final List<String> sidebar = new ArrayList<>();
    private final List<String> tab = new ArrayList<>();
    private final List<String> menus = new ArrayList<>();
    private Vec3 feet = new Vec3(.5, 70, .5);
    private long ticks;
    private int visits;

    LongSession(Path folder, ModuleDescriptor... modules) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(millis[0]), f -> true, modules);
        game.showEveryCard();
        game.kernel().features().introduce(); // as the title screen does, or each new island would seem to leak
        hand = game.session().values().publish(SkyblockValues.HELD_ITEM);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() {
                return true;
            }

            @Override public Optional<Vec3> feet() {
                return Optional.of(feet);
            }
        });
        for (int i = 0; i < 36; i++) {
            String id = Scenes.item(i, 0).id();
            game.prices().bazaar(id, 1_200, 1_000).lowestBin(id, 1_500_000);
        }
        for (var entry : game.session().patterns().entries()) {
            String key = entry.declared().key().value();
            if (!key.startsWith("profile.")) {
                (key.startsWith("sidebar.") ? sidebar : key.startsWith("tab.") ? tab : key.startsWith("menu.") ? menus
                        : chat).addAll(entry.declared().examples().stream()
                        .filter(text -> !PROFILE_LINE.matcher(text).lookingAt()).toList());
            }
        }
    }

    public static void main(String[] args) throws IOException, JMException {
        Logger.getLogger("").setLevel(Level.SEVERE);
        int hours = args.length > 0 ? Integer.parseInt(args[0]) : 8;
        int named = args.length > 1 ? Integer.parseInt(args[1]) : 25;
        Path folder = Files.createTempDirectory("sbu-long");
        try {
            double alone = used();
            double classes = classMemory();
            int loaded = ManagementFactory.getClassLoadingMXBean().getLoadedClassCount();
            var session = new LongSession(folder, Bench.modules().toArray(ModuleDescriptor[]::new));
            System.out.printf(Locale.ROOT, "%d chat, %d sidebar, %d tab and %d menu texts%n", session.chat.size(),
                    session.sidebar.size(), session.tab.size(), session.menus.size());
            System.out.printf("%5s %7s %9s %10s %9s %9s %8s%n", "hour", "warps", "kept MB", "tick us", "tick B",
                    "files KB", "errors");
            Map<String, long[]> early = Map.of();
            for (int hour = 1; hour <= hours; hour++) {
                System.out.println(session.hour(hour, folder));
                if (hour == Math.max(1, hours / 4)) {
                    early = histogram();
                }
            }
            double kept = session.kept() - alone;
            Map<String, long[]> late = histogram();
            Map<String, long[]> first = early;
            System.out.printf("%n%-90s %12s %12s%n", "grew most", "objects", "bytes");
            late.entrySet().stream().sorted(Comparator.comparingLong((Map.Entry<String, long[]> e) ->
                    first.getOrDefault(e.getKey(), new long[2])[1] - e.getValue()[1])).limit(named).forEach(e -> {
                        long[] was = first.getOrDefault(e.getKey(), new long[2]);
                        System.out.printf(Locale.ROOT, "%-90s %,12d %,12d%n", e.getKey(), e.getValue()[0] - was[0],
                                e.getValue()[1] - was[1]);
                    });
            System.out.printf(Locale.ROOT, "%nThe mod keeps %.1f MB of objects and %.1f MB for %,d classes, lambdas included%n%n",
                    kept, classMemory() - classes,
                    ManagementFactory.getClassLoadingMXBean().getLoadedClassCount() - loaded);
            session.files(folder).entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                    .limit(12).forEach(f -> System.out.printf(Locale.ROOT, "%,10d B %s%n", f.getValue(), f.getKey()));
            session.game.errors().stream().distinct().limit(20).forEach(System.out::println);
        } finally {
            try (Stream<Path> files = Files.walk(folder)) {
                files.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
            }
        }
    }

    /** Plays one hour and says what it cost and left behind. */
    private String hour(int hour, Path folder) throws IOException {
        var thread = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        long nanos = System.nanoTime();
        long bytes = thread.getCurrentThreadAllocatedBytes();
        play(TICKS_PER_HOUR);
        nanos = System.nanoTime() - nanos;
        bytes = thread.getCurrentThreadAllocatedBytes() - bytes;
        int errors = game.errors().size();
        return String.format(Locale.ROOT, "%5d %7d %9.1f %10.1f %9d %9d %8d", hour, visits, kept(), nanos / 1e3 / TICKS_PER_HOUR,
                bytes / TICKS_PER_HOUR, files(folder).values().stream().mapToLong(Long::longValue).sum() / 1024, errors);
    }

    /** Memory still in use after a collection, without what the test kit writes down about the game. */
    double kept() {
        game.forgetWhatWasSaid();
        return used();
    }

    static double used() {
        for (int i = 0; i < 4; i++) {
            System.gc(); // the serial collector leaves some garbage in place three times out of four
        }
        Runtime runtime = Runtime.getRuntime();
        return (runtime.totalMemory() - runtime.freeMemory()) / 1e6;
    }

    /** What the JVM keeps about classes, which is not part of the heap. */
    private static double classMemory() {
        return ManagementFactory.getMemoryPoolMXBeans().stream().filter(pool -> pool.getName().equals("Metaspace"))
                .mapToLong(pool -> pool.getUsage().getUsed()).sum() / 1e6;
    }

    ReplayHarness game() {
        return game;
    }

    void play(int count) {
        HudSpace space = HudSpace.of(960, 540, 2, game.hud().layout());
        var painter = Bench.nothing();
        for (int i = 0; i < count; i++, ticks++) {
            millis[0] += 50;
            if (ticks % TICKS_PER_VISIT == 0) {
                warp();
            }
            game.ticks(1);
            if (ticks % 4 == 0) {
                feet = new Vec3(random.nextInt(400) + .5, 60 + random.nextInt(60), random.nextInt(400) + .5);
                game.accept(mobs());
                game.hud().frame(painter, space, Map.of(), null);
            }
            if (ticks % 20 == 0) {
                String line = other(pick(chat));
                game.accept(new Facts.Chat(new GameText(line, line), random.nextInt(8) == 0));
            }
            if (ticks % 40 == 0) {
                game.accept(board());
            }
            if (ticks % 60 == 0) {
                game.accept(list());
                inventory();
            }
            if (ticks % 600 == 0) {
                menu();
            }
            if (ticks % 6_000 == 0) {
                game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
            }
        }
    }

    private void warp() {
        visits++;
        game.warp("mini" + visits + "A", MODES.get(visits % MODES.size()), "Apple", PROFILE);
        game.accept(board());
        game.accept(list());
    }

    /** The same text with other numbers half of the time, and always another player. */
    private String other(String text) {
        String named = PLAYER.matcher(text).replaceAll(m -> "Player" + random.nextInt(1_000_000));
        if (random.nextBoolean()) {
            return named;
        }
        return DIGITS.matcher(named).replaceAll((java.util.regex.MatchResult m) -> Matcher.quoteReplacement(
                (1 + random.nextInt(9)) + digits(m.group().length() - 1)));
    }

    private String digits(int count) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < count; i++) {
            text.append((char) ('0' + random.nextInt(10)));
        }
        return text.toString();
    }

    private String pick(List<String> texts) {
        return texts.get(random.nextInt(texts.size()));
    }

    private Facts.Scoreboard board() {
        List<GameText> lines = new ArrayList<>();
        lines.add(GameText.of("12/14/26 m" + visits + "A"));
        for (int i = 0; i < 10; i++) {
            lines.add(GameText.of(other(pick(sidebar))));
        }
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines);
    }

    private Facts.TabList list() {
        List<GameText> lines = new ArrayList<>();
        lines.add(GameText.of("Players (20)"));
        for (int i = 0; i < 20; i++) {
            lines.add(GameText.of("[" + (1 + random.nextInt(400)) + "] Player" + random.nextInt(1_000_000)));
        }
        for (int i = 0; i < 30; i++) {
            String line = pick(tab);
            lines.add(GameText.of(line.startsWith(" ") ? other(line) : line)); // titles of sections stay the same
        }
        return new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines);
    }

    private Facts.Entities mobs() {
        List<SeenEntity> seen = new ArrayList<>();
        int first = (int) (ticks / 200) * MOBS * 2;
        for (int i = 0; i < MOBS; i++) {
            double x = feet.x() + i % 5 * 3;
            double z = feet.z() + i / 5 * 3;
            seen.add(new SeenEntity(first + i, i % 5 == 0 ? "player" : SeenEntity.MOB,
                    i % 5 == 0 ? "Player" + (ticks / 200 * MOBS + i) : "Zombie", x, feet.y(), z, .6, 1.95));
            seen.add(new SeenEntity(first + MOBS + i, SeenEntity.NAME_TAG,
                    "[Lv" + (1 + i) + "] Zombie " + (1 + random.nextInt(9_999)) + "/9,999❤", x, feet.y() + 2, z, 0, 0));
        }
        return new Facts.Entities("Player", feet.x(), feet.y(), feet.z(), seen);
    }

    private void inventory() {
        Map<Integer, SkyblockItem> items = new HashMap<>();
        for (int slot = 0; slot < 36; slot++) {
            items.put(slot, Scenes.item(slot, slot % 9 == ticks / 60 % 9 ? (int) ticks : 0));
        }
        SkyblockItem held = items.get(random.nextInt(9));
        game.kernel().events().post(new InventorySnapshot(items));
        game.kernel().events().post(new ItemGained(held.id(), held.id(), held.name(), 1));
        hand.set(held);
    }

    private void menu() {
        int id = 1 + (int) (ticks / 600 % 100);
        game.accept(new Facts.MenuOpened(id, GameText.of(other(pick(menus))), 54));
        List<SlotItem> items = new ArrayList<>();
        for (int slot = 0; slot < 54; slot++) {
            items.add(new SlotItem(slot, "minecraft:stone", Scenes.item(slot % 36, 0).id(), 1,
                    GameText.of(other(pick(menus))), List.of(GameText.of(other(pick(chat))),
                    GameText.of(other(pick(menus))), GameText.of("Click to view!"))));
        }
        game.accept(new Facts.MenuContents(id, items));
        game.ticks(2);
        game.accept(new Facts.MenuClosed(id));
    }

    private Map<String, Long> files(Path folder) throws IOException {
        Map<String, Long> sizes = new HashMap<>();
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                sizes.put(folder.relativize(file).toString(), Files.size(file));
            }
        }
        return sizes;
    }

    /** Objects and bytes per class, after a collection. */
    private static Map<String, long[]> histogram() throws JMException {
        String table = (String) ManagementFactory.getPlatformMBeanServer().invoke(
                new ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram",
                new Object[] {new String[0]}, new String[] {String[].class.getName()});
        Map<String, long[]> result = new LinkedHashMap<>();
        for (String line : table.lines().toList()) {
            String[] cells = line.strip().split("\\s+");
            if (cells.length >= 4 && cells[0].endsWith(":")) {
                result.merge(cells[3], new long[] {Long.parseLong(cells[1]), Long.parseLong(cells[2])},
                        (a, b) -> new long[] {a[0] + b[0], a[1] + b[1]});
            }
        }
        return result;
    }
}
