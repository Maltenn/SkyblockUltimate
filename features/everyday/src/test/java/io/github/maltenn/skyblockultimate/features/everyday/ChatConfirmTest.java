package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
        assertEquals(List.of("title Confirm in chat", "sound PING"), game.alerts());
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
        assertEquals(2, game.alerts().stream().filter("sound PING"::equals).count());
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
    void silentCardAndDismiss() {
        settings.set(ChatConfirm.TITLE, false);
        settings.set(ChatConfirm.SOUND, false);
        chat(OFFER);
        advance(20);
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(ChatConfirm.OPEN).orElseThrow());
        assertTrue(game.hud().previewSize(CARD).width() > 0);
        settings.set(ChatConfirm.HUD, false);
        assertEquals(Element.EMPTY, ChatConfirm.content(values));
        settings.set(ChatConfirm.HUD, true);
        assertFalse(ChatConfirm.content(values).equals(Element.EMPTY));
        assertTrue(game.hud().click(CARD));
        assertEquals("dismissed", fields.getLast().get("reason"));
        assertFalse(values.get(ChatConfirm.OPEN).orElseThrow());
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
        assertEquals(2, game.alerts().size());
    }
}
