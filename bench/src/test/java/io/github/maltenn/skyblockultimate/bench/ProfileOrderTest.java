package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.bench.ProfileOrder.Difference;
import io.github.maltenn.skyblockultimate.bench.ProfileOrder.Order;
import io.github.maltenn.skyblockultimate.bench.ProfileOrder.Scene;
import io.github.maltenn.skyblockultimate.bench.ProfileOrder.Step;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The profile id comes about 3.4 seconds after everything else on an island. Nothing a player sees or keeps may depend on
 * that: what every feature published, showed, said and saved is compared with a game where the id came first. What was
 * measured, and what a failure means: docs/audits/2026-12-31/before-the-profile.md.
 */
class ProfileOrderTest {
    /** Menus in one visit, one after the other, all closed two ticks before the id. */
    private static final int BATCH = 12;
    private static final int OPEN = 3;
    /** Of a recorded visit: past the id, and the seconds in which features settle. */
    private static final int WATCHED = 200;
    /** Lines of the tab list in one visit. */
    private static final int LINES = 40;
    private static final List<String> ISLANDS = List.of("hub", "garden", "mining_3", "rift", "crimson_isle", "dynamic", "dungeon",
            "foraging_2", "fishing_1");

    /**
     * Differences that cost nobody anything, each with its reason.
     *
     * @param length both sides must be there and as long as each other: only a time or a checksum in them moved
     */
    private record Explained(Pattern key, boolean length, String why) {
        boolean covers(Difference it) {
            if (!key.matcher(it.key()).find()) return false;
            return !length || it.early() instanceof String a && it.late() instanceof String b && Math.abs(a.length() - b.length()) <= 4;
        }
    }

    private static final List<Explained> EXPLAINED = List.of(
            harmless("value profile\\.networth_oldest_hours$", "how long ago the oldest page was read"),
            time("value items\\.sacks_card$", "how long ago the sacks were read"),
            time("value items\\.chocolate_(all_time|balance)$", "chocolate grows with the time since the menu was read"),
            time("labels everyday\\.time_tower time_tower$", "thousandths of a second towards the next charge"),
            time("labels foraging\\.attributes (SHARD_\\w+|index)$", "a checksum over the text, which holds the moment"),
            time("labels foraging\\.hunting_box (SHARD_\\w+|index)$", "a checksum over the text, which holds the moment"),
            time("labels items\\.(tuning book|storage_preview (ender|backpack)\\.\\d+|sack_contents \\S+)$", "a checksum over bytes that hold the moment"),
            time("labels world\\.diana_gear gear\\d+$", "a checksum over bytes that hold the moment"),
            time("labels everyday\\.profile nw:", "the same pages in another order"),
            time("labels everyday\\.earnings paid$", "three seconds of play before the profile is known"),
            time("garden_pest_profit( active_seconds)?$|garden_pest_profit active_seconds$", "three seconds of play before the profile is known"),
            time("totals foraging\\.contest since$", "counting begins with the id"),
            harmless("labels items\\.storage_preview visits$", "Storage opened before the id of a profile the mod never saw: the next look reads it"),
            harmless("^(pets|quivers)\\.json profiles (Apple|Banana) ", "kept under the profile's name until the id is there"),
            harmless("^trackers/unknown\\.json ", "read while nobody knew the profile; no profile ever takes it over"),
            harmless("now value items\\.chocolate_place$", "the place on the board, known again with the next look into the menu"),
            harmless("now value items\\.equipment_snapshot$", "only whether this is the first reading of the profile"),
            harmless("now value dungeon\\.spring_(charging|ready|window)$", "no charge, said as nothing instead of as no"),
            harmless("now value fishing\\.golden_(caught|eligible|problem|state)$", "nothing is said until the first cast on the other profile"));

    private static Explained time(String key, String why) {
        return new Explained(Pattern.compile(key), true, why);
    }

