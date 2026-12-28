package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * A player's screen over whole runs, every feature at its default and the HUD moving as in the game: which cards
 * are up each second with their words, and everything said. {@link #log} is the timeline a reviewer reads.
 */
final class RunScreen {
    static final String PROFILE = "0b1e2f34-0000-0000-0000-000000000000";

    final ReplayHarness game;
    /** {@code mm:ss} of the run, then what appeared, changed or went. Numbers alone changing is not a line. */
    final List<String> log = new ArrayList<>();
    /** Seconds each card was up in the run in progress. */
    final Map<String, Integer> up = new TreeMap<>();
    /** The cards up now, with their words. */
    final Map<String, String> cards = new LinkedHashMap<>();
    /** The most cards at once in the run in progress, banners and lines aside, and when that was. */
    int mostCards;
    String crowd = "";

    private final AnimationClock motion = new AnimationClock();
    private long now = Instant.parse("2026-12-24T18:00:00Z").toEpochMilli();
    private String server = "";
    private String floor = "F7";
    private int run = -1;
    private int cleared;
    private int heard;
    private int sounds;
    private final Map<String, String> shapes = new LinkedHashMap<>();
    private final java.util.Set<String> dead = new java.util.HashSet<>();
    private Facts.TabList tab;
    private int from;

    RunScreen(Path folder) {
        game = ReplayHarness.withMotion(folder, (InstantSource) () -> Instant.ofEpochMilli(now), motion,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
    }

    /** A fresh instance: the warp in, before Mort starts the run. */
    void enter(String server, String floor) {
        this.server = server;
        this.floor = floor;
        run = -1;
        cleared = 0;
        up.clear();
        dead.clear();
        mostCards = 0;
        from = log.size();
        log.add("== " + floor + " on mini" + server);
        game.warp("mini" + server, "dungeon", "Mango", PROFILE);
        game.accept(new Facts.Entities("Me", 0, 70, 0, List.of()));
        seconds(3);
    }

    /** Back in the same instance after a disconnect: the run clock went on. */
    void rejoin(int away) {
        log.add("-- rejoin after " + away + " s");
        game.warp("mini9A", "dungeon_hub", "Mango", PROFILE);
        run += away;
        now += away * 1000L;
        game.ticks(20);
        game.warp("mini" + server, "dungeon", "Mango", PROFILE);
        game.accept(new Facts.Entities("Me", 0, 70, 0, List.of()));
        game.accept(tab);
        seconds(2);
    }

    void leave() {
        log.add("-- to the Dungeon Hub; seconds up " + up + ", most at once " + crowd);
        run = -1;
        game.warp("mini9A", "dungeon_hub", "Mango", PROFILE);
        server = "";
        seconds(5);
    }

    void start() {
        run = 0;
        say("[NPC] Mort: Here, I found this map when I first entered the dungeon.");
    }

    /** The sidebar says DEAD for a ghost. It lists the others only; for the player the tab list says it. */
    void dead(String name, boolean ghost) {
        if (ghost) dead.add(name);
        else dead.remove(name);
    }

    void cleared(int percent) {
        cleared = percent;
    }

    void say(String... lines) {
        for (String line : lines) game.accept(new Facts.Chat(GameText.of(line), false));
    }

    void bar(String text) {
        game.accept(new Facts.Chat(GameText.of(text), true));
    }

    void title(String text) {
        game.accept(new Facts.Title(GameText.of(text), false));
    }

    /** The four columns of the tab list, laid out as Skyblocker's DungeonsTabPlaceholder.java has captured them, for a party of five. */
    void tab(int rooms, int secretsPercent, int crypts, int deaths, String... puzzles) {
        List<String> entries = new ArrayList<>(List.of("         Party (5)"));
        for (String mate : List.of("[312] [MVP+] Me ♲ (" + (dead.contains("Me") ? "DEAD" : "Mage XLII") + ")", "[201] [VIP] Player2 (Tank XL)",
                "[188] [MVP+] Player3 (Archer L)", "[240] [MVP+] Player4 (Berserk XLV)", "[305] [MVP++] Player5 (Healer XLIV)")) {
            entries.addAll(List.of(mate, " Ultimate: N/A", " Revive Stones: 0", ""));
        }
        entries.removeLast();
        entries.addAll(List.of("       Player Stats", "Downed: NONE", " Time: N/A", " Revive: N/A", "", "Team Deaths: " + deaths,
                " Team Damage Dealt: 0❤", " Team Healing Done: 0❤", " Your Milestone: ?", "", "Discoveries: " + rooms,
                " Secrets Found: " + secretsPercent / 2, " Crypts: " + crypts, "", "", "", "", "", "", ""));
        entries.addAll(List.of("       Dungeon Stats", "Dungeon: Catacombs", " Opened Rooms: " + (rooms + 1), " Completed Rooms: " + rooms,
                " Secrets Found: " + secretsPercent + "%", " Time: Soon!", "", "Puzzles: (" + puzzles.length + ")"));
        for (String puzzle : puzzles) entries.add(" " + puzzle);
        while (entries.size() < 60) entries.add("");
        entries.addAll(List.of("       Account Info", "Profile: Mango", " Pet Sitter: N/A", " Bank: 1B", " Interest: 27 Hours", "",
                "Skills: Foraging 23: 11.4%", " Speed: ✦319"));
        tab = new Facts.TabList(GameText.EMPTY, GameText.EMPTY, entries.stream().map(GameText::of).toList());
        game.accept(tab);
    }

    void seconds(int count) {
        for (int i = 0; i < count; i++) {
            if (run >= 0) run++;
            if (!server.isEmpty()) side();
            for (int tick = 0; tick < 20; tick++) {
                now += 50;
                game.ticks(1);
                if (tick % 5 == 4) {
                    motion.advanceMillis(250);
                    game.hud().frame(new TextCanvas(1, 1), HudSpace.of(960, 540, 2, game.hud().layout()), Map.of(), null);
                }
            }
            look();
        }
    }

    private void side() {
        List<String> lines = new ArrayList<>(List.of("12/24/26 m" + server, " ⏣ The Catacombs (" + floor + ")", ""));
        if (run >= 0) {
            lines.add("Time Elapsed: " + String.format(Locale.ROOT, "%02dm %02ds", run / 60, run % 60));
            lines.add("Cleared: " + cleared + "% (" + cleared * 3 + ")");
        }
        lines.add("");
        for (String mate : List.of("[T] Player2 " + (run % 7 < 3 ? "2,345" : "1,9" + (10 + run % 80)) + "❤", "[A] Player3 1,100❤", "[B] Player4 1,900❤", "[H] Player5 1,500❤")) {
            lines.add(dead.contains(mate.split(" ")[1]) ? mate.substring(0, mate.lastIndexOf(' ')) + " DEAD" : mate);
        }
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), lines.stream().map(GameText::of).toList()));
    }

    private String clock() {
        return run < 0 ? "--:--" : String.format(Locale.ROOT, "%02d:%02d", run / 60, run % 60);
    }

    private static String shape(String text) {
        return text.replaceAll("\\d+", "#");
    }

    private void look() {
        var said = game.said();
        for (; heard < said.size(); heard++) log.add(clock() + " said  " + said.get(heard));
        var alerts = game.alerts();
        for (; sounds < alerts.size(); sounds++) {
            if (alerts.get(sounds).startsWith("sound")) log.add(clock() + " " + alerts.get(sounds));
        }
        Map<String, String> seen = new LinkedHashMap<>();
        for (Id id : game.hud().drawnRects().keySet()) {
            if (game.hud().onScreen(id)) seen.put(id.value(), game.hud().text(id).replace('\n', '|'));
        }
        seen.forEach((id, text) -> {
            up.merge(id, 1, Integer::sum);
            String before = shapes.put(id, shape(text));
            if (!cards.containsKey(id)) log.add(clock() + " +card " + id + ": " + text);
            else if (!shape(text).equals(before)) log.add(clock() + " ~card " + id + ": " + text);
        });
        for (String id : cards.keySet()) {
            if (!seen.containsKey(id)) log.add(clock() + " -card " + id);
        }
        cards.clear();
        cards.putAll(seen);
        int count = (int) seen.keySet().stream().filter(id -> !id.startsWith("sbu.alert")
                // The arrow under the crosshair says the step of the ladder once more; it is no card.
                && !id.equals("dungeons.copilot_aim")).count();
        if (count > mostCards) {
            mostCards = count;
            crowd = clock() + " " + seen.keySet();
        }
    }

    /** The words of a card that is up now, empty when it is not. */
    String card(String id) {
        return cards.getOrDefault(id, "");
    }

    /** The lines of the run in progress that hold {@code part}. */
    List<String> run(String part) {
        return log.subList(from, log.size()).stream().filter(line -> line.contains(part)).toList();
    }

    /** What features said in the run in progress, without the clock. */
    List<String> said() {
        return run(" said  ").stream().map(line -> line.substring(line.indexOf(" said  ") + 7)).toList();
    }
}
