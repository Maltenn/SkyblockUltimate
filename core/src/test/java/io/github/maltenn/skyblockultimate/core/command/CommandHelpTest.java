package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.command.CommandHelp.Answer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class CommandHelpTest {
    private final Map<Id, FeatureState> states = new HashMap<>();
    private final TreeMap<String, Id> running = new TreeMap<>();
    private boolean paused;
    private final CommandHelp help = new CommandHelp(id -> states.getOrDefault(id, FeatureState.ACTIVE), () -> paused, () -> running);

    private static String text(List<CommandHelp.Line> lines) {
        return String.join("\n", lines.stream().map(CommandHelp.Line::text).toList());
    }

    private static void wrong(String line, String text, String fill) {
        assertEquals(new Answer(text, fill), CommandHelp.wrong(line), line);
    }

    @Test
    void theOverviewNamesEveryCommandAndFitsAChatWindow() {
        var lines = help.overview();
        assertEquals(1 + CommandTable.Group.values().length, lines.size());
        for (var entry : CommandTable.ALL) {
            var part = lines.stream().flatMap(l -> l.parts().stream()).filter(p -> p.text().equals(entry.word())).findFirst();
            assertTrue(part.orElseThrow().fill().startsWith("/sbu " + entry.word()), entry.word());
            assertEquals(entry.does(), part.get().hover());
        }
        assertTrue(lines.getLast().text().startsWith("Developer: status"));
    }

    @Test
    void anAddOnsCommandIsListedWithItsFeature() {
        running.put("route", Id.of("world.ordered_route"));
        running.put("fish", Id.of("addon.fish"));
        help.names(id -> "Better fishing");
        assertEquals("More: fish", help.overview().getLast().text());
        assertEquals("Better fishing", help.overview().getLast().parts().getLast().hover());
        assertEquals("/sbu fish  Better fishing", text(help.about("fish")));
    }

    @Test
    void moreAboutACommandAGroupOrAWord() {
        String waypoint = text(help.about("/sbu waypoint"));
        assertTrue(waypoint.contains("/sbu waypoint add <name>  Mark where you stand"), waypoint);
        var add = help.about("waypoint").stream().flatMap(l -> l.parts().stream())
                .filter(p -> p.text().endsWith("add <name>")).findFirst().orElseThrow();
        assertEquals("/sbu waypoint add ", add.fill());
        assertEquals("For example /sbu waypoint add gate", add.hover());
        assertTrue(text(help.about("lists")).startsWith("Lists: Your own keys"));
        assertTrue(text(help.about("goto")).startsWith("/sbu area"));
        assertTrue(text(help.about("waypiont")).startsWith("/sbu waypoint"));
        assertTrue(text(help.about("fps")).startsWith("/sbu perf"));
        assertEquals("No command for \"Flux capacitor\". Look in /sbu settings Flux capacitor", text(help.about("Flux capacitor")));
        assertEquals(help.overview(), help.about(" "));
        assertTrue(text(help.about("timer start")).startsWith("/sbu timer"));
    }

    @Test
    void whyACommandDoesNotWorkNow() {
        help.names(id -> id.equals(Id.of("world.areas")) ? "Area guide" : id.value());
        assertEquals(Optional.empty(), help.unavailable("area"));
        assertEquals(Optional.empty(), help.unavailable("hud"));
        states.put(Id.of("world.areas"), FeatureState.DISABLED);
        assertEquals(new Answer("Area guide is off. Turn it on in /sbu settings Area guide", "/sbu settings Area guide"),
                help.unavailable("area").orElseThrow());
        assertTrue(text(help.overview()).contains("area (off)"));
        assertTrue(text(help.about("area")).contains("Area guide is off."));
        paused = true;
        assertEquals("The mod is paused. Go on with /sbu pause off", help.unavailable("area").orElseThrow().text());
        assertFalse(text(help.overview()).contains("(off)"));
        states.put(Id.of("world.areas"), FeatureState.ENABLED);
        assertEquals("/sbu area works on SkyBlock", help.unavailable("area").orElseThrow().text());
        states.put(Id.of("world.areas"), FeatureState.FAILED);
        assertEquals("Area guide stopped after an error. See /sbu diagnostics", help.unavailable("area").orElseThrow().text());
    }

    @Test
    void aMistypedWordNamesTheNearest() {
        assertEquals(new Answer("No command /sbu waypont. Did you mean /sbu waypoint?", "/sbu waypoint add My Gate"),
                help.unknown("waypont add My Gate"));
        assertEquals("/sbu settings", help.unknown("config").fill());
        // Two things have this name: both are said, and what works for prices still does.
        assertEquals(new Answer("No command /sbu alerts. /sbu alert: Tell me when a price is reached. "
                + "/sbu recent: What the mod told you lately", "/sbu alert"), help.unknown("alerts"));
        assertEquals("/sbu alert booster cookie below 9m", help.unknown("alerts booster cookie below 9m").fill());
        assertEquals("/sbu recent", help.unknown("notifications").fill());
        assertEquals("/sbu help", help.unknown("commands").fill());
        assertEquals("/sbu pv", help.unknown("skills").fill());
        assertEquals(new Answer("No command /sbu xyzzy. See /sbu help", "/sbu help"), help.unknown("xyzzy"));
        running.put("fish", Id.of("addon.fish"));
        assertEquals("/sbu fish", help.unknown("fihs").fill());
    }

    @Test
    void aHalfTypedCommandGetsOneExample() {
        wrong("waypoint add", "/sbu waypoint add needs a name: /sbu waypoint add gate", "/sbu waypoint add ");
        wrong("key set", "/sbu key set needs a key number and a command: /sbu key set 1 warp garden", "/sbu key set ");
        wrong("key move", "/sbu key move needs a key number, a position and a new position: /sbu key move 1 2 1", "/sbu key move ");
        wrong("todo label", "/sbu todo label needs a task and what to do: /sbu todo label fetchur Bring Fetchur his item",
                "/sbu todo label ");
        wrong("nav confirm", "/sbu nav confirm needs a short name and on or off: /sbu nav confirm farm on", "/sbu nav confirm ");
        wrong("record", "/sbu record needs one more word: start, silent or stop", "/sbu record ");
        wrong("chat", "/sbu chat needs one more word: find, hidden or history", "/sbu chat ");
    }

    @Test
    void aWrongWordGetsTheRightOne() {
        wrong("waypoint lits", "No /sbu waypoint lits. Did you mean /sbu waypoint list?", "/sbu waypoint list");
        wrong("waypoint ad My Gate", "No /sbu waypoint ad. Did you mean /sbu waypoint add?", "/sbu waypoint add My Gate");
        wrong("waypoint zzz", "No /sbu waypoint zzz. See /sbu help waypoint", "/sbu help waypoint");
        wrong("cost now", "Type only /sbu cost", "/sbu cost");
        wrong("waypoint list all", "Type only /sbu waypoint list", "/sbu waypoint list");
        wrong("key set g warp", "Cannot use \"g warp\" here. Try /sbu key set 1 warp garden", "/sbu key set ");
        wrong("privacy delete confrim", "No /sbu privacy delete confrim. Did you mean /sbu privacy delete confirm?",
                "/sbu privacy delete confirm");
    }

    @Test
    void aListCommandIsCheckedBeforeItRuns() {
        assertTrue(CommandHelp.check("todo", "done").isPresent());
        assertTrue(CommandHelp.check("tag", "remove").isPresent());
        assertEquals("/sbu alias remove cg", CommandHelp.check("alias", "remvoe cg").orElseThrow().fill());
        assertEquals("No /sbu nav zzz. See /sbu help nav", CommandHelp.check("nav", "zzz").orElseThrow().text());
        assertEquals(Optional.empty(), CommandHelp.check("log", "zealot"));
        for (String fine : List.of("", "list", "add g", "ADD g", "reset")) {
            assertEquals(Optional.empty(), CommandHelp.check("alias", fine), fine);
        }
    }

    @Test
    void theUsualVerbsWorkEverywhere() {
        assertEquals("Bob off", CommandHelp.translate("tag", "remove Bob"));
        assertEquals("Bob nice tank", CommandHelp.translate("tag", "add Bob nice tank"));
        assertEquals("* off", CommandHelp.translate("tag", "clear"));
        assertEquals("* off confirm", CommandHelp.translate("tag", "clear confirm"));
        assertEquals("delete My Farm", CommandHelp.translate("profit", "Remove My Farm"));
        assertEquals("", CommandHelp.translate("hollows", "list"));
        assertEquals("tank", CommandHelp.translate("nothing", "tank"));
    }

    @Test
    void aVerbInCapitalsIsStillThatVerb() {
        assertEquals(Optional.empty(), CommandHelp.check("alias", "Add cg warp garden"));
        assertEquals(Optional.empty(), CommandHelp.check("hollows", "Add divan"));
    }

    @Test
    void aWordInCapitalsNamesTheCommand() {
        assertEquals(new Answer("No command /sbu HUD. Did you mean /sbu hud?", "/sbu hud"), help.unknown("HUD"));
        assertEquals("/sbu settings pest Alert", help.unknown("Settings pest Alert").fill());
    }

    @Test
    void aNameThatBeginsLikeAVerbStaysAName() {
        assertEquals("clear water", CommandHelp.translate("line", "clear water"));
        assertEquals("off", CommandHelp.translate("line", "clear"));
        assertEquals("clear mithril", CommandHelp.translate("perk", "remove mithril"));
        assertEquals("copy all", CommandHelp.translate("room", "share all"));
        assertEquals("reset session", CommandHelp.translate("crown", "clear session"));
    }

    @Test
    void theNearestWord() {
        var words = List.of("timer", "tour", "tag", "todo", "tracker");
        assertEquals(Optional.of("timer"), Nearest.of("tiemr", words));
        assertEquals(Optional.of("tracker"), Nearest.of("tra", words));
        assertEquals(Optional.of("todo"), Nearest.of("TODOS", words));
        assertEquals(Optional.empty(), Nearest.of("wolf", words));
        assertEquals(Optional.empty(), Nearest.of("x", words));
    }

    @Test
    void errorsReadAsSentences() {
        assertEquals("A quote is not closed", CommandHelp.sentence("a quote is not closed"));
        assertEquals("That did not work", CommandHelp.sentence(null));
    }

    @Test
    void aNameThatIsAlsoAVerbStaysAName() {
        for (String line : List.of("line clear water", "area list of gods", "area clear lake", "bestiary list x", "diana share x")) {
            String[] parts = line.split(" ", 2);
            assertEquals(parts[1], CommandHelp.translate(parts[0], parts[1]), line);
        }
        assertEquals("off", CommandHelp.translate("line", "clear"));
        assertEquals("near", CommandHelp.translate("area", "list"));
        assertEquals("clear Mithril", CommandHelp.translate("perk", "remove Mithril"));
        assertEquals("reset profile", CommandHelp.translate("crown", "clear profile"));
        assertEquals("copy all", CommandHelp.translate("room", "share all"));
        assertEquals("paste SBU", CommandHelp.translate("profit", "import SBU"));
    }

    @Test
    void removingANoteNeverWritesOne() {
        assertEquals("Bob off", CommandHelp.translate("tag", "remove Bob the builder"));
        assertEquals("* off Bob", CommandHelp.translate("tag", "clear Bob"));
    }
}
