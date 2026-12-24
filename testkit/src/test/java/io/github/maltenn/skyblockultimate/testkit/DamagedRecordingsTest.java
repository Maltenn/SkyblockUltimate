package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The recordings with their sidebar and tab list damaged as a slow or half-sent update damages them:
 * a row missing, two rows the wrong way round, a warp in the middle. A reader may miss a value then,
 * but it must not invent one, and the next whole update must put everything right.
 */
class DamagedRecordingsTest {
    private static final List<String> RECORDINGS = List.of("hub-visit.jsonl", "skyblock-session.jsonl",
            "live/2026-12-14-guide-1.jsonl", "live/2026-12-14-guide-2.jsonl", "live/2026-12-14-menus.jsonl.gz");
    private static final List<ValueKey<?>> KEYS = List.of(SkyblockValues.AREA, SkyblockValues.OBJECTIVE,
            SkyblockValues.SERVER, SkyblockValues.DATE, SkyblockValues.TIME, SkyblockValues.PURSE, SkyblockValues.BITS,
            SkyblockValues.COPPER, SkyblockValues.MOTES, SkyblockValues.NORTH_STARS, SkyblockValues.PROFILE_MODE,
            SkyblockValues.PROFILE, SkyblockValues.PROFILE_ID, SkyblockValues.TAB_AREA, SkyblockValues.SKYBLOCK_LEVEL,
            SkyblockValues.GEMS, SkyblockValues.FAIRY_SOULS, SkyblockValues.BANK, SkyblockValues.GUEST);

    private static Recording read(String name) {
        try {
            return Recording.read(Path.of(DamagedRecordingsTest.class.getResource("/recordings/" + name).toURI()));
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException(e);
        }
    }

    private static Map<ValueKey<?>, Optional<?>> values(ReplayHarness game) {
        Map<ValueKey<?>, Optional<?>> out = new HashMap<>();
        for (ValueKey<?> key : KEYS) out.put(key, game.session().values().get(key));
        return out;
    }

    /** Every value the undamaged recording ever shows, per key. */
    private static Map<ValueKey<?>, Set<Object>> known(Recording recording) {
        Map<ValueKey<?>, Set<Object>> out = new HashMap<>();
        ReplayHarness game = new ReplayHarness();
        for (var timed : recording.facts()) {
            game.accept(timed.fact());
            values(game).forEach((key, value) -> value.ifPresent(v ->
                    out.computeIfAbsent(key, ignored -> new HashSet<>()).add(v)));
        }
        return out;
    }

    private static List<GameText> without(List<GameText> rows, int row) {
        List<GameText> out = new ArrayList<>(rows);
        out.remove(row);
        return out;
    }

    private static List<GameText> swapped(List<GameText> rows, int row) {
        List<GameText> out = new ArrayList<>(rows);
        Collections.swap(out, row, row + 1);
        return out;
    }

    private static int rows(Fact fact) {
        return switch (fact) {
            case Facts.Scoreboard board -> board.lines().size();
            case Facts.TabList tab -> tab.entries().size();
            default -> 0;
        };
    }

    private static Fact with(Fact fact, List<GameText> rows) {
        return fact instanceof Facts.Scoreboard board ? new Facts.Scoreboard(board.title(), rows)
                : new Facts.TabList(((Facts.TabList) fact).header(), ((Facts.TabList) fact).footer(), rows);
    }

    private static List<GameText> list(Fact fact) {
        return fact instanceof Facts.Scoreboard board ? board.lines() : ((Facts.TabList) fact).entries();
    }

    @Test
    void theAreaIsReadInTheRiftAndNeverFromAnotherSection() {
        Set<Object> areas = known(read("live/2026-12-14-guide-1.jsonl")).get(SkyblockValues.AREA);
        assertTrue(areas.containsAll(Set.of("Wizard Tower", "Wyld Woods", "Enigma's Crib")), areas.toString());
        assertFalse(areas.contains("Slayer Quest"), areas.toString());
    }

    @Test
    void aMissingRowInventsNothing() {
        Set<String> wrong = new HashSet<>();
        for (String name : RECORDINGS) {
            Recording recording = read(name);
            var known = known(recording);
            ReplayHarness game = new ReplayHarness();
            Set<Fact> done = new HashSet<>();
            for (var timed : recording.facts()) {
                // The menus recording repeats the same tab list and sidebar many times.
                int rows = done.add(timed.fact()) ? rows(timed.fact()) : 0;
                for (int row = 0; row < rows; row++) {
                    game.accept(with(timed.fact(), without(list(timed.fact()), row)));
                    int gone = row;
                    values(game).forEach((key, value) -> value.ifPresent(v -> {
                        // A Garden plot is a place too: its line stands in for the lost "The Garden".
                        boolean plot = key == SkyblockValues.AREA && v.toString().startsWith("Plot - ");
                        if (!plot && !known.getOrDefault(key, Set.of()).contains(v)) {
                            wrong.add(name + " " + key + " = " + v + " without " + list(timed.fact()).get(gone).plain());
                        }
                    }));
                }
                game.accept(timed.fact());
            }
            assertEquals(List.of(), game.errors());
        }
        assertEquals(List.of(), wrong.stream().sorted().toList(), () -> String.join("\n", wrong));
    }

    @Test
    void theNextWholeUpdatePutsEverythingRight() {
        for (String name : RECORDINGS) {
            Recording recording = read(name);
            ReplayHarness clean = new ReplayHarness();
            ReplayHarness damaged = new ReplayHarness();
            int step = 0;
            for (var timed : recording.facts()) {
                int rows = rows(timed.fact());
                if (rows > 1) {
                    int row = step++ % (rows - 1);
                    damaged.accept(with(timed.fact(), without(list(timed.fact()), row)));
                    damaged.accept(with(timed.fact(), swapped(list(timed.fact()), row)));
                    damaged.accept(with(timed.fact(), List.of()));
                }
                clean.accept(timed.fact());
                damaged.accept(timed.fact());
                if (rows > 1) {
                    assertEquals(values(clean), values(damaged), name + " tick " + timed.tick());
                    assertEquals(clean.session().values().get(SkyblockValues.TIME_VISIBLE),
                            damaged.session().values().get(SkyblockValues.TIME_VISIBLE));
                }
            }
            assertEquals(List.of(), damaged.errors());
        }
    }

    @Test
    void aWarpInTheMiddleKeepsNothingOfTheOldServer() {
        for (String name : RECORDINGS) {
            Recording recording = read(name);
            ReplayHarness game = new ReplayHarness();
            for (var timed : recording.facts()) {
                game.accept(timed.fact());
                if (rows(timed.fact()) < 2 || timed.tick() % 7 != 0) continue;
                Facts.Location back = game.session().location().orElse(null);
                if (back == null) continue;
                game.accept(new Facts.Connection(true));
                game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "elsewhere", null));
                var after = values(game);
                assertEquals(Optional.of("m1A"), after.remove(SkyblockValues.SERVER), name);
                after.forEach((key, value) -> assertEquals(Optional.empty(), value, name + " " + key));
                assertEquals(Optional.empty(), game.session().values().get(SkyblockValues.MENU));
                game.accept(back);
                game.accept(timed.fact());
            }
            assertEquals(List.of(), game.errors());
        }
    }
}
