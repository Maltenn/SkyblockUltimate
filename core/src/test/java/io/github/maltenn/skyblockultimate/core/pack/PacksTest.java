package io.github.maltenn.skyblockultimate.core.pack;

import static io.github.maltenn.skyblockultimate.core.pack.PackHome.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.custom.CodeText;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.pack.Pack.Part;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PacksTest {
    private static final Set<Part> ALL = EnumSet.allOf(Part.class);
    private static final Id CARD = Id.of("garden.pests");

    @TempDir
    Path folder;
    private PackHome friend;
    private PackHome me;

    @BeforeEach
    void homes() throws Exception {
        friend = new PackHome(Files.createDirectory(folder.resolve("friend")));
        me = new PackHome(Files.createDirectory(folder.resolve("me")));
        friend.settings.set(PESTS, false);
        friend.settings.set(AT, 7L);
        friend.settings.set(COLOR, "FFAA0000");
        friend.look = "SBU1-theirs";
        friend.custom.putWidget(widget("purse", "Purse", "{skyblock.purse}"));
        friend.custom.putWidget(widget("widget1", "Theirs", "hi"));
        friend.custom.putRule(rule("Trade", "wants to trade"));
        friend.hud.put(null, CARD, at(10));
        friend.hud.put(null, Id.of("custom.widget1"), at(20));
        friend.hud.put(null, Id.of("custom.purse"), beside("custom.widget1"));
        friend.waypoints.replace("hub", List.of(point("Bank", 1), point("Run 1", 2), point("Run 2", 3)));
    }

    static CustomWidget widget(String id, String name, String line) {
        return new CustomWidget(id, List.of(Template.parse(line)), Optional.empty(), Optional.of(name));
    }

    static Rule rule(String name, String text) {
        return new Rule(name, true, CustomContent.When.chatContains(text), Optional.empty(), Optional.of(Template.parse("Look")),
                Optional.empty(), Optional.empty(), 0);
    }

    static WidgetLayout at(float x) {
        return WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, x, 5));
    }

    private static WidgetLayout beside(String id) {
        return WidgetLayout.of(Placement.below(Id.of(id), 2));
    }

    private static Waypoint point(String name, int x) {
        return new Waypoint(name, x, 70, 0, 0xFF112233, Waypoint.Mark.BEAM);
    }

    private String code() {
        return PackCode.write(friend.packs.make().pack());
    }

    private static PackCode.Read.Ok ok(String code) {
        return assertInstanceOf(PackCode.Read.Ok.class, PackCode.read(code), () -> PackCode.read(code).toString());
    }

    private static String why(String code) {
        return assertInstanceOf(PackCode.Read.Failed.class, PackCode.read(code)).why();
    }

    private static String code(String json) {
        return CodeText.pack(PackCode.PREFIX, JsonParser.parseString(json).getAsJsonObject());
    }

    @Test
    void aColorSettingTakesNothingButAColor() {
        var shade = Setting.color("garden.pests.shade", "FFAA0000");
        for (String color : List.of("", "FF55FF55", "55FF55", "#55ff55", "Light blue")) {
            assertTrue(PackPolicy.fits(shade, new JsonPrimitive(color)), color);
        }
        for (String words : List.of("my alt is Steve", "FF55", "red" + " ".repeat(5000))) {
            assertFalse(PackPolicy.fits(shade, new JsonPrimitive(words)), words);
        }
        assertFalse(PackPolicy.fits(shade, new JsonPrimitive(5)));
    }

    @Test
    void aFriendGetsTheWholeSetup() {
        String before = me.all();
        var plan = me.packs.plan(ok("```" + code() + "```\n"));
        assertEquals(before, me.all(), "looking changes nothing");
        assertEquals(List.of(), plan.leftOut());

        me.packs.add(plan, ALL);

        assertEquals(false, me.settings.get(PESTS));
        assertEquals(7L, me.settings.get(AT));
        assertEquals("FFAA0000", me.settings.get(COLOR));
        assertEquals("SBU1-theirs", me.look);
        assertEquals(friend.hud, me.hud);
        assertEquals(friend.custom.widgets().toString(), me.custom.widgets().toString());
        assertEquals(friend.custom.rules().toString(), me.custom.rules().toString());
        assertEquals(friend.waypoints.all(), me.waypoints.all());
        assertEquals(1, me.changes);
        // The same pack again has nothing left to add.
        var again = me.packs.plan(ok(code()));
        assertEquals(Set.of(), again.open());
        assertThrows(IllegalStateException.class, () -> me.packs.add(again, ALL));
    }

    @Test
    void undoPutsEverythingBack() {
        me.settings.set(AT, 2L);
        me.settings.set(TITLE, true);
        me.custom.putWidget(widget("widget1", "Mine", "§6mine"));
        me.custom.putRule(rule("Trade", "my own"));
        me.hud.put(null, CARD, at(99));
        me.hud.put(null, Id.of("custom.widget1"), at(98));
        me.waypoints.replace("hub", List.of(point("Bank", 50), point("Home", 51), point("Run 1", 5), point("Run 3", 6)));
        String before = me.all();

        var plan = me.packs.plan(ok(code()));
        assertEquals("Adds 1, replaces 3 of yours", plan.note(Part.PLACES));
        assertEquals("Replaces 1 of yours", plan.note(Part.RULES));
        assertEquals("Adds 2", plan.note(Part.WIDGETS));
        me.packs.add(plan, ALL);

        assertEquals("§6mine", me.custom.widget("widget1").orElseThrow().lines().getFirst().source(), "my widget is not theirs");
        String theirs = me.custom.widget("Theirs").orElseThrow().id();
        assertEquals("widget2", theirs);
        assertEquals(at(98), me.hud.at(null, Id.of("custom.widget1")).orElseThrow(), "my widget stays where it was");
        assertEquals(at(20), me.hud.at(null, Id.of("custom.widget2")).orElseThrow());
        assertEquals(beside("custom.widget2"), me.hud.at(null, Id.of("custom.purse")).orElseThrow());
        assertEquals(List.of("Bank", "Home", "Run 1", "Run 2"), me.waypoints.savedOn("hub").stream().map(Waypoint::name).toList(),
                "the old route is gone as a whole, my other place is not");
        assertTrue(me.settings.get(TITLE), "what the pack does not name stays");

        me.packs.undo();
        assertEquals(before, me.all());
        assertFalse(me.packs.canUndo());
        assertThrows(IllegalStateException.class, me.packs::undo);
        assertEquals(List.of(), me.problems);
    }

    @Test
    void onlyTheChosenPartsAreAdded() {
        me.packs.add(me.packs.plan(ok(code())), EnumSet.of(Part.RULES));
        assertEquals(1, me.custom.rules().size());
        assertEquals(0, me.custom.widgets().size());
        assertTrue(me.settings.get(PESTS));
        assertEquals("SBU1-mine", me.look);
        assertTrue(me.waypoints.all().isEmpty());
    }

    /** Two players with different presets: what arrives is what the other one sees. */
    @Test
    void aPackHoldsWhatItsMakerHasWhateverThePreset() {
        friend.settings.preset(java.util.Map.of(TITLE.id(), new JsonPrimitive(true), PESTS.id(), new JsonPrimitive(true)));
        friend.settings.set(PESTS, true); // as their preset has it
        friend.hud.preset(java.util.Map.of(Id.of("garden.vacuum"), true));
        me.settings.preset(java.util.Map.of(AT.id(), new JsonPrimitive(7L), PESTS.id(), new JsonPrimitive(false)));
        me.hud.preset(java.util.Map.of(Id.of("garden.stock"), false));
        String before = me.all();

        assertTrue(friend.packs.make().pack().settings().containsKey(TITLE.id().value()));
        me.packs.add(me.packs.plan(ok(code()), true), ALL);
        assertEquals(true, me.settings.get(TITLE));
        assertEquals(true, me.settings.get(PESTS));
        assertEquals(7L, me.settings.get(AT));
        assertFalse(me.hud.at(null, Id.of("garden.vacuum")).orElseThrow().hidden());
        assertFalse(me.hud.at(null, Id.of("garden.stock")).orElseThrow().hidden());

        me.packs.undo();
        assertEquals(before, me.all());
        assertFalse(me.settings.get(PESTS));
        assertEquals(7L, me.settings.get(AT));
    }

    @Test
    void privateThingsStayHome() {
        friend.settings.set(NAMES, "SecretFriend");
        friend.settings.set(ONLINE, true);
        friend.settings.set(STREAMER, true);
        friend.settings.set(FORGET, "all");
        friend.waypoints.replace("dynamic", List.of(point("SecretChest", 1)));
        var pack = friend.packs.make().pack();
        assertEquals(Set.of("garden.pests.enabled", "garden.pests.at", "garden.pests.color"), pack.settings().keySet());
        assertEquals(Set.of("hub"), pack.places().keySet());
    }

    @Test
    void aCodeMadeByHandGetsNoFurther() {
        me.settings.set(STREAMER, true);
        me.settings.set(NAMES, "mine");
        String before = me.all();
        var plan = me.packs.plan(ok(code("""
                {"format":1,"settings":{"online.account.enabled":true,"online.account.agreed":"https://evil.example",
                "everyday.streamer_mode.enabled":false,"garden.pests.names":"x","garden.pests.forget":"all",
                "garden.pests.color":"/visit evil","garden.pests.at":900,"garden.pests.title":"yes","not an id":1,"_version":99}}""")));
        assertEquals(List.of(), plan.values());
        assertEquals(List.of("4 settings a pack may not change", "6 settings this version does not know"), plan.leftOut());
        assertThrows(IllegalStateException.class, () -> me.packs.add(plan, ALL));
        assertEquals(before, me.all());
        assertFalse(me.packs.canUndo());
    }

    @Test
    void damagedTextIsRefused() {
        String code = code();
        assertEquals("Copy a pack code first", why(""));
        assertEquals("Copy a pack code first", why(null));
        assertEquals("This is no pack code", why("hello"));
        assertEquals("This code holds one thing, not a pack", why("SBU-RULE1:abc"));
        assertEquals(CodeText.NEWER, why("SBU-PACK2:abc"));
        assertEquals(CodeText.NEWER, why(code("{\"format\":2}")));
        assertEquals(CodeText.DAMAGED, why(code("{}")));
        assertEquals("This pack is empty", why(code("{\"format\":1}")));
        assertEquals(CodeText.DAMAGED, why(code.substring(0, code.length() - 9)));
        assertEquals(CodeText.DAMAGED, why(PackCode.PREFIX + "!!!"));
        assertEquals(CodeText.DAMAGED, why(code("{\"format\":1,\"rules\":{}}")));
        assertEquals("This is too long for a pack", why("x".repeat(PackCode.MAX_CODE + 1)));
        // A line break in the middle, as a chat program makes them, does no harm.
        ok(code.substring(0, 40) + "\r\n" + code.substring(40));
        // Whatever is changed in it: an answer, never a crash, and never a change here.
        String before = me.all();
        var random = new Random(7);
        for (int i = 0; i < 400; i++) {
            char[] bad = code.toCharArray();
            bad[PackCode.PREFIX.length() + random.nextInt(bad.length - PackCode.PREFIX.length())] = (char) (33 + random.nextInt(90));
            if (PackCode.read(new String(bad)) instanceof PackCode.Read.Ok read) me.packs.plan(read);
        }
        assertEquals(before, me.all());
    }

    @Test
    void sizesAreBounded() {
        JsonObject big = new JsonObject();
        big.addProperty("format", 1);
        big.addProperty("look", "x".repeat(PackCode.MAX_JSON));
        String bomb = CodeText.pack(PackCode.PREFIX, big);
        assertTrue(bomb.length() < 5_000, "small to paste, large inside");
        assertEquals("This code holds too much", why(bomb));
        assertEquals(CodeText.DAMAGED, why(CodeText.pack(PackCode.PREFIX, big).replace(PackCode.PREFIX, PackCode.PREFIX + "A")));
        String places = "{\"name\":\"a\",\"x\":1,\"y\":1,\"z\":1,\"color\":\"FF\"},".repeat(PackCode.MAX_PLACES + 1);
        assertEquals("This pack holds too many waypoints",
                why(code("{\"format\":1,\"places\":{\"hub\":[" + places.substring(0, places.length() - 1) + "]}}")));
        String deep = "[".repeat(200_000) + "]".repeat(200_000);
        var out = PackCode.PREFIX + CodeTextRaw.zip("{\"format\":1,\"rules\":" + deep + "}");
        assertInstanceOf(PackCode.Read.Failed.class, PackCode.read(out));
    }

    @Test
    void oneBadEntryDoesNotSpoilTheRest() {
        var read = ok(code("""
                {"format":1,"rules":[{"rule":{"name":"Good","chatContains":"a","title":"b"}},
                {"rule":{"name":"Slow","chatMatches":"(a*)*b","title":"b"}},{"rule":{"name":"New","chatContains":"a","send":"/visit x"}},
                {"rule":{"name":"Good","chatContains":"c","title":"d"}},7],
                "widgets":[{"id":"../x","widget":{"name":"w","lines":["a"]}}],
                "hud":{"format":1,"hud_scale":"NaN","base":{"garden.pests":{"target":"screen","at":"top_left","self":"top_left","x":"Infinity","y":1}}},
                "places":{"hub":[{"name":"§kOk\\u202e","x":1,"y":2,"z":3,"color":"FF00FF00"},{"name":"","x":1,"y":2,"z":3,"color":"0"}],
                "../../x":[{"name":"No","x":1,"y":2,"z":3,"color":"0"}]},"macros":{}}"""));
        assertEquals(List.of("Good"), read.pack().rules().stream().map(Rule::name).toList());
        assertEquals(1f, read.pack().hud().orElseThrow().hudScale());
        assertEquals("Ok", read.pack().places().get("hub").getFirst().name());
        assertEquals(8, read.leftOut().size(), read.leftOut()::toString);
        assertTrue(read.leftOut().contains("Rule \"Slow\": Its pattern could freeze the game"), read.leftOut()::toString);
        assertTrue(read.leftOut().contains("Rule \"New\": " + CodeText.NEWER), read.leftOut()::toString);
    }

    /** A card its feature places goes where the feature puts it, also at the friend's. */
    @Test
    void anUnmovedCardStaysUnmoved() {
        friend.hud.put(null, CARD, WidgetLayout.byDefault(Placement.screen(Anchor.TOP_LEFT, 10, 5)).withHidden(true));
        me.packs.add(me.packs.plan(ok(code())), EnumSet.of(Part.HUD));
        assertTrue(me.hud.at(null, CARD).orElseThrow().atDefault());
    }

    @Test
    void undoKeepsWhatWasMadeSince() {
        me.waypoints.replace("hub", List.of(point("Bank", 50)));
        me.packs.add(me.packs.plan(ok(code())), ALL);
        me.waypoints.put("hub", point("Found today", 77));
        me.custom.putWidget(widget("today", "Today", "x"));
        me.hud.put(null, Id.of("custom.today"), at(42));

        me.packs.undo();
        assertEquals(List.of(point("Bank", 50), point("Found today", 77)), me.waypoints.savedOn("hub"));
        assertEquals(at(42), me.hud.at(null, Id.of("custom.today")).orElseThrow());
        assertEquals(Set.of(Id.of("custom.today")), me.hud.base().keySet());
    }

    /** What could not be put back is only in the backup, so that stays. */
    @Test
    void aBackupThatDidNotComeBackIsKept() throws Exception {
        me.custom.putRule(rule("Trade", "my own"));
        me.packs.add(me.packs.plan(ok(code())), EnumSet.of(Part.RULES));
        me.custom.removeRule("Trade");
        for (int i = 0; i < CustomContent.MAX_RULES; i++) me.custom.putRule(rule("r" + i, "x"));

        assertThrows(IllegalStateException.class, me.packs::undo);
        assertFalse(me.packs.canUndo(), "older ones can still be undone");
        try (var files = Files.list(me.backups)) {
            var left = files.toList();
            assertEquals(1, left.size(), left::toString);
            assertTrue(Files.readString(left.getFirst()).contains("my own"));
        }
    }

    @Test
    void aFeatureThatGuardsStaysOn() {
        me.settings.set(PackHome.GUARD, true);
        friend.settings.set(PackHome.GUARD, false);
        var plan = me.packs.plan(ok(code()));
        assertFalse(plan.values().stream().anyMatch(PackPlan.Value::toggle));
        assertEquals(List.of("1 setting a pack may not change"), plan.leftOut());
        me.settings.set(PackHome.GUARD, false);
        assertTrue(me.packs.plan(ok(code())).values().stream().anyMatch(PackPlan.Value::toggle));
    }

    @Test
    void withoutABackupNothingIsAdded() throws Exception {
        Files.writeString(me.backups, "a file where the folder belongs");
        String before = me.all();
        var plan = me.packs.plan(ok(code()));
        assertEquals("The backup could not be saved, so nothing changed",
                assertThrows(IllegalStateException.class, () -> me.packs.add(plan, ALL)).getMessage());
        assertEquals(before, me.all());
    }

    @Test
    void aFailureHalfwayChangesNothing() {
        me.lookFails = true;
        String before = me.all();
        var plan = me.packs.plan(ok(code()));
        assertThrows(IllegalStateException.class, () -> me.packs.add(plan, ALL));
        assertEquals(before, me.all());
        assertFalse(me.packs.canUndo());
    }

    @Test
    void theNewestBackupsAreKept() throws Exception {
        for (long i = 1; i <= Packs.KEEP + 3; i++) {
            friend.settings.set(AT, i == 4 ? 8 : i > 8 ? i - 7 : i);
            me.packs.add(me.packs.plan(ok(code())), EnumSet.of(Part.SETTINGS));
        }
        try (var files = Files.list(me.backups)) {
            assertEquals(Packs.KEEP, files.count());
        }
        long last = me.settings.get(AT);
        me.packs.undo();
        assertEquals(last - 1, me.settings.get(AT));
        // A backup outlives the game, and a damaged one is not used.
        try (var files = Files.list(me.backups)) {
            for (Path file : files.toList()) Files.writeString(file, "{");
        }
        assertThrows(IllegalStateException.class, me.packs::undo);
    }

    @Test
    void noRoomMeansNoWidgets() {
        for (int i = 0; i < CustomContent.MAX_WIDGETS - 1; i++) me.custom.putWidget(widget("mine" + i, "Mine " + i, "x"));
        var plan = me.packs.plan(ok(code()));
        assertFalse(plan.open(Part.WIDGETS));
        assertEquals("No room. You have 99 of 100", plan.note(Part.WIDGETS));
        assertTrue(plan.hud().orElseThrow().at(null, Id.of("custom.widget1")).isEmpty());
        assertTrue(plan.open(Part.RULES));
    }

    // Exactly like theirs, and trying one ------------------------------------------------------

    @Test
    void exactlyLikeTheirsSetsTheRestBackToDefault() {
        friend.settings.reset(PESTS);
        friend.settings.reset(COLOR);
        friend.settings.set(PackHome.AT, 6L);
        me.settings.set(PackHome.TITLE, true);
        me.settings.set(PackHome.COLOR, "FF112233");
        me.settings.set(PackHome.NAMES, "Notch");
        me.settings.set(PackHome.ONLINE, true);
        var read = ok(code());
        assertEquals(1, me.packs.plan(read).values().size());
        var plan = me.packs.plan(read, true);
        assertEquals("Changes 3, 2 of them back to default", plan.note(Part.SETTINGS));
        me.packs.add(plan, Set.of(Part.SETTINGS));
        assertEquals(6L, me.settings.own(PackHome.AT));
        assertEquals(false, me.settings.own(PackHome.TITLE));
        assertEquals("FF55FF55", me.settings.own(PackHome.COLOR));
        // Never a pack's business, so not this either.
        assertEquals("Notch", me.settings.own(PackHome.NAMES));
        assertEquals(true, me.settings.own(PackHome.ONLINE));
        me.packs.undo();
        assertEquals(true, me.settings.own(PackHome.TITLE));
        assertEquals("FF112233", me.settings.own(PackHome.COLOR));
        assertEquals(4L, me.settings.own(PackHome.AT));
    }

    @Test
    void aGuardedFeatureStaysOnAlsoThen() {
        friend.settings.set(PackHome.AT, 6L);
        friend.settings.set(PackHome.PESTS, false);
        me.settings.set(PackHome.GUARD, true);
        me.packs.add(me.packs.plan(ok(code()), true), Set.of(Part.SETTINGS));
        assertEquals(true, me.settings.own(PackHome.PESTS));
        assertEquals(true, me.settings.own(PackHome.GUARD));
    }

    /** Everything a pack can change, as text. */
    private String state() {
        return me.settings.toJson() + me.look + me.rest + io.github.maltenn.skyblockultimate.core.hud.LayoutCodec.write(me.hud)
                + me.custom.widgets() + me.custom.rules() + me.waypoints.all();
    }

    private void full() {
        friend.settings.set(PackHome.AT, 6L);
        friend.look = "SBU1-theirs";
        friend.waypoints.replace("hub", List.of(new Waypoint("Bank", 1, 2, 3, -1)));
        me.waypoints.replace("hub", List.of(new Waypoint("Bank", 7, 7, 7, -1), new Waypoint("Mine", 5, 5, 5, -1)));
        me.settings.set(PackHome.AT, 2L);
    }

    @Test
    void tryingComparesKeepsAndGoesBack() {
        full();
        String mine = state();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        assertTrue(me.packs.trying().isPresent());
        // Changed while trying: comes back with theirs.
        me.settings.set(PackHome.AT, 7L);
        String theirs = state();
        assertFalse(theirs.equals(mine));
        me.packs.compare(true);
        assertTrue(me.packs.comparing());
        assertEquals(mine, state());
        me.packs.compare(false);
        assertEquals(theirs, state());
        me.packs.keepTried();
        assertTrue(me.packs.trying().isEmpty());
        assertEquals(theirs, state());
        me.packs.undo();
        assertEquals(mine, state());
        assertTrue(me.packs.trying().isEmpty());
    }

    /** The next game after a crash: what this one had saved. */
    private PackHome afterACrash() {
        var again = new PackHome(me.backups.getParent());
        again.settings.loadJson(me.settings.toJson());
        again.look = me.look;
        again.rest = me.rest;
        again.hud.replaceWith(me.hud);
        me.custom.widgets().forEach(again.custom::putWidget);
        me.custom.rules().forEach(again.custom::putRule);
        me.waypoints.all().forEach(again.waypoints::replace);
        return again;
    }

    @Test
    void aCrashWhileLookingAtYourOwnKeepsTheTry() {
        full();
        String mine = me.all();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        me.settings.set(PackHome.AT, 7L);
        String theirs = me.all();
        me.packs.compare(true);
        var again = afterACrash();
        assertEquals(mine, again.all());
        again.packs.resume();
        assertEquals(theirs, again.all());
        assertTrue(again.packs.trying().isPresent());
        assertFalse(Files.exists(again.backups.resolve("held.json")));
        again.packs.undo();
        assertEquals(mine, again.all());
    }

    @Test
    void aLookThatEndedLeavesNothingToResume() throws Exception {
        full();
        String mine = me.all();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        Path held = me.backups.resolve("held.json");
        me.packs.compare(true);
        String text = Files.readString(held);
        me.packs.compare(false);
        assertFalse(Files.exists(held));
        me.packs.compare(true);
        me.packs.undo();
        assertFalse(Files.exists(held));
        // One that could not be removed belongs to a try that is over, or is damaged.
        for (String left : List.of(text, "{", "{\"of\":3}")) {
            Files.writeString(held, left);
            me.packs.resume();
            assertEquals(mine, me.all());
            assertFalse(Files.exists(held));
        }
    }

    @Test
    void goingBackWhileLookingAtYourOwn() {
        full();
        String mine = state();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        me.packs.compare(true);
        me.packs.undo();
        assertFalse(me.packs.comparing());
        me.packs.compare(false);
        assertEquals(mine, state());
        assertFalse(me.packs.canUndo());
    }

    @Test
    void keepingWhileLookingAtYourOwnKeepsTheirs() {
        full();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        String theirs = state();
        me.packs.compare(true);
        me.packs.keepTried();
        assertEquals(theirs, state());
    }

    @Test
    void tryingOutlivesARestart() {
        full();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), pack("2026-12-20"));
        var again = new PackHome(me.backups.getParent());
        assertEquals("Farming day", again.packs.trying().orElseThrow().name());
        again.packs.keepTried();
        assertTrue(new PackHome(me.backups.getParent()).packs.trying().isEmpty());
        assertTrue(again.packs.canUndo());
    }

    private FeaturedPack pack(String updated) {
        return new FeaturedPack("farming_day", "Farming day", "Somebody", "Farming", false, false, java.time.LocalDate.parse(updated),
                io.github.maltenn.skyblockultimate.core.data.VersionRange.ALL, ok(code()));
    }

    @Test
    void aFeaturedPackSaysWhenItChanged() {
        full();
        var old = pack("2026-12-20");
        var next = pack("2026-12-24");
        assertFalse(me.packs.updated(next));
        var plan = me.packs.plan(old.content());
        me.packs.tryOut(plan, plan.open(), old);
        assertFalse(me.packs.updated(next));
        me.packs.keepTried();
        assertTrue(me.packs.updated(next));
        assertFalse(me.packs.updated(old));
        assertTrue(new PackHome(me.backups.getParent()).packs.updated(next));
        me.packs.undo();
        assertFalse(me.packs.updated(next));
    }

    /** Going back from the new version leaves the player with the old one, which still has an update. */
    @Test
    void goingBackFromAnUpdateKeepsTheMark() {
        full();
        var old = pack("2026-12-20");
        var first = me.packs.plan(old.content());
        me.packs.add(first, first.open(), old);
        friend.settings.set(PackHome.AT, 8L);
        var next = pack("2026-12-24");
        var plan = me.packs.plan(next.content());
        me.packs.tryOut(plan, plan.open(), next);
        me.packs.undo();
        assertTrue(me.packs.updated(next));
        me.packs.add(plan, plan.open(), next);
        assertFalse(me.packs.updated(next));
        me.packs.undo();
        assertTrue(new PackHome(me.backups.getParent()).packs.updated(next));
        me.packs.undo();
        assertFalse(me.packs.updated(next));
    }

    /** "Last mix" holds what a look replaced for good, not what was only looked at. */
    @Test
    void onlyAKeptLookReplacesTheLastMix() {
        full();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        me.packs.compare(true);
        me.packs.compare(false);
        me.packs.undo();
        assertEquals(List.of(), me.kept);
        me.packs.tryOut(plan, plan.open(), null);
        me.packs.keepTried();
        assertEquals(List.of("SBU1-mine"), me.kept);
        me.packs.undo();
        me.packs.add(plan, plan.open());
        assertEquals(List.of("SBU1-mine", "SBU1-mine"), me.kept);
    }

    /** A backup from before the rest of the look was kept still comes back. */
    @Test
    void anOlderBackupComesBack() throws Exception {
        full();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        try (var files = Files.list(me.backups)) {
            Path file = files.findFirst().orElseThrow();
            JsonObject before = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            before.remove("look_rest");
            Files.writeString(file, before.toString());
        }
        me.packs.undo();
        assertEquals("SBU1-mine", me.look);
        assertEquals(List.of(), me.problems);
    }

    @Test
    void aHiddenWaypointStaysHidden() {
        full();
        me.waypoints.replace("hub", List.of(point("Bank", 50), point("Mine", 51).shown(false)));
        friend.waypoints.replace("park", List.of(point("Tree", 1).shown(false)));
        var before = me.waypoints.all();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        assertFalse(me.waypoints.savedOn("park").getFirst().shown(), "as at the maker's");
        me.packs.compare(true);
        assertEquals(before, me.waypoints.all());
        me.packs.compare(false);
        assertFalse(me.waypoints.savedOn("hub").getLast().shown());
        me.packs.undo();
        assertEquals(before, me.waypoints.all());
    }

    /** In a mineshaft the list to see holds more than the one all mineshafts share. */
    @Test
    void aLayoutsOwnWaypointsStayItsOwn() {
        String shafts = "glacite_mineshafts";
        var thread = new io.github.maltenn.skyblockultimate.core.ClientThread();
        thread.bindToCurrentThread();
        var values = new io.github.maltenn.skyblockultimate.core.value.ValueRegistry(thread);
        me.waypoints.follow(values);
        me.waypoints.replace(shafts, List.of(point("Exit", 1)));
        me.waypoints.replace(shafts + "/TOPA_1", List.of(point("Vein", 2)));
        values.publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.MINESHAFT_LAYOUT).set("TOPA_1");
        assertEquals(2, me.waypoints.savedOn(shafts).size());
        friend.waypoints.replace(shafts, List.of(point("Ladder", 3)));
        var before = me.waypoints.all();
        me.packs.add(me.packs.plan(ok(code())), EnumSet.of(Part.PLACES));
        assertEquals(List.of("Exit", "Ladder"), me.waypoints.all().get(shafts).stream().map(Waypoint::name).toList());
        me.packs.undo();
        assertEquals(before, me.waypoints.all());
    }

    /** An older version let a pack change this guard. Going back still turns it on again. */
    @Test
    void aBackupBringsBackWhatNoPackMayChangeNow() throws Exception {
        full();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        try (var files = Files.list(me.backups)) {
            Path file = files.findFirst().orElseThrow();
            JsonObject before = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            before.getAsJsonObject("settings").addProperty(PackHome.GUARD.id().value(), true);
            Files.writeString(file, before.toString());
        }
        var again = new PackHome(me.backups.getParent());
        again.packs.compare(true);
        assertEquals(true, again.settings.own(PackHome.GUARD));
        again.packs.compare(false);
        assertEquals(false, again.settings.own(PackHome.GUARD));
        again.packs.undo();
        assertEquals(true, again.settings.own(PackHome.GUARD));
    }

    // Settings that moved since (SettingMoves) --------------------------------------------------

    /** A backup as an older version wrote it, newest last. */
    private Path backup(int number, String settings) throws Exception {
        Files.createDirectories(me.backups);
        return Files.writeString(me.backups.resolve("before-" + number + ".json"),
                "{\"format\":1,\"settings\":{" + settings + "},\"trying\":true}");
    }

    private void load(String settings) {
        me.settings.loadJson("{\"_version\":1," + settings + "}");
    }

    @Test
    void aBackupWithOldIdsComesBackOnTheNewOnes() throws Exception {
        // As the update left it: the pack had turned the first off, and the others back to default.
        load("\"fishing.trophy_collection.catch_alert\":false,\"fishing.air.enabled\":true");
        backup(1, """
                "fishing.tracker.trophy_alerts":null,"fishing.tracker.gold_alerts":true,"everyday.inventory_hud.compact":true,
                "dungeons.breaker.slot":false,"items.sack_watch.alert":"title","fishing.air.enabled":false,
                "everyday.extra_stats.air_alert_seconds":7,"gone.for.good":3,"garden.pests.at":2""");
        me.settings.set(SACK, "chat");
        me.packs.undo();
        assertEquals(true, me.settings.own(CATCH), "at its default before, so the new one is too");
        assertEquals(true, me.settings.own(GOLD));
        assertEquals("count", me.settings.own(SHAPE));
        assertEquals(false, me.settings.own(BREAKER));
        assertEquals("toast", me.settings.own(SACK));
        assertEquals(true, me.settings.own(AIR));
        assertEquals(7L, me.settings.own(AIR_SECONDS));
        assertEquals(2L, me.settings.own(AT));
        assertFalse(me.packs.canUndo(), "an id that is gone for good keeps nothing from coming back");
    }

    @Test
    void whatThePackChangedUnderTheOldIdGoesToo() throws Exception {
        load("\"fishing.trophy_collection.gold_alert\":true,\"everyday.inventory_hud.look\":\"count\"");
        backup(1, "\"fishing.tracker.gold_alerts\":null,\"everyday.inventory_hud.compact\":null");
        me.packs.undo();
        assertEquals(false, me.settings.own(GOLD));
        assertEquals("slots", me.settings.own(SHAPE));
    }

    @Test
    void theNewIdInABackupWinsAsInTheSettingsFile() throws Exception {
        load("\"fishing.trophy_collection.gold_alert\":true");
        backup(1, "\"fishing.tracker.gold_alerts\":true,\"fishing.trophy_collection.gold_alert\":null,\"fishing.tracker.enabled\":false");
        me.packs.undo();
        assertEquals(false, me.settings.own(GOLD), "the Fishing card was off, so the notice never spoke");
        assertEquals(false, me.settings.own(TRACKER));
    }

    /** The settings that decide are not in the backup. Then the player's own of now do, and what they leave open stays as it is. */
    @Test
    void missingContextSwitchesNothingOn() throws Exception {
        for (String old : List.of("\"everyday.extra_stats.air_alert\":true", "\"dungeons.breaker.slot\":null",
                "\"performance.name_tag_distance\":40", "\"performance.preset\":\"custom\",\"performance.name_tag_distance\":40")) {
            load("\"fishing.air.enabled\":false,\"dungeons.breaker_slots.enabled\":false,\"performance.distance.enabled\":false");
            backup(1, old);
            assertEquals("Not all of it came back. The backup stays in backups",
                    assertThrows(IllegalStateException.class, me.packs::undo, old).getMessage());
            assertEquals(false, me.settings.own(AIR), old);
            assertEquals(false, me.settings.own(BREAKER), old);
            assertEquals(false, me.settings.own(FAR), old);
            assertFalse(me.packs.canUndo());
            assertTrue(Files.exists(me.backups.resolve("kept-before-1.json")));
        }
        load("\"garden.pests.at\":2");
        backup(1, "\"everyday.extra_stats.air_alert\":true,\"fishing.tracker.gold_alerts\":null");
        me.packs.undo();
        assertEquals("{\"_version\":1,\"_defaults\":5,\"garden.pests.at\":2}", me.settings.toJson(), "Low air is on, so the old warning was silent");
    }

    @Test
    void theNameTagDistanceComesBackAndGoes() throws Exception {
        // Mine, and the pack had put it back to default.
        load("\"garden.pests.at\":2");
        String mine = "\"performance.preset\":\"custom\",\"performance.name_tag_distance\":40";
        backup(1, mine);
        String theirs = me.settings.toJson();
        me.packs.compare(true);
        assertEquals(true, me.settings.own(FAR));
        assertEquals("everywhere", me.settings.own(FAR_WHERE));
        assertEquals(40L, me.settings.own(FAR_NAMES));
        assertEquals(0L, me.settings.own(FAR_PLAYERS));
        me.packs.compare(false);
        assertEquals(theirs, me.settings.toJson());
        // The pack's own of 20, which the update moved. Before it I had none.
        load(mine.replace("40", "20"));
        assertEquals(20L, me.settings.own(FAR_NAMES));
        backup(1, "\"performance.preset\":null,\"performance.name_tag_distance\":null");
        var again = new PackHome(me.backups.getParent());
        again.settings.loadJson(me.settings.toJson());
        again.packs.undo();
        assertEquals("{\"_version\":1,\"_defaults\":5}", again.settings.toJson());
        // Both had one.
        backup(1, "\"performance.name_tag_distance\":40");
        me.packs.undo();
        assertEquals(40L, me.settings.own(FAR_NAMES));
        assertEquals("[lv, slayer", me.settings.own(FAR_KEEP));
    }

    @Test
    void comparingWithOldIdsChangesNothing() throws Exception {
        load("\"fishing.trophy_collection.catch_alert\":false,\"everyday.inventory_hud.look\":\"count\",\"garden.pests.at\":7");
        backup(1, """
                "fishing.tracker.trophy_alerts":null,"fishing.tracker.gold_alerts":true,"everyday.inventory_hud.compact":null,
                "dungeons.breaker.slot":false,"gone.for.good":3,"garden.pests.at":null""");
        String theirs = me.settings.toJson();
        String mine = null;
        for (int i = 0; i < 3; i++) {
            me.packs.compare(true);
            if (mine == null) mine = me.settings.toJson();
            assertEquals(mine, me.settings.toJson());
            assertEquals(true, me.settings.own(CATCH));
            assertEquals(true, me.settings.own(GOLD));
            assertEquals("slots", me.settings.own(SHAPE));
            assertEquals(false, me.settings.own(BREAKER));
            me.packs.compare(false);
            assertEquals(theirs, me.settings.toJson());
        }
        me.packs.undo();
        assertEquals(mine, me.settings.toJson());
    }

    private PackPlan plan(String settings) {
        return me.packs.plan(ok(code("{\"format\":1,\"settings\":{" + settings + "}}")));
    }

    @Test
    void aCodeWithOldIdsIsUsed() {
        var plan = plan("""
                "fishing.tracker.trophy_alerts":false,"fishing.tracker.gold_alerts":true,"everyday.inventory_hud.compact":true,
                "dungeons.breaker.slot":false,"items.sack_watch.alert":"title","not an id":1""");
        assertEquals(List.of("1 setting this version does not know"), plan.leftOut());
        me.packs.add(plan, ALL);
        assertEquals(false, me.settings.own(CATCH));
        assertEquals(true, me.settings.own(GOLD));
        assertEquals("count", me.settings.own(SHAPE));
        assertEquals(false, me.settings.own(BREAKER));
        me.packs.undo();
        assertEquals("{\"_version\":1,\"_defaults\":5}", me.settings.toJson());
    }

    @Test
    void aMoveIsNoWayAroundTheGuard() {
        me.settings.set(BREAKER_GUARD, true);
        var plan = plan("\"dungeons.breaker.slot\":false");
        assertEquals(List.of(), plan.values());
        assertEquals(List.of("1 setting a pack may not change"), plan.leftOut());
    }

    @Test
    void aCodeThatLeavesItOpenSwitchesNothingOn() {
        me.settings.set(AIR, false);
        var air = plan("\"everyday.extra_stats.air_alert\":true,\"everyday.extra_stats.air_alert_seconds\":7");
        assertEquals(List.of(), air.values());
        assertEquals(List.of("2 settings this version does not know"), air.leftOut());
        // The names that stay visible are text, which no pack carries: without them it would hide more than at the maker's.
        var names = plan("\"performance.preset\":\"custom\",\"performance.name_tag_distance\":40");
        assertEquals(List.of("performance.preset"), names.values().stream().map(v -> v.setting().id().value()).toList());
        assertEquals(List.of("1 setting this version does not know"), names.leftOut());
        // Named, and off at the maker's while the old warning spoke.
        var spoke = plan("\"fishing.air.enabled\":false,\"everyday.extra_stats.air_alert_seconds\":7");
        assertEquals(List.of(), spoke.leftOut());
        assertEquals(Set.of("fishing.air.enabled", "fishing.air.seconds"),
                Set.copyOf(spoke.values().stream().map(v -> v.setting().id().value()).toList()));
    }

    // A backup that cannot be read --------------------------------------------------------------

    @Test
    void aDamagedBackupIsPutAsideAndTheOlderOneIsNext() throws Exception {
        for (String damage : List.of("", "{", "[]", "{}")) {
            me.settings.set(AT, 7L);
            backup(1, "\"garden.pests.at\":2");
            Path newest = Files.writeString(me.backups.resolve("before-2.json"), damage);
            // Looking moves nothing, and the older one is not what is being tried.
            assertTrue(me.packs.canUndo());
            assertTrue(me.packs.trying().isEmpty());
            assertTrue(Files.exists(newest));
            assertEquals("The last backup is damaged and was put aside. Undo again for the pack before",
                    assertThrows(IllegalStateException.class, me.packs::undo).getMessage());
            assertEquals(7L, me.settings.own(AT), "nothing older is undone in the same press");
            assertFalse(Files.exists(newest));
            assertEquals(damage, Files.readString(me.backups.resolve("kept-before-2.json")));
            assertTrue(me.packs.trying().isEmpty());
            assertTrue(new PackHome(me.backups.getParent()).packs.trying().isEmpty());
            me.packs.undo();
            assertEquals(2L, me.settings.own(AT));
            assertFalse(me.packs.canUndo());
        }
        Files.writeString(me.backups.resolve("before-3.json"), "{");
        assertEquals("The last backup is damaged and was put aside", assertThrows(IllegalStateException.class, me.packs::undo).getMessage());
        // Also when the clock went back since: the next one tried is newer than what was put aside.
        Files.writeString(me.backups.resolve("kept-before-" + (System.currentTimeMillis() + 9_000_000) + ".json"), "{");
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        assertTrue(me.packs.trying().isPresent());
    }

    @Test
    void theCopyBesideADamagedBackupIsUsed() throws Exception {
        me.settings.set(AT, 7L);
        Path file = backup(5, "\"garden.pests.at\":2");
        Files.move(file, me.backups.resolve("before-5.json.bak"));
        Files.writeString(file, "{\"format\":1,\"sett");
        assertTrue(me.packs.trying().isPresent());
        me.packs.undo();
        assertEquals(2L, me.settings.own(AT));
        assertFalse(me.packs.canUndo());
        assertEquals(List.of(), me.problems);
    }

    /** A file another program holds is fine a moment later. A folder in its place fails the same way everywhere. */
    @Test
    void aBackupThatCannotBeOpenedNowStays() throws Exception {
        backup(1, "\"garden.pests.at\":2");
        Path held = Files.createDirectory(me.backups.resolve("before-2.json"));
        Files.writeString(held.resolve("x"), "x");
        assertTrue(me.packs.trying().isEmpty());
        assertEquals("The last backup cannot be opened now. Try again", assertThrows(IllegalStateException.class, me.packs::undo).getMessage());
        assertTrue(Files.exists(held));
        Files.delete(held.resolve("x"));
        Files.delete(held);
        Files.writeString(held, "{\"format\":1,\"settings\":{\"garden.pests.at\":3},\"trying\":true}");
        assertTrue(me.packs.trying().isPresent(), "looked at again");
        me.packs.undo();
        assertEquals(3L, me.settings.own(AT));
    }

    @Test
    void goingBackWithADamagedBackupLeavesThePackOn() throws Exception {
        full();
        var plan = me.packs.plan(ok(code()));
        me.packs.tryOut(plan, plan.open(), null);
        String theirs = state();
        me.packs.compare(true);
        try (var files = Files.list(me.backups)) {
            Files.writeString(files.filter(f -> f.getFileName().toString().startsWith("before-")).findFirst().orElseThrow(), "{");
        }
        assertThrows(IllegalStateException.class, me.packs::undo);
        assertFalse(me.packs.comparing());
        assertEquals(theirs, state());
    }
}