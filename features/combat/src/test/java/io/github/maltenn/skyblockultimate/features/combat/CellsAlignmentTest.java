package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CellsAlignment.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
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

class CellsAlignmentTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().services().get(Settings.class);
        location("mini1", "kuudra");
        for (String event : List.of("started", "ending", "ended")) {
            game.services().triggers().listen(Id.of("combat.alignment_" + event), events::add);
        }
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertFalse(game.alerts().stream().anyMatch(s -> s.startsWith("chat ")));
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void advance(long millis) {
        now = now.plusMillis(millis);
        game.ticks(2);
    }

    private void cleared() {
        for (var key : List.of(ACTIVE, TENTHS, COUNT, BY, ALIGNED_OTHERS, CARD)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test
    void warningAndExtension() {
        chat("[MVP+] Ada casted Cells Alignment on you!");
        assertNotEquals(Element.EMPTY, CellsAlignmentCard.content(values));
        assertEquals("Ada", values.get(BY).orElseThrow());
        advance(4500);
        advance(100);
        assertEquals(List.of("sound WARNING"), game.alerts());
        assertEquals("Alignment ending", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        chat("You aligned yourself!");
        chat("You aligned 12 other players!");
        assertEquals(12L, values.get(ALIGNED_OTHERS).orElseThrow());
        assertEquals("You", values.get(BY).orElseThrow());
        assertEquals(2L, values.get(COUNT).orElseThrow());
        settings.set(TITLE, true);
        settings.set(SOUND, false);
        advance(4500);
        advance(1500);
        assertFalse(values.get(ACTIVE).orElseThrow());
        assertEquals(List.of("sound WARNING", "title Alignment ending"), game.alerts());
        assertEquals(List.of(Map.of("self", false, "seconds", 6.0), Map.of("seconds", 1.5),
                Map.of("self", true, "seconds", 6.0), Map.of("seconds", 1.5), Map.of()), events);
        advance(4000);
        cleared();
    }

    @Test
    void nextCasterStaysVisibleWhenRowsAreLimited() {
        chat("Ada casted Cells Alignment on you!");
        advance(2000);
        for (int i = 0; i < 6; i++) chat("P" + i + " casted Cells Alignment on you!");
        advance(5000);
        var card = values.get(CARD).orElseThrow();
        assertEquals(7L, values.get(COUNT).orElseThrow());
        assertEquals(5, card.rows().size());
        assertEquals(new CellsAlignmentBook.Row("Ada", 0, 3, true), card.rows().getFirst());
        assertEquals(10, card.tenths());
    }

    @Test
    void settingsApplyImmediately() {
        chat("Ada casted Cells Alignment on you!");
        settings.set(CASTERS, false);
        assertTrue(values.get(CARD).orElseThrow().rows().isEmpty());
        settings.set(HUD, false);
        assertEquals(Element.EMPTY, CellsAlignmentCard.content(values));
        settings.set(WARN, false);
        settings.set(DURATION, 4.5);
        settings.set(WARN_SECONDS, 2.0);
        assertEquals(45L, values.get(TENTHS).orElseThrow());
        advance(2500);
        assertTrue(game.alerts().isEmpty());
        assertEquals(Map.of("seconds", 2.0), events.getLast());
        advance(2000);
        settings.set(COOLDOWN, 4L);
        cleared();
    }

    @Test
    void onlyMatchingWandAbilityOverridesEstimate() {
        var tracker = values.publish(AbilityCooldowns.COOLDOWNS);
        tracker.set(new AbilityCooldowns(List.of(new AbilityCooldowns.Entry(
                "Gravity Storm", "GYROKINETIC_WAND", 0, 8000))));
        chat("You aligned 1 other player!");
        assertFalse(values.get(ACTIVE).orElseThrow());
        assertTrue(events.isEmpty());
        assertTrue(values.get(CARD).orElseThrow().rows().getFirst().estimate());
        tracker.set(new AbilityCooldowns(List.of(new AbilityCooldowns.Entry(
                "Cells Alignment", "GYROKINETIC_WAND", 0, 8000))));
        assertEquals(new CellsAlignmentBook.Row("You", 0, 8, false),
                values.get(CARD).orElseThrow().rows().getFirst());
        tracker.clear();
        advance(8000);
        cleared();
    }

    @Test
    void sidebarServerChange() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"))));
        chat("You aligned yourself!");
        assertTrue(values.get(ACTIVE).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m2A"))));
        cleared();
    }

    @Test
    void scopeAndLifecycle() {
        var sample = new Facts.Network(42, 10, null, null, null, null, null, null, null, List.of(), null, 5);
        game.accept(sample);
        settings.set(ONLY_KUUDRA, true);
        chat("You aligned yourself!");
        assertTrue(values.get(ACTIVE).orElseThrow());
        game.accept(sample);
        assertTrue(values.get(ACTIVE).orElseThrow());
        location("mini2", "kuudra");
        game.accept(sample);
        cleared();
        chat("You aligned yourself!");
        location("mini2", "hub");
        cleared();
        chat("You aligned yourself!");
        cleared();
        settings.set(ONLY_KUUDRA, false);
        chat("You aligned yourself!");
        assertTrue(values.get(ACTIVE).orElseThrow());
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b11");
        cleared();
        chat("You aligned yourself!");
        settings.set(ONLY_KUUDRA, true);
        cleared();
        settings.set(ONLY_KUUDRA, false);
        chat("You aligned yourself!");
        settings.set(Setting.toggle("combat.cells_alignment.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
        advance(4500);
        assertTrue(game.alerts().isEmpty());
    }
}
