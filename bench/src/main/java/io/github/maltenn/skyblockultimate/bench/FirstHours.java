package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * What someone who just installed the mod sees and hears: the live recordings at their real speed, every feature and
 * setting as the preset Everything has it, which is where a new player starts, and again with Balanced, the code's own
 * defaults. {@code ./gradlew :bench:firstHours} prints the cards on screen and everything that spoke up.
 * {@code FirstHoursTest} keeps it quiet. What needs mobs, blocks or particles is not in the recordings.
 */
public final class FirstHours {
    private static final int TICKS = 20;
    /** A step in a recording longer than this is a break. */
    private static final int BREAK = 60 * TICKS;

    private FirstHours() {
    }

    /** What the player met: seconds with each number of cards, seconds per card, and what was said. */
    record Seen(int seconds, Map<Integer, Integer> cards, Map<String, Integer> perCard,
                Map<Set<String>, Integer> crowds, Map<String, String> words, List<String> said, List<String> errors) {
        /** How many things of a kind were said: banner, line, card, notice or chat. */
        long count(String kind) {
            return said.stream().filter(s -> s.split(" ", 3)[1].equals(kind + ":")).count();
        }

        double perMinute(String kind) {
            return count(kind) * 60.0 / seconds;
        }

        int most() {
            return cards.keySet().stream().max(Integer::compare).orElse(0);
        }

        /** The share of the time with more than {@code n} cards. */
        double over(int n) {
            return cards.entrySet().stream().filter(e -> e.getKey() > n).mapToInt(Map.Entry::getValue).sum()
                    / (double) seconds;
        }
    }

    public static void main(String[] args) throws IOException {
        Path folder = Files.createTempDirectory("sbu-first");
        try {
            for (String level : List.of(Presets.EVERYTHING, Presets.BALANCED)) {
                System.out.println("\n#### " + level + (level.equals(Presets.EVERYTHING) ? ", what a new player starts with" : ""));
                for (Path file : files(Path.of(args[0]))) {
                    String name = file.getFileName().toString();
                    print(name, watch(Recording.read(file), folder.resolve(level + name), level));
                }
            }
            List<Recording> recordings = Bench.recordings(Path.of(args[0]));
            for (String level : List.of(Presets.MINIMAL, Presets.BALANCED, Presets.EVERYTHING)) {
                System.out.println("\nCost with " + level);
                Bench.cost(recordings, folder.resolve("cost"), level, 6).forEach((work, cost) ->
                        System.out.printf(Locale.ROOT, "  %-18s %8.2f us %8.0f bytes%n", work, cost[0], cost[1]));
            }
        } finally {
            try (Stream<Path> made = Files.walk(folder)) {
                made.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
            }
        }
    }

    static List<Path> files(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.sorted().toList();
        }
    }

    /** What a player with this preset meets who changed nothing. A new player has Everything. */
    static Seen watch(Recording recording, Path folder, String level) {
        long[] millis = {Instant.parse("2026-12-14T18:00:00Z").toEpochMilli()};
        AnimationClock motion = new AnimationClock();
        ReplayHarness harness = ReplayHarness.withMotion(folder, () -> Instant.ofEpochMilli(millis[0]), motion,
                Bench.modules().toArray(ModuleDescriptor[]::new));
        Bench.preset(harness, level);
        HudSpace space = HudSpace.of(960, 540, 2, harness.hud().layout());
        Painter painter = Bench.nothing();
        Map<Integer, Integer> cards = new TreeMap<>();
        Map<String, Integer> perCard = new TreeMap<>();
        Map<Set<String>, Integer> crowds = new java.util.HashMap<>();
        Map<String, String> words = new TreeMap<>();
        int seconds = 0;
        if (recording.facts().stream().noneMatch(f -> f.fact() instanceof Facts.Location)) {
            harness.warp("mini1", "hub", "Papaya", "00000000-0000-0000-0000-000000000000"); // starts mid-session
        }
        long tick = 0;
        long shift = 0;
        for (TimedFact timed : recording.facts()) {
            shift += Math.max(0, timed.tick() - shift - tick - BREAK);
            for (; tick < timed.tick() - shift; tick++) {
                millis[0] += 1000 / TICKS;
                harness.ticks(1);
                if (tick % (TICKS / 4) == 0) {
                    motion.advanceMillis(250);
                    harness.hud().frame(painter, space, Map.of(), null);
                }
                if (tick % TICKS == 0 && harness.session().context().onSkyblock()) {
                    Set<String> shown = new TreeSet<>();
                    for (Id id : harness.hud().drawnRects().keySet()) {
                        shown.add(id.value());
                        words.putIfAbsent(id.value(), harness.hud().text(id));
                    }
                    seconds++;
                    cards.merge(shown.size(), 1, Integer::sum);
                    shown.forEach(id -> perCard.merge(id, 1, Integer::sum));
                    if (shown.size() > 2) {
                        crowds.merge(shown, 1, Integer::sum);
                    }
                }
            }
            harness.accept(timed.fact());
        }
        return new Seen(Math.max(1, seconds), cards, perCard, crowds, words, harness.said(), harness.errors());
    }

    private static void print(String name, Seen seen) {
        System.out.printf(Locale.ROOT, "%n== %s: %d:%02d on SkyBlock, seconds by number of cards %s%n", name,
                seen.seconds() / 60, seen.seconds() % 60, seen.cards());
        List<Map.Entry<String, Integer>> longest = new ArrayList<>(seen.perCard().entrySet());
        longest.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        longest.forEach(e -> System.out.printf(Locale.ROOT, "  %5d s  %s: %s%n", e.getValue(), e.getKey(),
                seen.words().get(e.getKey()).replace('\n', '|')));
        seen.crowds().entrySet().stream().sorted(Map.Entry.<Set<String>, Integer>comparingByValue().reversed()).limit(8)
                .forEach(e -> System.out.printf(Locale.ROOT, "  %5d s together: %s%n", e.getValue(), e.getKey()));
        for (String kind : List.of("banner", "line", "card", "notice", "chat")) {
            System.out.printf(Locale.ROOT, "  %s: %d, %.1f a minute%n", kind, seen.count(kind), seen.perMinute(kind));
        }
        Map<String, Integer> lines = new TreeMap<>();
        seen.said().forEach(s -> lines.merge(s, 1, Integer::sum));
        lines.forEach((line, n) -> System.out.printf(Locale.ROOT, "    %3dx %s%n", n, line));
        seen.errors().stream().limit(5).forEach(e -> System.out.println("  ERROR " + e));
    }
}
