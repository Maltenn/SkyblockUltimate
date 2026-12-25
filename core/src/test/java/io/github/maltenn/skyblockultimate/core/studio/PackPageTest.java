package io.github.maltenn.skyblockultimate.core.studio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
import io.github.maltenn.skyblockultimate.core.pack.FeaturedPack;
import io.github.maltenn.skyblockultimate.core.pack.PackCode;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import java.util.ArrayList;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent.Rule;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.pack.PackHome;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The pack page as two players use it: only clicks, keys and the clipboard. */
class PackPageTest {
    @TempDir
    Path folder;
    private PackHome friend;
    private PackHome me;
    private final Clipboard.Memory clipboard = new Clipboard.Memory();
    private String saved = "";
    private int closed;
    private int browsed;
    private int tried;
    private PackPage page;
    private UiRoot root;

    @BeforeEach
    void homes() throws Exception {
        friend = new PackHome(Files.createDirectory(folder.resolve("friend")));
        me = new PackHome(Files.createDirectory(folder.resolve("me")));
        friend.settings.set(PackHome.PESTS, false);
        friend.settings.set(PackHome.AT, 6L);
        friend.custom.putRule(new Rule("Quiet", true, CustomContent.When.chatContains("a"), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), 0, true, Optional.empty()));
        friend.waypoints.replace("hub", List.of(new Waypoint("Bank", 1, 2, 3, -1)));
    }

    private void open(PackHome home, float width, float height) {
        page = new PackPage(home.packs, new Names(StudioPageTest.LISTED, id -> ""), new PackPage.Host() {
            @Override
            public String save(String code) {
                saved = code;
                return "Saved";
            }

            @Override
            public String look(String code) {
                return "Lite";
            }

            @Override
            public void browse() {
                browsed++;
            }

            @Override
            public void tried() {
                tried++;
            }

            @Override
            public void close() {
                closed++;
            }
        });
        root = new UiRoot(page, context());
        root.resize(new Rect(0, 0, width, height));
        root.focus(page.first());
        root.render(new RecordingPainter());
    }

    private UiContext context() {
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        return new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, clipboard);
    }

    private void click(String label) {
        var at = root.focusOrder().stream().filter(c -> c.label().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError(label)).bounds();
        var event = new PointerEvent(at.x() + 4, at.y() + 5, PointerEvent.LEFT, 0);
        root.pointerDown(event);
        root.pointerUp(event);
        root.render(new RecordingPainter());
    }

    @Test
    void copyLookAddUndo() {
        open(friend, 480, 270);
        click("Copy code");
        assertTrue(page.message().startsWith("Copied"), page.message());

        open(me, 480, 270);
        String before = me.all();
        click("Paste code");
        assertTrue(page.asking());
        assertEquals("Back", root.focused().label(), "Enter does not add it by accident");
        assertEquals(before, me.all());
        var facts = String.join("\n", page.facts());
        for (String shown : List.of("Turns off: Pests", "At: 4 to 6", "Rule: Quiet", "Hides: Almost all of your chat", "hub: Bank",
                "Settings: Changes 2. Your others stay")) assertTrue(facts.contains(shown), facts);

        root.key(new KeyEvent(Key.ESCAPE, 0));
        assertFalse(page.asking());
        assertEquals(before, me.all());

        click("Paste code");
        click("Rules");
        assertFalse(String.join("\n", page.facts()).contains("Quiet"));
        click("Add");
        assertEquals("Added. Undo last takes it back", page.message());
        assertEquals(6L, me.settings.get(PackHome.AT));
        assertEquals(0, me.custom.rules().size());
        click("Undo last");
        assertEquals(before, me.all());
        click("Close");
        assertEquals(1, closed);
    }

    /** Every waypoint of the player's that changes or goes is named, and no other. */
    @Test
    void namesWhatItTakes() {
        friend.waypoints.replace("hub", List.of(new Waypoint("Bank", 1, 2, 3, -1), new Waypoint("Run 1", 1, 2, 3, -1), new Waypoint("Run 2", 1, 2, 3, -1)));
        friend.hud.put(Id.of("island.hub"), Id.of("garden.pests"), WidgetLayout.of(Placement.screen(Anchor.TOP_LEFT, 1, 1)).withHidden(true));
        me.waypoints.replace("hub", List.of(new Waypoint("Bank", 9, 2, 3, -1), new Waypoint("Home", 9, 2, 3, -1), new Waypoint("Run 7", 9, 2, 3, -1)));
        open(me, 480, 270);
        page.paste(PackCode.write(friend.packs.make().pack()));
        root.render(new RecordingPainter());
        var facts = String.join("\n", page.facts());
        for (String shown : List.of("hub: Run 1, Run 2", "In place of yours: Bank", "Yours go: Run 7", "Hides: 1 card")) assertTrue(facts.contains(shown), facts);
        assertFalse(facts.contains("Home"), facts);
    }

    @Test
    void aFriendReadsYourTextSoYouDoToo() {
        friend.custom.putWidget(new CustomContent.CustomWidget("w", List.of(Template.parse("Meet Alex")), Optional.empty()));
        open(friend, 480, 270);
        assertTrue(String.join("\n", page.facts()).contains("Meet Alex"), page.facts()::toString);
    }

    /** Such a long setup zips small, but no friend's game would unpack it. */
    @Test
    void aPackNobodyCouldAddIsNotCopied() {
        var many = new ArrayList<Waypoint>();
        for (int i = 0; i < 5_001; i++) many.add(new Waypoint("p" + i, i, 70, 0, -1));
        friend.waypoints.replace("hub", many);
        open(friend, 480, 270);
        click("Copy code");
        assertEquals("This is too much for one pack. Leave a part out", page.message());
        click("Save file");
        assertEquals("", saved);
    }

    @Test
    void whatIsLeftOutIsNotCalledYours() {
        open(me, 480, 270);
        page.paste(io.github.maltenn.skyblockultimate.core.custom.CodeText.pack(PackCode.PREFIX, com.google.gson.JsonParser
                .parseString("{\"format\":1,\"settings\":{\"online.account.enabled\":true}}").getAsJsonObject()));
        assertEquals("Nothing in this pack can be added here", page.message());
    }

    @Test
    void saysWhatIsWrong() {
        open(me, 480, 270);
        clipboard.set("SBU-PACK1:cut");
        click("Paste code");
        assertFalse(page.asking());
        assertEquals("This code is damaged. Copy all of it", page.message());
    }

    @Test
    void theFileIsTheCode() {
        open(friend, 480, 270);
        click("Waypoints");
        click("Save file");
        page.paste(saved);
        assertTrue(page.message().startsWith("You have all of this"), page.message());
        assertFalse(String.join("\n", page.facts()).contains("Bank"));
    }

    @Test
    void fitsASmallWindow() {
        open(friend, 320, 180);
        fits();
        page.show(featured());
        root.render(new RecordingPainter());
        fits();
    }

    private void fits() {
        var sheet = new Rect(0, 0, 320, 180);
        for (var control : page.children()) {
            Rect b = control.bounds();
            assertTrue(b.x() >= 0 && b.y() >= 0 && b.right() <= sheet.right() && b.bottom() <= sheet.bottom(), control.label() + b);
        }
        var buttons = page.children().stream().filter(c -> c instanceof io.github.maltenn.skyblockultimate.core.ui.widget.Button
                        || c.label().equals("Exactly like theirs"))
                .map(c -> c.bounds()).toList();
        for (int i = 0; i < buttons.size(); i++) {
            for (int j = 0; j < i; j++) {
                Rect a = buttons.get(i), b = buttons.get(j);
                assertTrue(a.right() <= b.x() || b.right() <= a.x() || a.bottom() <= b.y() || b.bottom() <= a.y(), a + " " + b);
            }
        }
    }

    private FeaturedPack featured() {
        var read = (PackCode.Read.Ok) PackCode.read(PackCode.write(friend.packs.make().pack()));
        return new FeaturedPack("farming_day", "Farming day", "Somebody", "Farming", false, true, java.time.LocalDate.EPOCH,
                io.github.maltenn.skyblockultimate.core.data.VersionRange.ALL, read);
    }

    @Test
    void aFeaturedPackIsTriedExactlyAsItIs() {
        me.settings.set(PackHome.TITLE, true);
        open(me, 460, 260);
        click("Featured");
        assertEquals(1, browsed);
        page.show(featured());
        root.render(new RecordingPainter());
        assertTrue(page.label().startsWith("Farming day"));
        assertTrue(page.facts().stream().anyMatch(f -> f.contains("back to default")), page.facts()::toString);
        assertEquals(true, me.settings.own(PackHome.TITLE));
        click("Exactly like theirs");
        assertFalse(page.facts().stream().anyMatch(f -> f.contains("back to default")), page.facts()::toString);
        click("Rules");
        click("Exactly like theirs");
        click("Try it");
        assertEquals(1, tried);
        assertEquals("Farming day", me.packs.trying().orElseThrow().name());
        assertEquals(false, me.settings.own(PackHome.TITLE));
        // Left out before the switch was turned, and still.
        assertEquals(List.of(), me.custom.rules());
    }

    @Test
    void backFromAFeaturedPackLeadsToTheOthers() {
        open(me, 460, 260);
        page.show(featured());
        root.render(new RecordingPainter());
        click("Back");
        root.key(new KeyEvent(Key.ESCAPE, 0));
        assertEquals(2, browsed);
        assertFalse(me.packs.canUndo());
    }

    /** When not all came back the question is over: a second press must not undo an older pack. */
    @Test
    void goingBackOnceNeverUndoesAnOlderPack() {
        me.settings.set(PackHome.AT, 2L);
        me.custom.putRule(mine("Quiet", "my own"));
        var first = (PackCode.Read.Ok) PackCode.read(io.github.maltenn.skyblockultimate.core.custom.CodeText.pack(PackCode.PREFIX,
                com.google.gson.JsonParser.parseString("{\"format\":1,\"settings\":{\"garden.pests.at\":3}}").getAsJsonObject()));
        me.packs.add(me.packs.plan(first), java.util.EnumSet.allOf(io.github.maltenn.skyblockultimate.core.pack.Pack.Part.class));
        var plan = me.packs.plan(featured().content());
        me.packs.tryOut(plan, java.util.EnumSet.of(io.github.maltenn.skyblockultimate.core.pack.Pack.Part.RULES), featured());
        me.custom.removeRule("Quiet");
        for (int i = 0; me.custom.rules().size() < io.github.maltenn.skyblockultimate.core.custom.CustomContent.MAX_RULES; i++) {
            me.custom.putRule(mine("r" + i, "x"));
        }
        var said = new ArrayList<String>();
        var bar = new TryPage(me.packs, said::add);
        root = new UiRoot(bar, context());
        root.resize(new Rect(0, 0, 320, 180));
        root.render(new RecordingPainter());
        press(bar, "Go back");
        assertEquals(1, said.size(), bar.label());
        assertTrue(said.getFirst().startsWith("Not all of it came back"), said::toString);
        assertEquals(3L, me.settings.own(PackHome.AT));
    }

    private static Rule mine(String name, String text) {
        return new Rule(name, true, CustomContent.When.chatContains(text), Optional.empty(),
                Optional.of(io.github.maltenn.skyblockultimate.core.custom.Template.parse("Look")), Optional.empty(), Optional.empty(), 0);
    }

    private void press(TryPage bar, String button) {
        var b = bar.children().stream().filter(c -> c.label().equals(button)).findFirst().orElseThrow().bounds();
        var event = new PointerEvent(b.x() + 4, b.y() + 5, PointerEvent.LEFT, 0);
        root.pointerDown(event);
        root.pointerUp(event);
    }

    @Test
    void theBarHoldsKeepsAndGoesBack() {
        me.settings.set(PackHome.AT, 2L);
        var plan = me.packs.plan(featured().content());
        me.packs.tryOut(plan, plan.open(), featured());
        var said = new ArrayList<String>();
        var bar = new TryPage(me.packs, said::add);
        root = new UiRoot(bar, context());
        root.resize(new Rect(0, 0, 320, 180));
        root.render(new RecordingPainter());
        for (var child : bar.children()) {
            assertTrue(bar.sheet().contains(child.bounds().x(), child.bounds().y()) && child.bounds().right() <= bar.sheet().right(), child.label());
        }
        var hold = root.focusOrder().getFirst().bounds();
        var event = new PointerEvent(hold.x() + 4, hold.y() + 5, PointerEvent.LEFT, 0);
        root.pointerDown(event);
        assertEquals(2L, me.settings.own(PackHome.AT));
        assertTrue(bar.label().startsWith("Your own setup"));
        // Let go somewhere else.
        root.pointerUp(new PointerEvent(1, 1, PointerEvent.LEFT, 0));
        assertEquals(6L, me.settings.own(PackHome.AT));
        root.focus(bar.first());
        root.key(new KeyEvent(Key.ENTER, 0));
        assertEquals(2L, me.settings.own(PackHome.AT));
        root.key(new KeyEvent(Key.ENTER, 0));
        assertEquals(6L, me.settings.own(PackHome.AT));
        root.key(new KeyEvent(Key.ESCAPE, 0));
        assertTrue(said.getFirst().startsWith("Still trying Farming day"));
        assertTrue(me.packs.trying().isPresent());
        click("Go back");
        assertEquals("Everything is as before Farming day", said.getLast());
        assertEquals(2L, me.settings.own(PackHome.AT));
    }
}
