package io.github.maltenn.skyblockultimate.core.custom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.core.text.ChatFilterRegistry;
import io.github.maltenn.skyblockultimate.core.trigger.TriggerRegistry;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CustomContentTest {
    @TempDir
    Path folder;

    private final ClientThread thread = new ClientThread();
    private final List<String> shown = new ArrayList<>();
    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private ValueRegistry values;

    private CustomContent content() {
        thread.bindToCurrentThread();
        values = new ValueRegistry(thread);
        Alerts alerts = new Alerts() {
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
                shown.add("bar " + text + " " + seconds);
            }

            @Override
            public void toast(String title, String text, double seconds) {
                shown.add("toast " + title + " " + text + " " + seconds);
            }

            @Override
            public void notice(String item, String text, double seconds) {
                shown.add("notice " + item + " " + text + " " + seconds);
            }

            @Override
            public void sound(Sound sound) {
                shown.add("sound " + sound);
            }
        };
        return new CustomContent(thread, values, alerts, (InstantSource) () -> now,
                (owner, during, error) -> shown.add("error " + during + ": " + error.getMessage()),
                folder.resolve("custom.json"), Runnable::run, problem -> shown.add("problem " + problem));
    }

    @Test
    void aHiddenLineNamesItsRuleAndSwitchesItOff() {
        var content = content();
        ErrorSink errors = (id, where, error) -> { throw new AssertionError(error); };
        var filters = new ChatFilterRegistry(thread, errors);
        content.putRule(RuleSpec.parse("no spam", "chat sample do hide"));
        content.start(new SimpleEventBus(thread, errors), new TriggerRegistry(thread, errors), widget -> () -> { }, filters);
        assertTrue(filters.decide("sample").hide());
        var kind = filters.hiddenLines().entries().getFirst().kind().orElseThrow();
        assertEquals("no spam", kind.name());
        kind.showAgain().run();
        assertTrue(filters.decide("sample").keeps());
    }

    @Test
    void pausedEditsSaveWithoutLiveWidgetsFiltersOrActions() {
        var content = content();
        ErrorSink errors = (id, where, error) -> { throw new AssertionError(error); };
        var events = new SimpleEventBus(thread, errors);
        var triggers = new TriggerRegistry(thread, errors);
        var filters = new ChatFilterRegistry(thread, errors);
        var widgets = new ArrayList<Id>();
        Hud hud = widget -> {
            widgets.add(widget.id());
            return () -> widgets.remove(widget.id());
        };
        content.putWidget(new CustomContent.CustomWidget("old", List.of(Template.parse("old")), Optional.empty()));
        content.putRule(RuleSpec.parse("match", "chat sample do hide chat seen"));
        content.putRule(RuleSpec.parse("event", "trigger test.fire do chat fired"));
        content.setPaused(true);
        content.start(events, triggers, hud, filters);
        assertEquals(List.of(), widgets);
        content.setPaused(false);
        assertEquals(List.of(Id.of("custom.old")), widgets);
        assertEquals(ChatFilter.Decision.HIDE, filters.decide("sample"));
        content.setPaused(true);
        events.post(new ChatReceived("sample"));
        triggers.fire(Id.of("test.fire"), Map.of());
        assertEquals(List.of(), shown);
        assertEquals(ChatFilter.Decision.KEEP, filters.decide("sample"));
        content.removeWidget("old");
        content.putWidget(new CustomContent.CustomWidget("new", List.of(Template.parse("new")), Optional.empty()));
        content.setRuleEnabled("match", false);
        content.putRule(RuleSpec.parse("edited", "chat sample do chat edited"));
        assertEquals(List.of(), widgets);
        content.flush();
        var copy = content();
        copy.load();
        assertEquals(content.toJson(), copy.toJson());
        content.setPaused(false);
        content.setPaused(false);
        assertEquals(List.of(Id.of("custom.new")), widgets);
        events.post(new ChatReceived("sample"));
        triggers.fire(Id.of("test.fire"), Map.of());
        assertEquals(List.of("chat edited", "chat fired"), shown);
        content.stop();
        content.setPaused(true);
        content.setPaused(false);
        assertEquals(List.of(), widgets);
    }

    @Test
    void hiddenChatStillRunsBothActionsAfterReload() {
        CustomContent original = content();
        original.loadJson("{\"rules\":[{\"name\":\"old\",\"chatContains\":\"legacy\",\"chat\":\"ok\"}]}");
        original.putRule(RuleSpec.parse("pet",
                "matches \"^Pet (?<pet>.+)!\" do hide bar \"{pet}\" toast \"Got {pet}\" cooldown 5"));
        CustomContent loaded = content();
        loaded.loadJson(original.toJson());
        assertEquals(original.toJson(), loaded.toJson());
        loaded.onChat("legacy");
        assertEquals(io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision.HIDE, loaded.decide("Pet Cat!"));
        loaded.onChat("Pet Cat!");
        loaded.onChat("Pet Dog!");
        now = now.plusSeconds(5);
        loaded.onChat("Pet Fox!");
        assertEquals(List.of("chat ok", "bar Cat 3.0", "toast pet Got Cat 5.0",
                "bar Fox 3.0", "toast pet Got Fox 5.0"), shown);
    }

    @Test
    void aRuleChoosesHowItsTextsLook() {
        CustomContent original = content();
        original.putRule(RuleSpec.parse("r", "chat Cat do bar b toast \"{message}\" heading \"Pet · {message}\" icon hopper for 8"));
        original.putRule(RuleSpec.parse("s", "chat Cat do toast t heading Mine"));
        CustomContent loaded = content();
        loaded.loadJson(original.toJson());
        assertEquals(original.toJson(), loaded.toJson());
        loaded.onChat("Cat");
        assertEquals(List.of("bar b 8.0", "notice hopper Pet Cat · Cat 8.0", "toast Mine t 5.0"), shown);
    }

    /** From a command or an older file: the editor refuses such patterns, but the game must not hang on them either. */
    @Test
    void aRuleWithAnEndlessPatternRestsAndTheOthersGoOn() {
        CustomContent content = content();
        content.putRule(RuleSpec.parse("slow", "matches \"(.*)(.*)(.*)(.*)(.*)(.*)x$\" do title no"));
        content.putRule(RuleSpec.parse("good", "chat drop do title yes"));
        String line = "a rare drop ".repeat(20);
        assertTimeoutPreemptively(java.time.Duration.ofSeconds(10), () -> {
            for (int i = 0; i < 50; i++) {
                content.decide(line);
                content.onChat(line);
            }
        });
        content.tick();
        content.tick();
        assertEquals(50, shown.stream().filter("title yes"::equals).count());
        assertEquals(List.of("chat Rule \"slow\" rests: its pattern takes too long. Change it with /sbu rule edit"),
                shown.stream().filter(s -> !s.equals("title yes")).toList());
        assertTrue(content.rules().getFirst().enabled(), "the saved rule stays as it is");
        content.putRule(RuleSpec.parse("slow", "matches \"rare (.+)\" do title \"{1}\""));
        shown.clear();
        content.onChat("a rare drop");
        assertEquals(List.of("title drop", "title yes"), shown);
    }

    @Test
    void chatRulesFireWithFieldsConditionsAndCooldown() {
        CustomContent content = content();
        values.publish(ValueKey.of("skyblock.area", String.class)).set("Hub");
        content.putRule(new CustomContent.Rule("drop", true,
                CustomContent.When.chatMatches("RARE DROP! (?<item>.+)"), Optional.of(Expression.parse("skyblock.area == \"Hub\"")),
                Optional.of(Template.parse("{item}!")), Optional.empty(), Optional.of(Alerts.Sound.BELL), 10));
        content.putRule(new CustomContent.Rule("party", true, CustomContent.When.chatContains("joined the party"),
                Optional.empty(), Optional.empty(), Optional.of(Template.parse("Someone joined: {message}")),
                Optional.empty(), 0));

        content.onChat("RARE DROP! Judgement Core");
        content.onChat("RARE DROP! Foul Flesh"); // inside the cooldown
        now = now.plusSeconds(11);
        content.onChat("RARE DROP! Foul Flesh");
        content.onChat("Bob JOINED THE PARTY.");
        content.onChat("Nothing to see");

        assertEquals(List.of("title Judgement Core!", "sound BELL", "title Foul Flesh!", "sound BELL",
                "chat Someone joined: Bob JOINED THE PARTY."), shown);
    }

    @Test
    void triggerRulesUseTheTriggerFields() {
        CustomContent content = content();
        content.putRule(new CustomContent.Rule("level", true, CustomContent.When.trigger("skill.xp_gained"),
                Optional.of(Expression.parse("gained > 100")), Optional.empty(),
                Optional.of(Template.parse("{skill} +{gained:short}")), Optional.empty(), 0));
        content.onTrigger(Id.of("skill.xp_gained"), Map.of("skill", "Mining", "gained", 50.0));
        content.onTrigger(Id.of("skill.xp_gained"), Map.of("skill", "Mining", "gained", 1_500.0));
        content.onTrigger(Id.of("other"), Map.of("skill", "Mining", "gained", 1_500.0));
        assertEquals(List.of("chat Mining +1.5k"), shown);
    }

    @Test
    void widgetsRenderTemplatesAndHideByCondition() {
        CustomContent content = content();
        values.publish(ValueKey.of("skyblock.purse", Long.class)).set(2_500_000L);
        CustomContent.CustomWidget widget = new CustomContent.CustomWidget("purse",
                List.of(Template.parse("Purse: {skyblock.purse:short}")),
                Optional.of(Expression.parse("skyblock.purse > 1000")));
        assertEquals(io.github.maltenn.skyblockultimate.api.ui.Ui.card(io.github.maltenn.skyblockultimate.api.ui.Ui.line("Purse: 2.5M")),
                CustomContent.content(widget, values));
        CustomContent.CustomWidget hidden = new CustomContent.CustomWidget("purse",
                List.of(Template.parse("x")), Optional.of(Expression.parse("skyblock.purse > 9000000")));
        assertEquals(Element.EMPTY, CustomContent.content(hidden, values));
    }

    @Test
    void savesAndLoadsAndSkipsBrokenEntries() {
        CustomContent content = content();
        content.putWidget(new CustomContent.CustomWidget("purse", List.of(Template.parse("Purse: {skyblock.purse}")),
                Optional.empty()));
        content.putRule(new CustomContent.Rule("drop", false, CustomContent.When.chatContains("RARE DROP"),
                Optional.empty(), Optional.of(Template.parse("{message}")), Optional.empty(),
                Optional.of(Alerts.Sound.PING), 5));
        content.flush();
        String saved = content.toJson();

        CustomContent loaded = content();
        loaded.load();
        assertEquals(saved, loaded.toJson());
        assertEquals("drop (off): when chat contains \"RARE DROP\", title \"{message}\", sound ping",
                loaded.rules().getFirst().describe());

        CustomContent broken = content();
        broken.loadJson("{\"widgets\":[{\"id\":\"Bad Name\",\"lines\":[\"x\"]}],"
                + "\"rules\":[{\"name\":\"r\",\"chatContains\":\"x\",\"title\":\"{oops\"}]}");
        assertEquals(0, broken.widgets().size());
        assertEquals(0, broken.rules().size());
        assertEquals(2, shown.stream().filter(s -> s.startsWith("problem")).count());
    }

    @Test
    void rulesNeedAnAction() {
        assertThrows(IllegalArgumentException.class, () -> new CustomContent.Rule("x", true,
                CustomContent.When.chatContains("a"), Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), 0));
    }

    @Test
    void aSaveKeepsWhatItDoesNotKnowAndTheOrder() {
        CustomContent content = content();
        content.loadJson("{\"extra\":{\"a\":1},\"widgets\":[{\"id\":\"a\",\"lines\":[\"x\"],\"color\":7},{\"id\":\"a\",\"lines\":[\"twice\"]},5],"
                + "\"rules\":[{\"name\":\"one\",\"chatContains\":\"x\",\"title\":\"t\",\"mood\":\"good\"},{\"name\":\"broken\"},"
                + "{\"name\":\"two\",\"chatContains\":\"y\",\"title\":\"t\"}]}");
        var one = content.rules().getFirst();
        content.putRule("one", RuleSpec.parse("uno", "chat x do title new"));
        assertThrows(IllegalArgumentException.class, () -> content.putRule("uno", RuleSpec.parse("two", "chat x do title new")));
        assertEquals("one", one.name());
        assertEquals(List.of("uno", "two"), content.rules().stream().map(CustomContent.Rule::name).toList());
        String json = content.toJson().replaceAll("\\s+", "");
        assertEquals("{\"extra\":{\"a\":1},\"widgets\":[{\"id\":\"a\",\"lines\":[\"x\"],\"color\":7},{\"id\":\"a\",\"lines\":[\"twice\"]},5],"
                + "\"rules\":[{\"name\":\"uno\",\"chatContains\":\"x\",\"title\":\"new\",\"mood\":\"good\"},{\"name\":\"broken\"},"
                + "{\"name\":\"two\",\"chatContains\":\"y\",\"title\":\"t\"}],\"version\":1}", json);
    }

    @Test
    void aFileThatCannotBeReadIsKeptBeside() throws Exception {
        java.nio.file.Files.writeString(folder.resolve("custom.json"), "{ \"widgets\": [ oops");
        CustomContent content = content();
        content.load();
        content.putRule(RuleSpec.parse("r", "chat x do title y"));
        content.flush();
        assertEquals("{ \"widgets\": [ oops", java.nio.file.Files.readString(folder.resolve("custom.damaged.json")));
    }

    @Test
    void tryingARuleStartsNoWaitAndSaysWhetherItsConditionHolds() {
        CustomContent content = content();
        var rule = RuleSpec.parse("r", "chat x if n > 3 do title \"{n}\" cooldown 60");
        content.attempt(rule, Map.of("n", 5L), choice -> { });
        assertEquals(List.of("title 5"), shown);
        assertEquals(false, content.holds(rule, Map.of("n", 1L)));
        assertEquals(true, content.holds(rule, Map.of("n", 4L)));
    }

    private static CustomContent.CustomWidget widget(String id, String name) {
        return new CustomContent.CustomWidget(id, List.of(Template.parse("x")), Optional.empty(), Optional.ofNullable(name));
    }

    @Test
    void whatCannotWorkIsRefusedWithTheReason() {
        for (String bad : List.of("trigger a.b do hide", "chat x do hide replace y", "chat x do title y cooldown 86401")) {
            assertThrows(IllegalArgumentException.class, () -> RuleSpec.parse("r", bad), bad);
        }
        assertThrows(IllegalArgumentException.class, () -> RuleSpec.parse("n".repeat(65), "chat x do title y"));
        assertThrows(IllegalArgumentException.class, () -> CustomContent.When.chatContains(" "));
        assertThrows(IllegalArgumentException.class, () -> CustomContent.When.chatMatches("("));
        assertThrows(IllegalArgumentException.class, () -> CustomContent.When.chatMatches("x".repeat(301)));
        assertThrows(IllegalArgumentException.class, () -> widget("a", "n".repeat(33)));
        assertThrows(IllegalArgumentException.class, () -> new CustomContent.CustomWidget("a",
                java.util.Collections.nCopies(21, Template.parse("x")), Optional.empty()));
    }

    @Test
    void theMostRulesAndWidgetsCanStillBeEdited() {
        CustomContent content = content();
        for (int i = 0; i < CustomContent.MAX_RULES; i++) content.putRule(RuleSpec.parse("r" + i, "chat x do title y"));
        assertThrows(IllegalArgumentException.class, () -> content.putRule(RuleSpec.parse("more", "chat x do title y")));
        content.putRule(RuleSpec.parse("r7", "chat x do title z"));
        assertEquals(CustomContent.MAX_RULES, content.rules().size());
        assertTrue(content.rules().get(7).describe().contains("title \"z\""));
        for (int i = 1; i <= CustomContent.MAX_WIDGETS; i++) {
            assertEquals("widget" + i, content.freeWidgetId());
            content.putWidget(widget("widget" + i, null));
        }
        assertThrows(IllegalArgumentException.class, () -> content.putWidget(widget("more", null)));
        assertTrue(content.removeWidget("widget3"));
        assertFalse(content.removeWidget("widget3"));
        assertEquals("widget3", content.freeWidgetId());
    }

    @Test
    void aWidgetIsFoundByItsIdBeforeAnotherOnesName() {
        CustomContent content = content();
        content.putWidget(widget("a", "Purse"));
        content.putWidget(widget("purse", "Bank"));
        assertEquals("purse", content.widget("purse").orElseThrow().id());
        assertEquals("a", content.widget(" PURSE ").orElseThrow().id());
        assertEquals(Optional.empty(), content.widget("none"));
    }

    @Test
    void theFirstRuleWhoseConditionHoldsChangesTheLine() {
        CustomContent content = content();
        values.publish(ValueKey.of("skyblock.purse", Long.class)).set(5L);
        content.putRule(RuleSpec.parse("rich", "chat drop if skyblock.purse > 10 do hide"));
        content.putRule(RuleSpec.parse("poor", "matches \"(?<what>\\w+) drop( .*)?\" do replace \"{what} {skyblock.purse}\""));
        content.putRule(RuleSpec.parse("last", "chat drop do hide"));
        assertEquals(Optional.of("rare 5"), content.decide("rare drop").replacement());
        content.setRuleEnabled("poor", false);
        assertTrue(content.decide("rare drop").hide());
        assertTrue(content.decide("rare drop" + "x".repeat(CustomContent.MAX_CHAT_LINE)).keeps());
        assertFalse(content.setRuleEnabled("none", true));
        assertFalse(content.removeRule("none"));
        assertTrue(content.removeRule("last"));
        assertTrue(content.decide("rare drop").keeps());
    }
}
