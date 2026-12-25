package io.github.maltenn.skyblockultimate.core.studio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.core.hud.WidgetLayout;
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
            public void close() {
                closed++;
            }
        });
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, clipboard));
        root.resize(new Rect(0, 0, width, height));
        root.focus(page.first());
        root.render(new RecordingPainter());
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
        var sheet = new Rect(0, 0, 320, 180);
        for (var control : page.children()) {
            Rect b = control.bounds();
            assertTrue(b.x() >= 0 && b.y() >= 0 && b.right() <= sheet.right() && b.bottom() <= sheet.bottom(), control.label() + b);
        }
        var buttons = page.children().stream().filter(c -> c instanceof io.github.maltenn.skyblockultimate.core.ui.widget.Button)
                .map(c -> c.bounds()).toList();
        for (int i = 0; i < buttons.size(); i++) {
            for (int j = 0; j < i; j++) {
                Rect a = buttons.get(i), b = buttons.get(j);
                assertTrue(a.right() <= b.x() || b.right() <= a.x(), a + " " + b);
            }
        }
    }
}