    private static Explained harmless(String key, String why) {
        return new Explained(Pattern.compile(key), false, why);
    }

    /** One recorded menu with everything in it. */
    private record Shown(Facts.MenuOpened opened, Facts.MenuContents contents) {
        String title() {
            return opened.title().plain();
        }

        /** The menu as a player opens it at a tick for some ticks. */
        List<Step> steps(int id, int tick, int length) {
            return List.of(new Step(tick, new Facts.MenuOpened(id, opened.title(), opened.containerSlots())),
                    new Step(tick, new Facts.MenuContents(id, contents.items())), new Step(tick + length, new Facts.MenuClosed(id)));
        }
    }

    private static List<Shown> menus;

    @TempDir
    Path folder;
    private int scenes;

    @BeforeAll
    static void readMenus() throws IOException {
        var found = new LinkedHashMap<String, Shown>();
        for (var recording : recordings()) {
            Facts.MenuOpened opened = null;
            Facts.MenuContents contents = null;
            for (var timed : recording.facts()) {
                switch (timed.fact()) {
                    case Facts.MenuOpened now -> {
                        opened = now;
                        contents = null;
                    }
                    case Facts.MenuContents now -> contents = now;
                    case Facts.MenuClosed ignored -> {
                        if (opened != null && contents != null) found.put(opened.title().plain(), new Shown(opened, contents));
                        opened = null;
                    }
                    default -> {
                    }
                }
            }
        }
        menus = List.copyOf(found.values());
        assertTrue(menus.size() > 400, "only " + menus.size() + " menus");
    }

    @AfterAll
    static void forget() {
        menus = null;
    }

    private static List<Recording> recordings() throws IOException {
        return Bench.recordings(Path.of(System.getProperty("sbu.recordings")));
    }

    /** Menus opened and closed again before the id, on the island the player just warped to. */
    @Test
    void menusClosedBeforeTheId() {
        assertSame(Order.WARP, closed());
        assertSame(Order.SWITCH, closed());
    }

    /** Without the id of an earlier visit such a menu tells nobody's profile anything, but it must not harm one either. */
    @Test
    void menusBeforeAnUnknownIdHarmNothing() {
        assertSame(Order.UNKNOWN_NAME, closed());
        assertSame(Order.NEW_PROFILE, closed(), it -> it.key().contains(ProfileOrder.FIRST));
    }

    /** What the tab list and the sidebar say on each island, from the examples of every text pattern. */
    @Test
    void tabListAndSidebar() {
        assertSame(Order.WARP, lists());
        assertSame(Order.SWITCH, lists());
        // Still there when the id comes, so a new profile misses nothing either.
        assertSame(Order.NEW_PROFILE, lists());
    }

    /** Every warp of the live recordings, as it happened. */
    @Test
    void recordedWarps() throws IOException {
        assertSame(Order.WARP, warps("Apple"));
        assertSame(Order.SWITCH, warps("Banana"));
        assertSame(Order.NEW_PROFILE, warps("Banana"));
    }

    private static List<Scene> closed() {
        List<Scene> out = new ArrayList<>();
        for (int i = 0; i < menus.size(); i += BATCH) {
            List<Shown> batch = menus.subList(i, Math.min(menus.size(), i + BATCH));
            List<Step> steps = new ArrayList<>();
            for (int j = 0; j < batch.size(); j++) {
                steps.addAll(batch.get(j).steps(j + 1, ProfileOrder.FIRST_MENU + j * OPEN, OPEN));
            }
            out.add(new Scene(batch.stream().map(Shown::title).toList().toString(), "hub", i / BATCH, null, List.of(), steps));
        }
        return out;
    }

