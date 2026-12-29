package io.github.maltenn.skyblockultimate.bench;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.ui.Painter;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * How many cards a player has on the screen at once with everything at its default, island by island
 * (docs/quiet-screen.md): {@code ./gradlew :bench:cardCount}. First every card that may show on an island, whatever it
 * waits for; then the most that stood together in recordings of real play, folders of which can be named with
 * {@code -Pplays=<folder>;<folder>}.
 */
public final class CardCount {
    private static final int TICKS = 20;
    /** A step in a recording longer than this is a break. */
    private static final int BREAK = 60 * TICKS;

    private CardCount() {
    }

    /** What stood on one island: seconds with each number of cards, the fullest moment, and seconds of each card. */
    record Seen(Map<Integer, Integer> seconds, Set<String> most, Map<String, Integer> each) {
        Seen() {
            this(new TreeMap<>(), new TreeSet<>(), new TreeMap<>());
        }

        void add(Set<String> shown) {
            seconds.merge(shown.size(), 1, Integer::sum);
            shown.forEach(id -> each.merge(id, 1, Integer::sum));
            if (shown.size() > most.size()) {
                most.clear();
                most.addAll(shown);
            }
        }

        double average() {
            return seconds.entrySet().stream().mapToInt(e -> e.getKey() * e.getValue()).sum() / (double) time();
        }

        int time() {
            return seconds.values().stream().mapToInt(i -> i).sum();
        }
    }

    public static void main(String[] args) throws IOException {
        Path folder = Files.createTempDirectory("sbu-cards");
        System.out.println("CAN");
        can(folder.resolve("can")).forEach((island, cards) ->
                System.out.println(island + "\t" + cards.size() + "\t" + String.join(" ", cards)));
        System.out.println("PLAYED");
        played(folder.resolve("played")).forEach((scene, cards) ->
                System.out.println(scene + "\t" + cards.size() + "\t" + String.join(" ", cards)));
        System.out.println("SEEN");
        Map<String, Seen> seen = new TreeMap<>();
        int n = 0;
        for (String at : args) {
            for (Path file : FirstHours.files(Path.of(at))) {
                String name = file.getFileName().toString();
                if (name.contains(".jsonl") && !name.contains(".playtest.")) {
                    watch(Recording.read(file), folder.resolve("seen" + n++), seen);
                }
            }
        }
        seen.forEach((island, s) -> System.out.printf(Locale.ROOT, "%s\t%d s\t%.1f\t%d\t%s\t%s%n", island, s.time(),
                s.average(), s.most().size(), String.join(" ", s.most()), s.each()));
    }

    /** The cards of the features that run on each island and are on the HUD for a new player. */
    static Map<String, Set<String>> can(Path folder) {
        long[] millis = {Bench.START};
        ReplayHarness game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(millis[0]),
                Bench.modules().toArray(ModuleDescriptor[]::new));
        Bench.preset(game, Presets.EVERYTHING);
        Map<String, Set<String>> out = new TreeMap<>();
        int server = 0;
        for (String island : TourScenes.ISLANDS) {
            game.warp("mini" + ++server + "Q", island, "Apple", "00000000-0000-0000-0000-000000000001");
            game.ticks(2);
            // A frame says which cards the layout and the preset leave out.
            game.hud().frame(Bench.nothing(), HudSpace.of(960, 540, 2, game.hud().layout()), Map.of(), null);
            Set<String> cards = new TreeSet<>();
            for (Id id : game.hud().widgets()) {
                if (game.hud().switchedOn(id) && !id.value().startsWith("sbu.")) {
                    cards.add(id.value());
                }
            }
            out.put(island, cards);
        }
        return out;
    }

    /** The fullest moment of each busy scene the bench plays: activities nobody recorded yet, made fuller than real play. */
    static Map<String, Set<String>> played(Path folder) {
        Map<String, Set<String>> out = new TreeMap<>();
        for (boolean tour : new boolean[] {false, true}) {
            long[] millis = {Bench.START};
            ReplayHarness game = ReplayHarness.withServices(folder.resolve("tour-" + tour), () -> Instant.ofEpochMilli(millis[0]),
                    Bench.modules().toArray(ModuleDescriptor[]::new));
            Bench.preset(game, Presets.EVERYTHING);
            Scenes.watcher = scene -> {
                Set<String> shown = new TreeSet<>();
                game.hud().drawnRects().keySet().forEach(id -> {
                    if (!id.value().startsWith("sbu.")) shown.add(id.value());
                });
                out.merge(scene.replace(" frame", ""), shown, (a, b) -> b.size() > a.size() ? b : a);
            };
            try {
                if (tour) Scenes.tour(game, millis, Bench.nothing(), new java.util.HashMap<>());
                else Scenes.play(game, millis, Bench.nothing(), new java.util.HashMap<>());
            } finally {
                Scenes.watcher = null;
            }
        }
        return out;
    }

    private static void watch(Recording recording, Path folder, Map<String, Seen> seen) {
        long[] millis = {Bench.START};
        var motion = new AnimationClock();
        ReplayHarness game = ReplayHarness.withMotion(folder, () -> Instant.ofEpochMilli(millis[0]), motion,
                Bench.modules().toArray(ModuleDescriptor[]::new));
        Bench.preset(game, Presets.EVERYTHING);
        HudSpace space = HudSpace.of(640, 360, 4, game.hud().layout());
        Painter painter = Bench.nothing();
        if (recording.facts().stream().noneMatch(f -> f.fact() instanceof Facts.Location)) {
            game.warp("mini1", "hub", "Papaya", "00000000-0000-0000-0000-000000000000"); // starts mid-session
        }
        long tick = 0;
        long shift = 0;
        for (TimedFact timed : recording.facts()) {
            shift += Math.max(0, timed.tick() - shift - tick - BREAK);
            for (; tick < timed.tick() - shift; tick++) {
                millis[0] += 1000 / TICKS;
                game.ticks(1);
                if (tick % (TICKS / 2) == 0) {
                    motion.advanceMillis(500);
                    game.hud().frame(painter, space, Map.of(), null);
                }
                var where = game.session().context();
                if (tick % TICKS == 0 && where.onSkyblock()) {
                    Set<String> shown = new TreeSet<>();
                    List<Id> drawn = new ArrayList<>(game.hud().drawnRects().keySet());
                    drawn.forEach(id -> {
                        if (!id.value().startsWith("sbu.")) shown.add(id.value());
                    });
                    seen.computeIfAbsent(where.island().orElse("none"), key -> new Seen()).add(shown);
                }
            }
            game.accept(timed.fact());
        }
    }
}
