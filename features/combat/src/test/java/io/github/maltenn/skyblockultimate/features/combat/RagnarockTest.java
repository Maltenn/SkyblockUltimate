package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.RagnarockLoreTest.item;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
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

class RagnarockTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private final List<Map<String, Object>> casts = new ArrayList<>();
    private final List<Map<String, Object>> active = new ArrayList<>();
    private final List<Map<String, Object>> cancelled = new ArrayList<>();
    private final List<Map<String, Object>> ended = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().services().get(Settings.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        location("crimson_isle");
        held.set(item("RAGNAROCK_AXE", "Strength: +110", "Ability: Ragnarok", "Gain +170 Strength."));
        var triggers = game.services().triggers();
        triggers.listen(Id.of("combat.ragnarock_cast"), casts::add);
        triggers.listen(Id.of("combat.ragnarock_active"), active::add);
        triggers.listen(Id.of("combat.ragnarock_cancelled"), cancelled::add);
        triggers.listen(Id.of("combat.ragnarock_ended"), ended::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void spend() {
        game.accept(new Facts.Chat(GameText.of("-50 Mana (Ragnarok)"), true));
    }

    private void cancel() {
        game.accept(new Facts.Chat(GameText.of(RagnarockPatterns.CANCELLED.examples().getFirst()), false));
    }

    private void advance(long millis) {
        now = now.plusMillis(millis);
        game.ticks(2);
    }

    private void cleared() {
        for (var key : List.of(Ragnarock.PHASE, Ragnarock.SECONDS_LEFT, Ragnarock.STRENGTH,
                Ragnarock.READY_SECONDS)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
        assertEquals(Element.EMPTY, Ragnarock.content(values));
    }

    @Test
    void fullCycleWithFallbackCooldownAndSwap() {
        spend();
        assertEquals("channel", values.get(Ragnarock.PHASE).orElseThrow());
        assertEquals(List.of(Map.of("strength", 170L, "estimate", false, "island", "crimson_isle")), casts);
        assertTrue(game.alerts().isEmpty());
        assertEquals(20L, values.get(Ragnarock.READY_SECONDS).orElseThrow());
        assertTrue(Ragnarock.content(values).toString().contains("~20s"));
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        held.clear();
        advance(3600);
        assertEquals("active", values.get(Ragnarock.PHASE).orElseThrow());
        assertEquals(List.of(Map.of("strength", 170L, "seconds", 10L)), active);
        assertTrue(Ragnarock.content(values).toString().contains("+170"));
        advance(10000);
        assertEquals("idle", values.get(Ragnarock.PHASE).orElseThrow());
        assertTrue(values.get(Ragnarock.SECONDS_LEFT).isEmpty());
        assertEquals(170L, values.get(Ragnarock.STRENGTH).orElseThrow());
        assertEquals(List.of(Map.of("strength", 170L)), ended);
        assertEquals(List.of("title Ragnarok +170 Strength", "sound PING"), game.alerts());
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        assertEquals(7L, values.get(Ragnarock.READY_SECONDS).orElseThrow());
        advance(6400);
        game.ticks(20);
        assertTrue(values.get(Ragnarock.READY_SECONDS).isEmpty());
        assertEquals(Element.EMPTY, Ragnarock.content(values));
    }

    @Test
    void cancelOnceAndRespectShortenedSharedCooldown() {
        var timers = values.publish(AbilityCooldowns.COOLDOWNS);
        spend();
        timers.set(new AbilityCooldowns(List.of(new AbilityCooldowns.Entry("Ragnarok", "RAGNAROCK_AXE", 0, 8000))));
        advance(1250);
        cancel();
        cancel();
        assertEquals(List.of(Map.of("after_seconds", 1.25, "ready_seconds", 7L)), cancelled);
        assertEquals("cancelled", values.get(Ragnarock.PHASE).orElseThrow());
        assertTrue(values.get(Ragnarock.STRENGTH).isEmpty());
        assertFalse(Ragnarock.content(values).toString().contains("~7s"));
        advance(6750);
        timers.set(new AbilityCooldowns(List.of()));
        assertTrue(values.get(Ragnarock.READY_SECONDS).isEmpty());
        assertTrue(active.isEmpty() && ended.isEmpty());
        assertEquals(List.of("title Ragnarok canceled · ready in 7s", "sound WARNING"), game.alerts());
    }

    @Test
    void unrelatedManaAndChatAreSilent() {
        game.accept(new Facts.Chat(GameText.of("-10 Mana (Teleport)"), true));
        held.set(item("OTHER"));
        spend();
        location("dungeon");
        game.accept(new Facts.Chat(GameText.of("other"), true));
        spend();
        cancel();
        game.accept(new Facts.Chat(GameText.of(RagnarockPatternsTest.SEA), false));
        advance(4000);
        assertTrue(casts.isEmpty() && active.isEmpty() && cancelled.isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void hiddenCardAndMutedSuccessKeepRuleData() {
        settings.set(Ragnarock.SHOW, "off");
        settings.set(Ragnarock.CAST_ALERT, false);
        settings.set(Ragnarock.COOLDOWN_SECONDS, 30L);
        spend();
        advance(4000);
        assertEquals(26L, values.get(Ragnarock.READY_SECONDS).orElseThrow());
        assertEquals(Element.EMPTY, Ragnarock.content(values));
        assertEquals(1, active.size());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void linesWithoutSoundsAndOptionalEnd() {
        settings.set(Ragnarock.TITLE, false);
        settings.set(Ragnarock.SOUND, false);
        settings.set(Ragnarock.END_ALERT, true);
        held.set(item("RAGNAROCK_VARIANT", "Strength: +100"));
        spend();
        assertEquals(true, casts.getFirst().get("estimate"));
        advance(3500);
        assertEquals("Ragnarok ~+150 Strength", values.get(Id.of("sbu.alert.line")).orElseThrow());
        advance(10000);
        assertEquals("Ragnarok over", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void healthDropOnlyHintsAndSeaCreatureCannotInterrupt() {
        game.accept(new Facts.Chat(GameText.of("100/100\uE010"), true));
        spend();
        game.accept(new Facts.Chat(GameText.of("80/100\uE010"), true));
        game.accept(new Facts.Chat(GameText.of(RagnarockPatternsTest.SEA), false));
        advance(500);
        assertTrue(Ragnarock.content(values).toString().contains("hit taken"));
        advance(3000);
        assertEquals(1, active.size());
        assertTrue(cancelled.isEmpty());
    }

    @Test
    void settingsApplyDuringCastWithoutReadingReplacementItem() {
        settings.set(Ragnarock.SHOW, "always");
        assertTrue(Ragnarock.content(values).toString().contains("Ready"));
        held.set(item("RAGNAROCK_AXE", "Strength: +123"));
        spend();
        held.clear();
        settings.set(Ragnarock.FALLBACK_PERCENT, 200L);
        assertEquals(246L, values.get(Ragnarock.STRENGTH).orElseThrow());
        settings.set(Ragnarock.FALLBACK_PERCENT, 0L);
        assertTrue(values.get(Ragnarock.STRENGTH).isEmpty());
        advance(1500);
        settings.set(Ragnarock.CHANNEL_SECONDS, 1.0);
        assertEquals(List.of("title Ragnarok active", "sound PING"), game.alerts());
        assertEquals(-1L, active.getFirst().get("strength"));
    }

    @Test
    void mutedCancelStillTriggersAndClearsTheChannel() {
        settings.set(Ragnarock.CANCEL_ALERT, false);
        spend();
        cancel();
        advance(5500);
        assertEquals(1, cancelled.size());
        assertTrue(game.alerts().isEmpty());
        assertEquals(1L, values.get(Ragnarock.CANCELS).orElseThrow());
        assertEquals("idle", values.get(Ragnarock.PHASE).orElseThrow());
    }

    @Test
    void worldChangeClearsSilently() {
        spend();
        location("hub");
        advance(4000);
        cleared();
        assertEquals(1L, values.get(Ragnarock.CASTS).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void disableRemovesEverything() {
        spend();
        settings.set(Setting.toggle("combat.ragnarock.enabled", true), false);
        game.kernel().features().refresh();
        advance(4000);
        cleared();
        assertTrue(game.alerts().isEmpty());
    }

    private void bar(String word) {
        game.accept(new Facts.Chat(GameText.of("5,470/5,095\uE010     " + word + "     663/663\uE003"), true));
    }

    @Test
    void theActionBarDrivesTheWholeCastWithoutAManaLine() {
        bar("CASTING IN 3s");
        assertEquals("channel", values.get(Ragnarock.PHASE).orElseThrow());
        assertEquals(170L, casts.getFirst().get("strength"));
        advance(1000);
        bar("CASTING IN 2s");
        spend();
        advance(1800);
        bar("CASTING");
        assertEquals("active", values.get(Ragnarock.PHASE).orElseThrow());
        assertEquals(10L, values.get(Ragnarock.SECONDS_LEFT).orElseThrow());
        spend();
        assertEquals("active", values.get(Ragnarock.PHASE).orElseThrow());
        assertEquals(1, casts.size());
        assertEquals(1, active.size());
        advance(10000);
        bar("CASTING");
        assertEquals("idle", values.get(Ragnarock.PHASE).orElseThrow());
        assertEquals(1, ended.size());
    }

    @Test
    void theActionBarCancelsAtOnceAndChatDoesNotRepeatIt() {
        spend();
        bar("CASTING IN 3s");
        advance(500);
        bar("CANCELLED");
        cancel();
        assertEquals(1, cancelled.size());
        assertEquals("cancelled", values.get(Ragnarock.PHASE).orElseThrow());
        advance(6000);
        bar("CASTING IN 3s");
        assertEquals(2, casts.size());
    }

    @Test
    void castingWordsWithoutAnAxeStaySilent() {
        held.set(item("OTHER"));
        location("dungeon");
        bar("CASTING IN 3s");
        bar("CASTING");
        assertTrue(casts.isEmpty() && active.isEmpty());
    }
}
