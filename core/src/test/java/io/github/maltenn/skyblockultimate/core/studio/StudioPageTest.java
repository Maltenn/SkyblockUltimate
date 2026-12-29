package io.github.maltenn.skyblockultimate.core.studio;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.custom.RuleSpec;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.hud.CardLook;
import io.github.maltenn.skyblockultimate.core.hud.CardSample;
import io.github.maltenn.skyblockultimate.core.text.ChatFilterRegistry;
import io.github.maltenn.skyblockultimate.core.trigger.TriggerRegistry;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.RecordingPainter;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.WithoutMouse;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.input.Key;
import io.github.maltenn.skyblockultimate.core.ui.input.KeyEvent;
import io.github.maltenn.skyblockultimate.core.ui.input.PointerEvent;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.Segmented;
import io.github.maltenn.skyblockultimate.core.ui.widget.TabRow;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The page as a player uses it: only clicks, keys and typed letters. */
class StudioPageTest {
    static final List<String> LISTED = List.of("v\tskyblock.purse\tLong\t", "v\tskyblock.bank\tString\t", "v\tskyblock.island\tString\t",
            "v\tcookie.seconds_left\tLong\teveryday.cookie", "v\tcombat.kuudra_build_piles_left\tInteger\tcombat.kuudra_build",
            "v\tcookie.active\tBoolean\teveryday.cookie", "v\thud.card\tElement\teveryday.cookie",
            "e\tauction.sold\titems.auctions\titem,coins", "e\tevent.started\t\tevent,name");

    @TempDir
    Path folder;

    private final ClientThread thread = new ClientThread();
    private final List<String> shown = new ArrayList<>();
    private final TreeSet<String> onHud = new TreeSet<>();
    private final StudioPage.Memory memory = new StudioPage.Memory();
    private final Clipboard.Memory clipboard = new Clipboard.Memory();
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private ValueRegistry values;
    private CustomContent content;
    private SimpleEventBus events;
    private TriggerRegistry triggers;
    private ChatFilterRegistry filters;
    private StudioPage page;
    private UiRoot root;
    private int demos;
    private int closed;

    private final Alerts alerts = new Alerts() {
        @Override
        public void title(String text, double seconds) {
            shown.add("title " + text);
        }

        @Override
        public void chat(String text) {
            shown.add("chat " + text);
        }

        @Override
        public void line(String text, double seconds) {
            shown.add("line " + text);
        }

        @Override
        public void toast(String title, String text, double seconds) {
            shown.add("toast " + text);
        }

        @Override
        public void sound(Sound sound) {
            shown.add("sound " + sound);
        }
    };

    private final StudioPage.Host host = new StudioPage.Host() {
        @Override
        public Size card(Element card, DrawList out) {
            return CardSample.record((Element.Box) card, Id.of("custom.preview"), CardLook.of(""), 0, Themes.blocky(Themes.MODERN),
                    new FixedWidthMeasurer(5, 9), out);
        }

        @Override
        public void pickSound(String rule, Supplier<String> spec, Consumer<String> save) {
            save.accept("ping");
        }

        @Override
        public void openHud() {
            shown.add("hud");
        }

        @Override
        public void demo(Runnable effect) {
            demos++;
            effect.run();
        }

        @Override
        public void play(SoundChoice choice) {
            shown.add("try " + choice.spec());
        }
    };

    @BeforeEach
    void start() {
        thread.bindToCurrentThread();
        values = new ValueRegistry(thread);
        values.publish(new ValueKey<>(Id.of("skyblock.purse"), Long.class)).set(1_500_000L);
        content = fresh();
        events = new SimpleEventBus(thread, (owner, during, error) -> fail(error));
        triggers = new TriggerRegistry(thread, (owner, during, error) -> fail(error));
        filters = new ChatFilterRegistry(thread, (owner, during, error) -> fail(error));
        content.start(events, triggers, widget -> {
            onHud.add(widget.id().value());
            return () -> onHud.remove(widget.id().value());
        }, filters);
    }

    private CustomContent fresh() {
        return new CustomContent(thread, values, alerts, (InstantSource) () -> now, (owner, during, error) -> fail(error),
                folder.resolve("custom.json"), Runnable::run, problem -> { });
    }

    private void open(Boolean rules) {
        open(rules, new Names(LISTED, id -> id.equals("combat.kuudra_build") ? "Kuudra build" : ""));
    }

