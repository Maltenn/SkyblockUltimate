package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.PromptKeys.Answer;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.command.PromptClicks.Choice;
import io.github.maltenn.skyblockultimate.core.command.PromptRegistry;
import io.github.maltenn.skyblockultimate.core.command.PromptRegistry.Press;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatConfirmTest {
    private static final Id CARD = Id.of("everyday.chat_confirm");
    private static final String OFFER = "[YES] - [NO]";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-01T00:00:00Z");
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().settings();
        settings.set(ChatConfirm.REMIND_SECONDS, 10L);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listenAll((id, payload) -> {
            if (id.value().startsWith("chat_prompt.")) {
                events.add(id.value());
                fields.add(payload);
            }
        });
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false, List.of("Click to choose")));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    @Test
    void huntRepeatReminderAndExpiry() {
        chat("[NPC] Trevor: Hunt today?");
        chat(OFFER);
        advance(2);
        chat(OFFER);
        assertEquals(List.of(), game.alerts(), "the player asked for it: no ping");
        assertEquals(List.of("chat_prompt.shown"), events);
        assertEquals(Map.of("kind", "yes_no", "subject", "Trevor: Hunt today?", "choices", "YES / NO",
                "replaced", false), fields.getFirst());
        assertTrue(values.get(ChatConfirm.OPEN).orElseThrow());
        assertEquals("Trevor: Hunt today?", values.get(ChatConfirm.SUBJECT).orElseThrow());
        assertEquals("YES / NO", values.get(ChatConfirm.CHOICES).orElseThrow());
        assertEquals(1L, values.get(ChatConfirm.SESSION).orElseThrow());
        advance(18);
        assertEquals(10L, values.get(ChatConfirm.SECONDS_LEFT).orElseThrow());
        advance(1);
        assertEquals(1, game.alerts().stream().filter("sound PING"::equals).count());
        assertEquals("Trevor: Hunt today? · 10s left", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        advance(9);
        advance(1);
        assertFalse(values.get(ChatConfirm.OPEN).orElseThrow());
        assertTrue(values.get(ChatConfirm.KIND).isEmpty());
        assertTrue(values.get(ChatConfirm.SUBJECT).isEmpty());
        assertTrue(values.get(ChatConfirm.CHOICES).isEmpty());
        assertTrue(values.get(ChatConfirm.SECONDS_LEFT).isEmpty());
        assertEquals(List.of("chat_prompt.shown", "chat_prompt.closed"), events);
        assertEquals(Map.of("kind", "yes_no", "subject", "Trevor: Hunt today?", "reason", "expired",
                "open_seconds", 30L), fields.getLast());
    }

    @Test
    void carnivalOffersOneChoiceALine() {
        chat("[NPC] Carnival Cowboy: Ready to play?");
        chat("Select an option: \n  ➜ [Sure thing, partner!] \n  ➜ [Could ya tell me the rules again?] "
                + "\n  ➜ [I'd like to do somthin' else fer now.] ");
        assertTrue(values.get(ChatConfirm.OPEN).orElseThrow());
        assertEquals("options", values.get(ChatConfirm.KIND).orElseThrow());
        assertEquals("Carnival Cowboy: Ready to play?", values.get(ChatConfirm.SUBJECT).orElseThrow());
        assertEquals("Sure thing, partner! / Could ya tell me the rules again? / I'd like to do somthin' else fer now.",
                values.get(ChatConfirm.CHOICES).orElseThrow());
    }

    @Test
    void replacementAndIslandChange() {
        chat(OFFER);
        advance(1);
        chat("[Abiphone] Trevor is calling! [Pick Up]");
        assertEquals(List.of("chat_prompt.shown", "chat_prompt.closed", "chat_prompt.shown"), events);
        assertEquals("replaced", fields.get(1).get("reason"));
        assertEquals(true, fields.getLast().get("replaced"));
        assertEquals("call", values.get(ChatConfirm.KIND).orElseThrow());
        assertEquals(2L, values.get(ChatConfirm.SESSION).orElseThrow());
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        assertEquals("world_change", fields.getLast().get("reason"));
        assertEquals(4, events.size());
    }

    @Test
    void filtersLeaveEveryChoiceClickable() {
        for (var category : ChatFilters.CATEGORIES) settings.set(category.setting(), true);
        for (var pattern : PromptPatterns.ALL) {
            for (String line : pattern.examples()) assertTrue(game.services().chatFilter().decide(line).keeps(), line);
        }
    }

    @Test
    void playerChatKindAndIgnore() {
        chat("Party > Alex: Hunt? [YES] [NO]");
        settings.set(ChatConfirm.YES_NO, false);
        chat(OFFER);
        settings.set(ChatConfirm.YES_NO, true);
        settings.set(ChatConfirm.IGNORE, " requeue, TREvor , ");
        chat("[NPC] Trevor: Hunt?");
        chat(OFFER);
        chat("[Requeue]");
        assertTrue(events.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void aCallPingsAndNothingStandsOnTheHud() {
        assertFalse(game.hud().widgets().contains(CARD));
        chat("✆ RING...  [PICK UP]");
        assertEquals(List.of("sound PING"), game.alerts());
    }

    @Test
    void silentAndWithoutTheBox() {
        settings.set(ChatConfirm.SOUND, false);
        chat(OFFER);
        advance(20);
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(ChatConfirm.OPEN).orElseThrow());
        settings.set(ChatConfirm.HUD, false);
        heard("Take the hunt? [YES] [NO]", "YES", "/chatprompt a YES", "NO", "/chatprompt a NO");
        assertTrue(asked().isEmpty());
        settings.set(ChatConfirm.HUD, true);
        assertEquals("Take the hunt?", asked().orElseThrow().question().text());
    }

    @Test
    void disableWithdrawsValues() {
        chat(OFFER);
        settings.set(Setting.toggle("everyday.chat_confirm.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(ChatConfirm.OPEN).isEmpty());
        assertTrue(values.get(ChatConfirm.SESSION).isEmpty());
        assertTrue(values.get(ChatConfirm.SUBJECT).isEmpty());
        assertEquals("disabled", fields.getLast().get("reason"));
    }

    @Test
    void contextRotatesAndWindowChangesImmediately() {
        chat("[NPC] Old: Hello");
        for (int i = 0; i < 4; i++) chat("noise " + i);
        chat("Click an option: [Forest] [Caves]");
        assertEquals("Options", values.get(ChatConfirm.SUBJECT).orElseThrow());
        settings.set(ChatConfirm.REMIND_SECONDS, 0L);
        advance(6);
        settings.set(ChatConfirm.WINDOW_SECONDS, 5L);
        assertEquals("expired", fields.getLast().get("reason"));
    }

    private void heard(String line, String... choices) {
        var list = new ArrayList<Choice>();
        for (int i = 0; i < choices.length; i += 2) list.add(new Choice(choices[i], choices[i + 1]));
        game.services().promptKeys().received(line, list);
        chat(line);
        see();
    }

    private void see() {
        game.services().promptKeys().tick(true, "Y", "N");
    }

    private Press press(Answer answer, List<String> sent) {
        now = now.plusMillis(500);
        return game.services().promptKeys().press(answer, sent::add);
    }

    private Optional<PromptRegistry.Asked> asked() {
        return game.services().promptKeys().asked();
    }

    /** Who asks what, and the answers with their keys as a call shows them. */
    private String card() {
        var asked = asked().orElseThrow();
        var question = asked.question();
        return question.speaker() + ": " + question.text() + question.choices().stream().map(label -> " "
                + (label.equals(question.yes()) ? asked.yesKey() + " · " : label.equals(question.no()) ? asked.noKey() + " · " : "")
                + label).collect(java.util.stream.Collectors.joining()) + (question.numbers() ? " numbers" : "")
                + (question.careful() ? " careful" : "") + (asked.armed() < 0 ? "" : " again " + asked.armed());
    }

    @Test
    void everyAnswerOfAnNpcHasItsNumber() {
        var sent = new ArrayList<String>();
        chat("[NPC] Cold Enjoyer: The Glacite Tunnels are cold, and I would not have it any other way. What brings you here?");
        heard("Select an option: \n  ➜ [Tell me about the cold.] \n  ➜ [Nothing.] ",
                "Tell me about the cold.", "/selectnpcoption c 1", "Nothing.", "/selectnpcoption c 2");
        assertEquals("Cold Enjoyer: The Glacite Tunnels are cold, and I would not have it any other way. What brings you here?"
                + " Tell me about the cold. Nothing. numbers", card());
        now = now.plusMillis(500);
        assertEquals(Press.SENT, game.services().promptKeys().pick(1, sent::add));
        assertEquals(List.of("selectnpcoption c 2"), sent);
        assertFalse(values.get(ChatConfirm.OPEN).orElseThrow());
        settings.set(ChatConfirm.NUMBERS, false);
        chat("[NPC] Trevor: Hunt?");
        heard("Accept the trapper's task? [YES] - [NO]", "YES", "/chatprompt a YES", "NO", "/chatprompt a NO");
        assertEquals("Trevor: Accept the trapper's task? Y · YES N · NO", card());
    }

    @Test
    void callerInEitherOrderNamesOnePromptAndNeverLeaks() {
        String ring = "✆ RING...  [PICK UP]";
        String header = "✆ Hoppity ✆ ";
        heard(ring, "PICK UP", "/cb 1-2");
        assertEquals("Call", values.get(ChatConfirm.SUBJECT).orElseThrow());
        chat(header);
        assertTrue(card().contains("Hoppity") && card().contains("Y · PICK UP"), card());
        heard("✆ RING... RING...  [PICK UP]", "PICK UP", "/cb 1-3");
        assertEquals(1L, values.get(ChatConfirm.SESSION).orElseThrow());
        chat("[NPC] Hoppity: ✆ What's up, oBlazin?");
        assertFalse(values.get(ChatConfirm.OPEN).orElseThrow());
        chat(ring);
        assertEquals("Call", values.get(ChatConfirm.SUBJECT).orElseThrow());
        advance(31);
        chat(header);
        chat(OFFER);
        assertEquals("Yes / No", values.get(ChatConfirm.SUBJECT).orElseThrow());
        advance(31);
        chat(header);
        heard(ring, "PICK UP", "/cb 1-4");
        assertTrue(card().contains("Hoppity") && card().contains("Y · PICK UP"), card());
        advance(31);
        chat(ring);
        assertEquals("Call", values.get(ChatConfirm.SUBJECT).orElseThrow());
    }

    @Test
    void keysAnswerAndCloseTheCard() {
        var sent = new ArrayList<String>();
        chat("[NPC] Trevor: Hunt today?");
        heard("Click an option: [YES] - [NO]", "YES", "/chatprompt a YES", "NO", "/chatprompt a NO");
        assertTrue(card().contains("Y · YES") && card().contains("N · NO"), card());
        assertEquals(Press.SENT, press(Answer.YES, sent));
        assertEquals(List.of("chatprompt a YES"), sent);
        assertEquals("answered", fields.getLast().get("reason"));
        assertFalse(values.get(ChatConfirm.OPEN).orElseThrow());
        assertEquals(Press.NOTHING, press(Answer.YES, sent));
        // Player chat is never a prompt, whatever the line runs.
        heard("[VIP] Steve: Hunt? [YES] [NO]", "YES", "/chatprompt b YES", "NO", "/chatprompt b NO");
        assertEquals(Press.NOTHING, press(Answer.YES, sent));
        heard("✆ RING...  [PICK UP]", "PICK UP", "/cb 1-2");
        assertTrue(card().contains("Y · PICK UP"), card());
        assertFalse(card().contains("numbers"), "a call comes at any time: the hotbar keeps its keys");
        assertEquals(Press.NOTHING, press(Answer.NO, sent));
        advance(21);
        see();
        assertEquals(Press.NOTHING, press(Answer.YES, sent));
        assertTrue(values.get(ChatConfirm.OPEN).orElseThrow());
        assertEquals(1, sent.size());
    }

    @Test
    void costlyOrUnknownQuestionsTakeTwoPresses() {
        var sent = new ArrayList<String>();
        chat("[NPC] Merchant: This costs 500,000 coins. Deal?");
        heard("Select an option: [YES] - [NO]", "YES", "/chatprompt a YES", "NO", "/chatprompt a NO");
        assertTrue(card().contains("careful"), card());
        assertEquals(Press.AGAIN, press(Answer.YES, sent));
        assertTrue(card().contains("again 0"), card());
        assertEquals(Press.SENT, press(Answer.YES, sent));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        heard(OFFER, "YES", "/chatprompt b YES", "NO", "/chatprompt b NO");
        assertTrue(card().contains("careful"), card());
        assertEquals(Press.SENT, press(Answer.NO, sent));
        assertEquals(List.of("chatprompt a YES", "chatprompt b NO"), sent);
    }

    @Test
    void choicesThatAreNotYesOrNoStayClicks() {
        var sent = new ArrayList<String>();
        heard("Click an option: [Forest] [Caves]", "Forest", "/chatprompt a 1", "Caves", "/chatprompt a 2");
        assertEquals(Press.NOTHING, press(Answer.YES, sent));
        assertFalse(card().contains("Y · "), card());
        heard("Select an option: [Aye sure do!] [Tell me more]", "Aye sure do!", "/selectnpcoption p 1",
                "Tell me more", "/selectnpcoption p 2");
        assertTrue(card().contains("Y · Aye sure do!") && !card().contains("N · "), card());
        // The same words after another question are a new question.
        chat("[NPC] Pirate: Another round?");
        heard("Select an option: [Aye sure do!] [Tell me more]", "Aye sure do!", "/selectnpcoption p 1",
                "Tell me more", "/selectnpcoption p 2");
        assertEquals("Pirate: Another round?", values.get(ChatConfirm.SUBJECT).orElseThrow());
        assertEquals(Press.LOOK, game.services().promptKeys().press(Answer.YES, sent::add));
        assertEquals(Press.SENT, press(Answer.YES, sent));
    }
}