    private List<Scene> lists() {
        List<String> tab = new ArrayList<>();
        List<String> sidebar = new ArrayList<>();
        for (var entry : new ReplayHarness().session().patterns().entries()) {
            String key = entry.declared().key().value();
            for (String line : entry.declared().examples()) {
                // The profile is what is tried here, and Alpha is a network of its own.
                if (line.contains("rofile") || line.contains("alpha.")) continue;
                if (key.startsWith("sidebar.")) sidebar.add(line);
                if (key.startsWith("tab.")) tab.add(line);
            }
        }
        List<Scene> out = new ArrayList<>();
        for (int i = 0; i < ISLANDS.size(); i++) {
            for (int from = 0; from < tab.size(); from += LINES) {
                int first = from + i * 5;
                var board = new Facts.Scoreboard(GameText.of("SKYBLOCK"), IntStream.range(0, 12)
                        .mapToObj(line -> GameText.of(sidebar.get((first + line * 7) % sidebar.size()))).toList());
                out.add(new Scene(ISLANDS.get(i) + " tab lines from " + from, ISLANDS.get(i), i, board,
                        tab.subList(from, Math.min(tab.size(), from + LINES)), List.of()));
            }
        }
        return out;
    }

    private static List<Scene> warps(String profile) throws IOException {
        List<Scene> out = new ArrayList<>();
        for (var recording : recordings()) {
            var facts = recording.facts();
            for (int i = 0; i < facts.size(); i++) {
                if (!(facts.get(i).fact() instanceof Facts.Connection(boolean connected)) || !connected) continue;
                long start = facts.get(i).tick();
                String mode = null;
                List<Step> steps = new ArrayList<>();
                for (int j = i + 1; j < facts.size() && facts.get(j).tick() - start < WATCHED; j++) {
                    var fact = facts.get(j).fact();
                    if (fact instanceof Facts.Connection) break;
                    if (fact instanceof Facts.Location location) {
                        if (mode != null) break;
                        mode = location.mode();
                    } else if (fact instanceof Facts.TabList list) {
                        steps.add(new Step((int) (facts.get(j).tick() - start), new Facts.TabList(list.header(), list.footer(),
                                list.entries().stream().map(line -> line.plain().startsWith("Profile: ")
                                        ? GameText.of("Profile: " + profile) : line).toList())));
                    } else if (!(fact instanceof Facts.HypixelHello) && !(fact instanceof Facts.Chat chat
                            && (chat.text().plain().startsWith("Profile ID: ")
                            || chat.text().plain().startsWith("You are playing on profile: ")))) {
                        steps.add(new Step((int) (facts.get(j).tick() - start), fact));
                    }
                }
                if (mode != null) out.add(new Scene("recorded warp " + out.size(), mode, i, null, null, steps));
            }
        }
        assertTrue(out.size() > 15, "only " + out.size() + " warps");
        return out;
    }

    private void assertSame(Order order, List<Scene> all) {
        assertSame(order, all, it -> true);
    }

    private void assertSame(Order order, List<Scene> all, Predicate<Difference> counts) {
        // One line per thing: a hundred scenes with the same fault are one fault.
        var found = new TreeMap<String, String>();
        // On a thread of its own: AfterEveryTest keeps every game that a test builds itself, here some hundred.
        try (var player = Executors.newSingleThreadExecutor()) {
            for (Scene scene : all) {
                Path files = folder.resolve("scene" + scenes++);
                for (Difference it : player.submit(() -> ProfileOrder.differences(files, scene, order)).get()) {
                    if (counts.test(it) && EXPLAINED.stream().noneMatch(e -> e.covers(it))) {
                        found.putIfAbsent(it.key(), it + "\n      in " + scene.name());
                    }
                }
            }
        } catch (InterruptedException | ExecutionException failed) {
            throw new AssertionError(failed);
        }
        assertTrue(found.isEmpty(), () -> order + ": " + found.size() + " things depend on when the profile id comes. A feature"
                + " that drops or misfiles what came before it needs a fix; what costs nobody anything goes on EXPLAINED with"
                + " its reason.\n  " + String.join("\n  ", found.values()));
    }
}