    private void open(Boolean rules, Names names) {
        page = new StudioPage(content, values, names, host, memory, rules);
        page.closeButton().onClose(() -> closed++);
        var clock = new AnimationClock();
        clock.setReducedMotion(true);
        root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(5, 9), Themes.blocky(Themes.MODERN), clock, clipboard));
        root.resize(new Rect(0, 0, 480, 270));
        root.focus(page.first());
        draw();
    }

    private String draw() {
        var painter = new RecordingPainter();
        page.repaint();
        root.render(painter);
        return String.join("\n", painter.calls);
    }

    private void click(Rect at) {
        var event = new PointerEvent(at.x() + Math.min(5, at.width() / 2), at.y() + Math.min(5, at.height() / 2), PointerEvent.LEFT, 0);
        root.pointerDown(event);
        root.pointerUp(event);
        draw();
    }

    private void click(Component c) {
        assertNotNull(c);
        root.focus(c);
        draw();
        click(c.bounds());
    }

    private void click(String button) {
        click(root.focusOrder().stream().filter(c -> c.label().equals(button)).findFirst().orElseThrow(() -> new AssertionError(button)));
    }

    /** The {@code index}th part of a strip. */
    private void choose(String id, int index) {
        var strip = (Segmented) page.control(id);
        click(strip);
        click(strip.segment(index));
    }

    private void key(Key key) {
        root.key(new KeyEvent(key, 0));
        draw();
    }

    private void type(String text) {
        text.codePoints().forEach(root::typed);
        draw();
    }

    private String json() {
        content.flush();
        return content.toJson();
    }

    @Test
    void nothingYetOffersTheExamplesAndOneMakesAWidgetThatStandsInTheHud() {
        open(false);
        assertTrue(page.choosing());
        assertTrue(draw().contains("New widget"));
        assertTrue(page.starts().row(1).width() > 200);
        click(page.starts().row(1));
        assertEquals("Purse and bank", content.widgets().getFirst().title());
        assertEquals(List.of("custom.purse_and_bank"), List.copyOf(onHud));
        assertEquals("", page.message());
        assertEquals(List.of("Purse: 1.5M", "Bank: 20.5M"), page.preview().lines());
        assertEquals(List.of("Bank"), page.preview().made(), "only what has no value now is an example");
        assertTrue(draw().contains("Example values: Bank"));
    }

    @Test
    void aWidgetIsBuiltWithoutABrace() {
        open(false);
        key(Key.ENTER);
        assertEquals("line0", focusedId());
        assertEquals("Write a line or insert a value", page.message());
        click(page.control("valueline0"));
        assertTrue(page.picking());
        type("purse");
        assertEquals("skyblock.purse", page.picker().chosen().id());
        assertTrue(draw().contains("1.5M"), "what it is now stands beside it");
        key(Key.ENTER);
        assertFalse(page.picking());
        assertEquals("Purse: {skyblock.purse:short}", content.widgets().getFirst().lines().getFirst().source());
        assertFalse(draw().contains("{"), "no braces on the page");
        type(" coins");
        key(Key.ENTER);
        type("second");
        key(Key.TAB);
        assertEquals(List.of("Purse: {skyblock.purse:short} coins", "second"),
                content.widgets().getFirst().lines().stream().map(Template::source).toList());
        assertEquals(List.of("custom.my_widget"), List.copyOf(onHud));
    }

    @Test
    void aRenamedWidgetKeepsItsPlaceAndItsId() {
        content.putWidget(widget("one", "a"));
        content.putWidget(widget("two", "b"));
        open(false);
        click(page.control("name"));
        key(Key.END);
        type(" first");
        key(Key.TAB);
        assertEquals(List.of("one", "two"), content.widgets().stream().map(CustomContent.CustomWidget::id).toList());
        assertEquals("one first", content.widgets().getFirst().title());
        assertEquals("custom.one", content.widgets().getFirst().hudId().value());
    }

    @Test
    void aRuleIsBuiltByClicksAndRunsAndTryingItChangesNothing() {
        open(true);
        click(page.starts().row(0));
        assertEquals("chat", focusedId());
        type("RARE DROP");
        click(page.control("texttitle"));
        assertEquals("Pick something for it to do", page.message());
        click(page.control("valuetexttitle"));
        key(Key.ENTER);
        assertEquals("", page.message());
        assertEquals("{message}", content.rules().getFirst().title().orElseThrow().source());
        click(page.control("sound"));
        String before = json();
        click("Try it");
        assertEquals(List.of("title RARE DROP", "try ping"), shown);
        assertEquals(1, demos);
        assertEquals(before, json());
        shown.clear();
        events.post(new ChatReceived("RARE DROP! Ink Wand"));
        assertEquals(List.of("title RARE DROP! Ink Wand", "sound PING"), shown);
    }

    @Test
    void hidingIsOnlyThereForChatAndTryingItOnlySaysSo() {
        content.putRule(RuleSpec.parse("joins", "chat \" joined\" do hide"));
        open(true);
        assertNotNull(page.control("hide"));
        click("Try it");
        assertEquals("The line would be hidden", page.message());
        assertEquals(0, demos);
        assertEquals(List.of(), shown);
        choose("when", 1);
        assertFalse(draw().contains("Chat line"), "an event has no line to hide");
        assertEquals("Pick the event", page.message());
        assertEquals("chat contains \" joined\"", content.rules().getFirst().describe().split("when ")[1].split(",")[0], "what cannot be saved waits");
        assertTrue(page.list().valueText().contains("Not saved"));
        click(page.control("event"));
        type("sold");
        key(Key.ENTER);
        assertEquals("Pick something for it to do", page.message());
        click(page.control("texttoast"));
        click(page.control("valuetexttoast"));
        key(Key.DOWN);
        key(Key.ENTER);
        assertEquals("trigger auction.sold", content.rules().getFirst().when().trigger().map(t -> "trigger " + t).orElseThrow());
        assertEquals("{coins:short}", content.rules().getFirst().toast().orElseThrow().source());
        assertFalse(content.rules().getFirst().hide());
        click(page.control("texttitle"));
        clipboard.set("{message}");
        root.key(new KeyEvent(Key.V, 2));
        assertEquals("\"Message\" may be empty here", page.message(), "a chat rule has it, this event not");
    }

    @Test
    void aSimpleConditionIsPickedAndAnyOtherStaysAsWritten() {
        content.putWidget(widget("one", "a"));
        open(false);
        choose("only", 1);
        assertEquals("Pick a value to compare", page.message());
        click(page.control("compare"));
        type("purse");
        key(Key.ENTER);
        assertEquals("to", focusedId());
        type("2m");
        key(Key.TAB);
        assertEquals("skyblock.purse > 2000000", content.widgets().getFirst().showIf().orElseThrow().source());
        assertTrue(draw().contains("Hidden right now"));
        choose("only", 0);
        assertTrue(content.widgets().getFirst().showIf().isEmpty());

        String odd = "skyblock.purse  >  5 and  not cookie.active";
        content.putWidget(content.widgets().getFirst().withShowIf(Optional.of(
                io.github.maltenn.skyblockultimate.core.custom.Expression.parse(odd))));
        open(false);
        assertEquals(odd, ((TextField) page.control("raw")).state().text());
        click(page.control("name"));
        type("x");
        key(Key.TAB);
        assertEquals(odd, content.widgets().getFirst().showIf().orElseThrow().source());
    }

    @Test
    void twoComparisonsNeedNoTyping() {
        content.putWidget(widget("one", "a").withShowIf(Optional.of(
                io.github.maltenn.skyblockultimate.core.custom.Expression.parse("skyblock.purse > 5"))));
        open(false);
        click(page.control("another"));
        assertEquals("compare1", focusedId());
        assertEquals("Pick a value to compare", page.message());
        key(Key.ENTER);
        type("purse");
        key(Key.ENTER);
        assertEquals("to1", focusedId());
        type("2m");
        key(Key.TAB);
        click(page.control("op1"));
        key(Key.DOWN);
        key(Key.DOWN);
        key(Key.ENTER);
        assertEquals("skyblock.purse > 5 and skyblock.purse < 2000000", content.widgets().getFirst().showIf().orElseThrow().source());
        choose("join", 1);
        assertEquals("skyblock.purse > 5 or skyblock.purse < 2000000", content.widgets().getFirst().showIf().orElseThrow().source());

        open(false);
        assertNull(page.control("raw"));
        click(page.control("drop0"));
        assertEquals("skyblock.purse < 2000000", content.widgets().getFirst().showIf().orElseThrow().source());
        assertNull(page.control("join"));
    }

    @Test
    void lookingAroundWritesNothingAndAnEditOnlyItsOwnField() throws Exception {
        String file = """
                {
                 "note": "mine", "widgets": [
                  {"id":"a","lines":["{skyblock.purse:short}  {{} x","{nobody.knows}"],"showIf":"skyblock.purse>1","color":7},
                  {"id":"Bad Id","lines":["x"]}],
                 "rules": [ {"name":"r","chatMatches":"^(?<who>\\\\w+) (.*)$","title":"{who} {2}","cooldown":3,"mood":"good"},
                  {"name":"e","trigger":"auction.sold","sound_choice":"game:minecraft:block.bell.use 0.5 1","enabled":false},
                  {"name":"from later","does":"what"} ]
                }""";
        Files.writeString(folder.resolve("custom.json"), file);
        content = fresh();
        content.load();
        assertEquals(2, content.unreadable());
        open(false);
        assertTrue(draw().contains("2 not readable, kept in custom.json"));
        for (int tab = 0; tab < 2; tab++) {
            for (int row = 0; row < page.list().at() + 2 && row < (tab == 0 ? 1 : 2); row++) {
                click(page.list().row(row));
                for (var c : List.copyOf(root.focusOrder())) if (c instanceof TextField) click(c);
                for (int i = 0; i < 40; i++) key(Key.TAB);
            }
            click("New");
            key(Key.ESCAPE);
            if (tab == 0) click(((TabRow) page.children().getFirst()).tab(1));
        }
        assertTrue(page.rules());
        page.commit();
        content.flush();
        assertEquals(file, Files.readString(folder.resolve("custom.json")), "not one byte");

        click(page.list().row(0));
        click(page.control("wait"));
        key(Key.END);
        type("0");
        key(Key.TAB);
        content.flush();
        String after = Files.readString(folder.resolve("custom.json"));
        for (String kept : List.of("\"note\"", "\"color\"", "Bad Id", "\"mood\"", "from later", "nobody.knows", "skyblock.purse>1",
                "game:minecraft:block.bell.use 0.5 1")) {
            assertTrue(after.contains(kept), kept + " in " + after);
        }
        assertEquals(30, content.rules().getFirst().cooldownSeconds());
    }

    @Test
    void whatCannotBeSavedWaitsAndIsThereWhenThePageOpensAgain() {
        content.putWidget(widget("one", "a"));
        content.putWidget(widget("two", "b"));
        open(false);
        click(page.control("line0"));
        key(Key.END);
        key(Key.BACKSPACE);
        click(page.list().row(1));
        assertEquals("a", content.widgets().getFirst().lines().getFirst().source());
        open(null);
        click(page.list().row(0));
        assertEquals("Write a line or insert a value", page.message());
        click(page.control("line0"));
        type("c");
        key(Key.TAB);
        assertEquals("", page.message());
        assertEquals("c", content.widgets().getFirst().lines().getFirst().source());
    }

    @Test
    void deletingAsksOnceAndEndsAtTheExamples() {
        content.putWidget(widget("one", "a"));
        open(false);
        click("Delete");
        assertEquals(1, content.widgets().size());
        click("Sure?");
        assertEquals(0, content.widgets().size());
        assertTrue(page.choosing());
        key(Key.ESCAPE);
        click("Close");
        assertEquals(1, closed);
    }

    @Test
    void theKeyboardReachesEverythingAndTheNarratorKnowsWhereItIs() {
        content.putRule(RuleSpec.parse("drop", "chat \"RARE\" do title \"{message}\""));
        open(true);
        var seen = new TreeSet<String>();
        for (int i = 0; i < 60; i++) {
            key(Key.TAB);
            seen.add(focusedId());
            assertFalse(page.label().isBlank());
            Rect at = root.focused().bounds();
            assertTrue(at.y() >= 0 && at.bottom() <= 270, "in view: " + root.focused().label() + " " + at);
        }
        assertTrue(seen.containsAll(List.of("name", "on", "when", "chat", "only", "texttitle", "valuetexttitle", "sound", "hide", "wait")), seen.toString());
        root.focus(page.control("wait"));
        assertTrue(page.label().startsWith("Rules, drop, Wait, Seconds between two runs, 0"), page.label());
        root.focus(page.control("texttitle"));
        assertTrue(page.label().contains("Big message"), page.label());
        assertTrue(page.label().contains("The whole line"), page.label());
        assertFalse(page.label().contains("{"), page.label());
        key(Key.DOWN);
        assertEquals("textline", focusedId());
    }

    @Test
    void theMostThereCanBeStaysQuickAndSaysWhenItIsFull() {
        for (int i = 0; i < CustomContent.MAX_WIDGETS; i++) content.putWidget(widget("w" + i, "{skyblock.purse}"));
        for (int i = 0; i < CustomContent.MAX_RULES; i++) content.putRule(RuleSpec.parse("r" + i, "chat x" + i + " do title x"));
        var lines = new ArrayList<>(LISTED);
        for (int i = 0; i < 3_600; i++) lines.add("v\tgroup" + i % 120 + ".value_" + i + "\tLong\t");
        open(false, new Names(lines, id -> ""));
        click("New");
        assertEquals("100 is the most. Delete one first", page.message());
        assertTrue(page.list().liveRows() < 30);
        click(page.control("line0"));
        long from = System.nanoTime();
        click(page.control("valueline0"));
        for (char c : "value 35".toCharArray()) type(String.valueOf(c));
        for (int i = 0; i < 200; i++) key(Key.DOWN);
        long took = (System.nanoTime() - from) / 1_000_000;
        assertTrue(took < 3_000, "209 inputs with a drawing after each took " + took + " ms");
        open(true);
        for (int i = 0; i < 250; i++) key(Key.DOWN);
        assertEquals(199, page.list().at());
    }

    @Test
    void everyExampleOpensAndIsNotEmpty() {
        for (var example : Examples.WIDGETS) {
            open(false, new Names(List.of(), id -> ""));
            if (!page.choosing()) click("New");
            click(page.starts().row(Examples.WIDGETS.indexOf(example) + 1));
            assertEquals("", page.message(), example.title());
        }
        assertEquals(8, content.widgets().size());
        content.widgets().forEach(w -> content.removeWidget(w.id()));
        for (var example : Examples.RULES) {
            open(true);
            if (!page.choosing()) click("New");
            click(page.starts().row(Examples.RULES.indexOf(example) + 1));
            assertEquals("", page.message(), example.rule().name());
        }
        assertEquals(8, content.rules().size());
    }

    private void load(String json) throws Exception {
        Files.writeString(folder.resolve("custom.json"), json);
        content = fresh();
        content.load();
    }

    /** What the file holds, as the next start of the game reads it. */
    private CustomContent again() {
        content.flush();
        var next = fresh();
        next.load();
        return next;
    }

    @Test
    void oddButValidEntriesAreNeverInTheWayAndNeverRewritten() throws Exception {
        String file = """
                {"widgets":[{"id":"a","name":" Coins ","lines":["x"]},{"id":"b","name":"Coins","lines":["y",""]},{"id":"c","name":"coins","lines":["z"]}],
                 "rules":[{"name":"p","chatMatches":"","title":"t"},{"name":"p ","chatContains":" x","title":""},
                  {"name":"q","chatContains":"x","replace":"","cooldown":7}]}""";
        load(file);
        for (boolean rules : new boolean[] {false, true}) {
            open(rules);
            for (int row = 0; row < 3; row++) {
                click(page.list().row(row));
                assertEquals("", page.message(), "row " + row);
                assertFalse(draw().contains("Not saved"));
            }
            page.commit();
        }
        content.flush();
        assertEquals(file, Files.readString(folder.resolve("custom.json")));

        // And another field of each can be changed.
        for (int row = 0; row < 3; row++) {
            open(true);
            click(page.list().row(row));
            click(page.control("wait"));
            key(Key.END);
            type("1");
            key(Key.TAB);
            assertEquals("", page.message());
        }
        open(false);
        click(page.list().row(1));
        click(page.control("line0"));
        key(Key.END);
        type("!");
        key(Key.TAB);
        var next = again();
        assertEquals(List.of(1, 1, 71), next.rules().stream().map(CustomContent.Rule::cooldownSeconds).toList());
        assertEquals(List.of("p", "p ", "q"), next.rules().stream().map(CustomContent.Rule::name).toList());
        assertEquals("", next.rules().get(1).title().orElseThrow().source());
        assertEquals("", next.rules().get(2).replace().orElseThrow().source());
        assertEquals("y!", next.widgets().get(1).lines().getFirst().source());
        assertEquals(" Coins ", next.widgets().getFirst().title());
    }

    @Test
    void aTextThatGrewTooLongWithItsValuesWaitsInsteadOfFailing() {
        content.putRule(RuleSpec.parse("r", "chat x do title \"" + "t".repeat(470) + "\""));
        open(true);
        click(page.control("texttitle"));
        key(Key.END);
        clipboard.set("{skyblock.purse:short}{skyblock.purse:short}");
        root.key(new KeyEvent(Key.V, io.github.maltenn.skyblockultimate.core.ui.input.Modifiers.CTRL));
        key(Key.TAB);
        assertEquals("A text is too long", page.message());
        assertEquals(470, content.rules().getFirst().title().orElseThrow().source().length());
        open(true);
        assertEquals("A text is too long", page.message(), "it waits");
    }

    @Test
    void alwaysAndBackKeepsTheCondition() {
        String odd = "skyblock.purse > 5 and not cookie.active";
        content.putWidget(widget("one", "a").withShowIf(Optional.of(io.github.maltenn.skyblockultimate.core.custom.Expression.parse(odd))));
        content.putRule(RuleSpec.parse("r", "chat x if " + odd + " do title y"));
        for (boolean rules : new boolean[] {false, true}) {
            open(rules);
            choose("only", 0);
            choose("only", 1);
            assertEquals(odd, ((TextField) page.control("raw")).state().text());
        }
        assertEquals(odd, content.widgets().getFirst().showIf().orElseThrow().source());
        assertEquals(odd, content.rules().getFirst().condition().orElseThrow().source());
    }

    @Test
    void aCardAsksForItsTitlePictureAndTime() {
        content.putRule(RuleSpec.parse("r", "chat x do chat y"));
        open(true);
        for (String only : List.of("textheading", "icon", "stays")) assertNull(page.control(only), only);
        click(page.control("texttoast"));
        type("Got it");
        assertEquals("Got it", ((TextField) page.control("texttoast")).state().text(), "the new rows do not take the keys");
        click(page.control("textheading"));
        type("Mine");
        click(page.control("icon"));
        type("two words");
        page.commit();
        assertEquals("The picture is one item id, such as hopper", page.message());
        key(Key.END);
        for (int i = 0; i < 9; i++) key(Key.BACKSPACE);
        type("hopper");
        click(page.control("stays"));
        type("40");
        page.commit();
        assertEquals("Stays is 1 to 30 seconds", page.message());
        key(Key.END);
        key(Key.BACKSPACE);
        key(Key.BACKSPACE);
        type("9");
        key(Key.TAB);
        assertEquals("r: when chat contains \"x\", chat \"y\", toast \"Got it\", heading \"Mine\", icon hopper, for 9 s",
                content.rules().getFirst().describe());
    }

    @Test
    void whatIsWrongInAHiddenFieldDoesNotStopSaving() {
        var draft = new RuleDraft(RuleSpec.parse("r", "chat x do chat y"));
        draft.texts.put("toast", "Got it");
        draft.icon = "two words";
        draft.stays = "40";
        assertEquals("Stays is 1 to 30 seconds", draft.problem(List.of()));
        draft.texts.put("toast", "");
        assertEquals("", draft.problem(List.of()));
        assertFalse(draft.changed());
        assertEquals("r: when chat contains \"x\", chat \"y\"", draft.build().describe());
        draft.texts.put("toast", "Again");
        assertEquals("Stays is 1 to 30 seconds", draft.problem(List.of()), "typed text is still there");
    }

    @Test
    void aWaitingEditStaysWhenACommandChangesAnotherField() {
        content.putRule(RuleSpec.parse("r", "chat x do title y"));
        content.putWidget(widget("one", "a"));
        open(true);
        click(page.control("texttitle"));
        key(Key.END);
        type(" more");
        click(page.control("wait"));
        key(Key.END);
        key(Key.BACKSPACE);
        type("x");
        page.commit();
        assertTrue(page.message().startsWith("Wait is"));
        open(false);
        click(page.control("line0"));
        key(Key.END);
        key(Key.BACKSPACE);
        page.commit();

        content.setRuleEnabled("r", false);
        content.putWidget(content.widgets().getFirst().withShowIf(Optional.of(
                io.github.maltenn.skyblockultimate.core.custom.Expression.parse("skyblock.purse > 1"))));
        open(true);
        assertTrue(page.message().startsWith("Wait is"), "the edit is still there");
        click(page.control("wait"));
        key(Key.END);
        key(Key.BACKSPACE);
        type("5");
        key(Key.TAB);
        var rule = content.rules().getFirst();
        assertEquals("r (off): when chat contains \"x\", title \"y more\"", rule.describe());
        assertEquals(5, rule.cooldownSeconds());
        open(false);
        click(page.control("line0"));
        type("b");
        key(Key.TAB);
        assertEquals("b", content.widgets().getFirst().lines().getFirst().source());
        assertEquals("skyblock.purse > 1", content.widgets().getFirst().showIf().orElseThrow().source());
    }

    @Test
    void somebodyElseChangesRenamesOrRemovesTheOpenEntry() {
        for (String name : List.of("a", "b", "c")) content.putRule(RuleSpec.parse(name, "chat x do title y"));
        open(true);
        click(page.control("texttitle"));
        key(Key.END);
        type("!");
        content.putRule(RuleSpec.parse("a", "chat other do title y cooldown 9"));
        page.commit();
        assertEquals("a: when chat contains \"other\", title \"y!\"", content.rules().getFirst().describe());
        assertEquals(9, content.rules().getFirst().cooldownSeconds());

        content.removeRule("a");
        page.tick();
        assertEquals(List.of("b", "c"), content.rules().stream().map(CustomContent.Rule::name).toList());
        assertTrue(page.label().startsWith("Rules, b"), page.label());

        // The list still shows what is gone when this is clicked.
        content.removeRule("b");
        click(page.list().row(1));
        assertTrue(page.label().startsWith("Rules, c"), page.label());

        content.putRule("c", RuleSpec.parse("d", "chat x do title y"));
        click("Delete");
        assertEquals(1, content.rules().size());
        content.removeRule("d");
        page.tick();
        assertTrue(page.choosing());
    }

    @Test
    void deletingTakesTheChosenEntryOnly() throws Exception {
        load("""
                {"rules":[{"name":"a","chatContains":"x","title":"t"},{"name":"later","new":1},{"name":"b","chatContains":"x","title":"t","mood":2}]}""");
        open(true);
        click("Delete");
        click(page.control("wait"));
        page.commit();
        assertEquals(2, content.rules().size(), "leaving it is no yes");
        open(true);
        click("Delete");
        click("Sure?");
        assertEquals("[{\"name\":\"later\",\"new\":1},{\"name\":\"b\",\"chatContains\":\"x\",\"title\":\"t\",\"mood\":2}]",
                com.google.gson.JsonParser.parseString(json()).getAsJsonObject().get("rules").toString());
    }

    @Test
    void anExistingNameIsRefusedAndBothEntriesStay() {
        content.putRule(RuleSpec.parse("a", "chat one do title y"));
        content.putRule(RuleSpec.parse("b", "chat two do title y"));
        open(true);
        click(page.control("name"));
        key(Key.END);
        key(Key.BACKSPACE);
        type("b");
        key(Key.TAB);
        assertEquals("Another rule has that name", page.message());
        assertEquals(List.of("one", "two"), again().rules().stream().map(r -> r.when().chatContains().orElseThrow()).toList());
    }

    @Test
    void theGameQuitsWhileAFieldIsBeingTyped() {
        content.putRule(RuleSpec.parse("r", "chat x do title y"));
        open(true);
        click(page.control("texttitle"));
        key(Key.END);
        type(" now");
        // What the screen does first when the game stops, and again when it is closed after that.
        page.commit();
        content.flush();
        page.commit();
        var next = fresh();
        next.load();
        assertEquals("y now", next.rules().getFirst().title().orElseThrow().source());
    }

    /** Every example, and what the form has no control for: one field is changed, the rest stays to the letter. */
    @Test
    void anotherFieldComesOutAsItWas() throws Exception {
        for (var example : Examples.WIDGETS) content.putWidget(example);
        for (var example : Examples.RULES) content.putRule(example.rule());
        var examples = com.google.gson.JsonParser.parseString(json()).getAsJsonObject();
        var more = com.google.gson.JsonParser.parseString("""
                {"widgets":[{"id":"hard","name":"Hard one","lines":["{ skyblock.purse : SHORT } {{}x} }"," \t two  spaces ","{nobody.knows:time}","\uDB80\uDC00 icon"],
                  "showIf":"(skyblock.purse>1_000 or not cookie.active)  and x contains \\"a \\\\\\"b\\\\\\"\\""}],
                 "rules":[{"name":"all","enabled":false,"chatMatches":"^(?<who>\\\\w+)\\\\s{2}(.*)$","if":"who != \\"\\" and 1 == 1","title":"{who} {{} {2}",
                  "chat":" a ","bar":"{message:upper}","toast":"","replace":"{who}: {2}","sound":"bell","sound_choice":"bell 0.25 1.5","cooldown":86400,"later":[1,null]},
                 {"name":"x is not y","trigger":"nobody.fires","if":"cookie.active != true","sound":"RARE"}]}""").getAsJsonObject();
        for (String list : List.of("widgets", "rules")) examples.getAsJsonArray(list).addAll(more.getAsJsonArray(list));
        load(examples.toString());
        assertEquals(0, content.unreadable());
        int widgets = content.widgets().size();
        int rules = content.rules().size();
        for (int i = 0; i < widgets; i++) {
            open(false);
            key(Key.HOME);
            for (int down = 0; down < i; down++) key(Key.DOWN);
            click(page.control("name"));
            key(Key.END);
            type("+");
            key(Key.TAB);
            assertEquals("", page.message());
            var entry = examples.getAsJsonArray("widgets").get(i).getAsJsonObject();
            entry.addProperty("name", entry.get("name").getAsString() + "+");
        }
        for (int i = 0; i < rules; i++) {
            open(true);
            key(Key.HOME);
            for (int down = 0; down < i; down++) key(Key.DOWN);
            click(page.control("name"));
            key(Key.END);
            type("+");
            key(Key.TAB);
            var entry = examples.getAsJsonArray("rules").get(i).getAsJsonObject();
            entry.addProperty("name", entry.get("name").getAsString() + "+");
        }
        content.flush();
        assertEquals(examples, com.google.gson.JsonParser.parseString(Files.readString(folder.resolve("custom.json"))));
        // Every line of the hard one edited at its end: only that end is new.
        open(false);
        key(Key.END);
        for (int line : new int[] {0, 2, 3}) {
            click(page.control("line" + line));
            key(Key.END);
            type("!");
            key(Key.TAB);
        }
        assertEquals(List.of("{ skyblock.purse : SHORT } {{}x} }!", " \t two  spaces ", "{nobody.knows:time}!", "\uDB80\uDC00 icon!"),
                again().widgets().getLast().lines().stream().map(Template::source).toList());
    }

    @Test
    void aTextThatGrowsTooLongWithItsValuesIsSaidAndKept() {
        content.putRule(RuleSpec.parse("drop", "chat \"RARE\" do title \"x\""));
        open(true);
        click(page.control("texttitle"));
        type("y".repeat(490));
        clipboard.set("{skyblock.purse:short}");
        root.key(new KeyEvent(Key.V, 2));
        assertEquals("A text is too long", page.message());
        click("Try it");
        key(Key.TAB);
        page.commit();
        assertEquals("x", content.rules().getFirst().title().orElseThrow().source());
        assertTrue(page.list().valueText().contains("Not saved"));
    }

    @Test
    void threeDotsInBracesAreText() {
        content.putWidget(widget("one", "a"));
        content.putWidget(widget("two", "{.} {_}"));
        open(false);
        click(page.control("line0"));
        key(Key.END);
        type(" {...}");
        key(Key.TAB);
        assertEquals("a {{}...}", content.widgets().getFirst().lines().getFirst().source());
        click(page.list().row(1));
        assertTrue(draw().contains(" . "), "a name without a word shows as it is");
    }

    @Test
    void aPatternThatCouldFreezeTheGameIsNotSaved() {
        content.putRule(RuleSpec.parse("drop", "matches \"^RARE (.+)$\" do title x"));
        open(true);
        var field = (TextField) page.control("pattern");
        long from = System.nanoTime();
        for (String slow : List.of("(.*)(.*)(.*)(.*)(.*)(.*)x$", "((a*)*)*b", "(\\w*)*\\1Q")) {
            field.setText(slow);
            draw();
            assertTrue(page.message().startsWith("This pattern is too slow"), slow + ": " + page.message());
            page.commit();
        }
        assertTrue((System.nanoTime() - from) / 1_000_000 < 3_000);
        assertEquals("^RARE (.+)$", content.rules().getFirst().when().chatMatches().orElseThrow().pattern());
        for (String fine : List.of(".*foo.*bar.*", "^.*?(\\d+).*?(\\d+).*?(\\d+).*end$", "(\\w+\\s?)*$", "(\\w+) (\\w+) (\\w+).*sold.*coins", ".*a.*b")) {
            field.setText(fine);
            assertEquals("", page.message(), fine);
        }
    }

    @Test
    void onlyWhatAConditionCanNameIsOfferedToCompare() {
        content.putRule(RuleSpec.parse("drop", "matches \"^(?<who>\\w+) found (\\w+)\" do title x"));
        open(true);
        choose("only", 1);
        click(page.control("compare"));
        type("part");
        assertNull(page.picker().chosen(), "1 is the number in a condition");
        key(Key.ESCAPE);
        type("who");
        key(Key.ENTER);
        type("Alex");
        key(Key.TAB);
        assertEquals("who == \"Alex\"", content.rules().getFirst().condition().orElseThrow().source());
        click(page.control("valuetexttitle"));
        type("part");
        assertEquals("2", page.picker().chosen().id());
    }

    @Test
    void aTimeIsComparedAsItIsShownAndTakingTheSameValueKeepsIt() {
        content.putWidget(widget("one", "a"));
        open(false);
        choose("only", 1);
        click(page.control("compare"));
        type("cookie");
        while (!page.picker().chosen().id().equals("cookie.seconds_left")) key(Key.DOWN);
        key(Key.ENTER);
        type("5m");
        key(Key.TAB);
        assertEquals("cookie.seconds_left > 300", content.widgets().getFirst().showIf().orElseThrow().source());
        click(page.control("compare"));
        key(Key.ENTER);
        assertEquals("cookie.seconds_left > 300", content.widgets().getFirst().showIf().orElseThrow().source());
        assertEquals("", page.message());
    }

    @Test
    void theKeysStillSearchAfterAClickBesideEverything() {
        content.putWidget(widget("one", "a"));
        open(false);
        click(page.control("valueline0"));
        root.focus(null);
        type("purse");
        assertEquals("skyblock.purse", page.picker().chosen().id());
        root.focus(null);
        key(Key.ENTER);
        assertFalse(page.picking());
    }

    @Test
    void aRowDoesNotMoveAwayBetweenPressAndRelease() {
        content.putRule(RuleSpec.parse("drop", "chat \"RARE\" do title x"));
        open(true);
        root.resize(new Rect(0, 0, 480, 268));
        draw();
        float cut = page.control("name").parent().bounds().bottom();
        Rect at = page.control("valuetextchat").bounds();
        assertTrue(at.y() < cut - 1 && at.bottom() > cut, at + " is cut at " + cut);
        var event = new PointerEvent(at.centerX(), cut - 1, PointerEvent.LEFT, 0);
        root.pointerDown(event);
        draw();
        root.pointerUp(event);
        assertTrue(page.picking());
    }

    @Test
    void theControlsStayInSmallWindows() {
        content.putWidget(widget("one", "a"));
        content.putWidget(widget("two", "b"));
        open(false);
        choose("only", 1);
        click(page.control("compare"));
        type("purse");
        key(Key.ENTER);
        type("5");
        key(Key.TAB);
        click(page.control("add"));
        for (float width : new float[] {480, 427, 320}) {
            root.resize(new Rect(0, 0, width, 240));
            draw();
            Rect form = page.control("name").parent().bounds();
            for (String id : List.of("name", "line0", "valueline0", "remove0", "only", "compare", "op", "to")) {
                Rect at = page.control(id).bounds();
                assertTrue(at.x() >= form.x() && at.right() <= form.right() && at.width() >= (id.startsWith("remove") ? 14 : 25), width + " " + id + " " + at + " in " + form);
            }
            if (width > 400) assertTrue(page.control("compare").bounds().width() >= 48, width + " " + page.control("compare").bounds());
        }
    }

    @Test
    void aWindowTooSmallForThePageDoesNotBreakIt() {
        content.putWidget(widget("one", "a"));
        open(false);
        root.resize(new Rect(0, 0, 120, 60));
        draw();
        root.resize(new Rect(0, 0, 480, 270));
        click(page.control("valueline0"));
        root.resize(new Rect(0, 0, 90, 30));
        draw();
        root.resize(new Rect(0, 0, 480, 270));
        assertTrue(page.picking());
        key(Key.ESCAPE);
        assertEquals("line0", focusedId());
    }

    private String focusedId() {
        for (String id : List.of("name", "on", "when", "chat", "pattern", "event", "only", "compare", "op", "to", "yes", "compare1", "to1", "raw", "texttitle", "valuetexttitle",
                "textline", "texttoast", "textchat", "sound", "hide", "wait", "line0", "line1", "add")) {
            if (page.control(id) != null && page.control(id) == root.focused()) return id;
        }
        return root.focused() == null ? "none" : root.focused().label();
    }

    private static CustomContent.CustomWidget widget(String id, String line) {
        return new CustomContent.CustomWidget(id, List.of(Template.parse(line)), Optional.empty());
    }


    private String code(CustomContent.Rule rule) {
        return io.github.maltenn.skyblockultimate.core.custom.ShareCode.of(rule);
    }

    @Test
    void aWidgetIsCopiedAndAddedBesideTheOldOne() throws Exception {
        content.putWidget(new CustomContent.CustomWidget("purse", List.of(Template.parse("Purse: {skyblock.purse:short}"), Template.parse("Bank: {skyblock.bank}")),
                Optional.empty(), Optional.of("My purse")));
        open(false);
        String before = json();
        click("Copy code");
        assertTrue(clipboard.get().startsWith("SBU-WIDGET1:"));
        assertEquals("Copied. Send it to a friend", page.message());
        click("New");
        click("Paste code");
        assertTrue(page.sharing());
        String shown = draw();
        for (String text : List.of("Add widget \"My purse\"?", "Purse: 1.5M", "Example values: Bank", "You have the same: My purse")) {
            assertTrue(shown.contains(text), text + " in " + shown);
        }
        assertEquals(before, json(), "nothing is added yet");
        click("Back");
        assertFalse(page.sharing());
        assertEquals(before, json());
        page.paste(clipboard.get());
        click("Add");
        assertEquals(List.of("My purse", "My purse 2"), content.widgets().stream().map(CustomContent.CustomWidget::title).toList());
        assertEquals("Purse: {skyblock.purse:short}", content.widgets().getFirst().lines().getFirst().source());
        assertEquals(java.util.Set.of("custom.purse", "custom.my_purse_2"), onHud);
        assertEquals("Added. Move puts it in its place", page.message());
        assertEquals("My purse 2", page.list().valueText());
    }

    @Test
    void aRuleSaysWhatItDoesBeforeItIsAdded() {
        content.putRule(RuleSpec.parse("Quiet", "chat \"boo\" do hide"));
        open(false);
        page.paste(code(RuleSpec.parse("Quiet", "chat \" joined\" if skyblock.purse > 1000000 and cookie.active == true do replace \"gone {no.such}\" sound file:boo.ogg cooldown 5")));
        String shown = draw();
        for (String text : List.of("Add rule \"Quiet\"?", "A chat line has \" joined\"", "skyblock.purse > 1000000 and cookie.active == true",
                "This chat line to: gone [no.such]", "boo.ogg", "no.such. Shows as", "5 seconds between two runs", "It sends nothing to the server")) {
            assertTrue(shown.contains(text), text + " in " + shown);
        }
        assertTrue(page.label().contains("Changes: This chat line to"), "the narrator says it too");
        assertEquals("Back", root.focused().label(), "a key that was meant for something else adds nothing");
        click("Add");
        assertEquals(List.of("Quiet", "Quiet 2"), content.rules().stream().map(CustomContent.Rule::name).toList());
        assertTrue(content.rules().getFirst().hide(), "the old one is as it was");
        assertTrue(page.rules(), "it goes to the rules");
        assertEquals("Added and on", page.message());
    }

    @Test
    void aRuleThatHidesTheChatSaysSo() {
        open(true);
        page.paste(code(RuleSpec.parse("x", "matches \".\" do hide")));
        assertTrue(draw().contains("Almost all of your chat"));
        key(Key.ESCAPE);
        page.paste(code(RuleSpec.parse("x", "chat \"[Auction]\" do hide")));
        assertTrue(draw().contains("This chat line. You will not see it"));
        key(Key.ESCAPE);
        page.paste(code(RuleSpec.parse("x", "trigger no.such_event do title \"{who}\"")));
        assertTrue(draw().contains("no.such_event, which this mod does not know"));
        page.paste(code(RuleSpec.parse("x", "trigger auction.sold if skyblock.purse >= 1500000 do toast \"{item} for {coins:short}\"")));
        String shown = draw();
        assertTrue(shown.contains("Purse is at least 1,500,000"), shown);
        assertTrue(shown.contains("[Item] for [Coins]"), shown);
        key(Key.ESCAPE);
        assertTrue(page.choosing());
        assertEquals(List.of(), content.rules());
    }

    @Test
    void whatIsNoCodeSaysWhyAndChangesNothing() {
        open(true);
        clipboard.set("hello");
        click("Paste code");
        assertFalse(page.sharing());
        assertTrue(draw().contains("This is no widget or rule code"));
        for (int i = 0; i < CustomContent.MAX_RULES; i++) content.putRule(RuleSpec.parse("r" + i, "chat \"x\" do sound ping"));
        page.paste(code(RuleSpec.parse("x", "chat \"y\" do sound ping")));
        assertFalse(page.sharing());
        assertEquals("200 is the most. Delete one first", page.message());
    }

    @Test
    void aLongTextIsReadToItsEndAndACommandMeanwhileIsNoHarm() {
        content.putRule(RuleSpec.parse("one", "chat \"a b\" do hide"));
        open(true);
        String words = "word ".repeat(60) + "x".repeat(150) + " end.";
        page.paste(code(new CustomContent.Rule("y".repeat(64), true, CustomContent.When.chatContains("z z"), Optional.empty(), Optional.of(Template.parse(words)),
                Optional.empty(), Optional.empty(), 0)));
        content.removeRule("one");
        page.tick();
        assertTrue(page.sharing());
        root.focus(page.shared().first());
        var all = new StringBuilder(draw());
        for (int i = 0; i < 20; i++) {
            root.key(new KeyEvent(Key.DOWN, 0));
            all.append(draw());
        }
        assertTrue(all.toString().contains(" end."), "it scrolls to the last word");
        click("Add");
        page.paste(code(content.rules().getFirst()));
        click("Add");
        assertEquals(List.of("y".repeat(64), "y".repeat(62) + " 2"), content.rules().stream().map(CustomContent.Rule::name).toList());
    }

    @Test
    void itIsUsedWithoutAMouseOnEveryScreenSize() {
        open(false);
        WithoutMouse.check(root);
        open(true);
        WithoutMouse.check(root);
    }

    private List<String> lines() {
        return content.widgets().getFirst().lines().stream().map(Template::source).toList();
    }

    @Test
    void enterGoesDownTheLinesAndTheCrossTakesOneOut() {
        content.putWidget(widget("one", "a"));
        open(false);
        click(page.control("line0"));
        assertNull(page.control("remove0"), "a widget keeps its last line");
        key(Key.ENTER);
        type("b");
        key(Key.ENTER);
        type("c");
        click(page.control("line0"));
        key(Key.ENTER);
        assertEquals("line1", focusedId(), "to the next line, no new one");
        assertEquals(List.of("a", "b", "c"), lines());
        click(page.control("remove1"));
        assertEquals("line1", focusedId());
        key(Key.TAB);
        assertEquals(List.of("a", "c"), lines());
        click(page.control("remove1"));
        assertEquals("line0", focusedId());
        key(Key.TAB);
        assertEquals(List.of("a"), lines());
        assertNull(page.control("remove0"));
    }

    @Test
    void aRuleIsSwitchedOffAndOnWithoutLosingAnything() {
        content.putRule(RuleSpec.parse("joins", "chat \"joined\" do sound ping"));
        open(true);
        click(page.control("on"));
        events.post(new ChatReceived("Kim joined"));
        assertEquals(List.of(), shown);
        click(page.control("on"));
        events.post(new ChatReceived("Kim joined"));
        assertEquals(List.of("sound PING"), shown);
    }

    @Test
    void aChatLineIsChangedIntoAnother() {
        content.putRule(RuleSpec.parse("joins", "chat \"joined\" do sound ping"));
        open(true);
        assertNull(page.control("textreplace"));
        choose("hide", 2);
        click(page.control("textreplace"));
        type("Hello ");
        click(page.control("valuetextreplace"));
        key(Key.ENTER);
        assertEquals("", page.message());
        assertEquals("Hello {message}", content.rules().getFirst().replace().orElseThrow().source());
        choose("hide", 0);
        assertTrue(content.rules().getFirst().replace().isEmpty());
        assertFalse(content.rules().getFirst().hide());
    }

    @Test
    void aTooLongTitleOfACardThatIsGoneDoesNotBreakThePage() {
        var draft = new RuleDraft(RuleSpec.parse("r", "chat x do chat y"));
        draft.texts.put("toast", "Got it");
        draft.heading = "a".repeat(io.github.maltenn.skyblockultimate.core.custom.Template.MAX_LENGTH + 1);
        assertEquals("A text is too long", draft.problem(List.of()));
        draft.texts.put("toast", "");
        assertEquals("", draft.problem(List.of()));
        assertEquals("", draft.unknown(new Names(LISTED, id -> "")), "asked with every frame once nothing is wrong");
    }
}
