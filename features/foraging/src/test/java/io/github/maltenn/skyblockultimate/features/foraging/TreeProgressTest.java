package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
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

class TreeProgressTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        settings.set(TreeProgress.TITLE, true);
        settings.set(TreeProgress.SOUND, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("foraging_2");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void read(int id, int progress) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(id, "name_tag", "FIG TREE " + progress + "%", 2, 65, 0, 1, 2),
                new SeenEntity(id + 100, "name_tag", "Me", 2, 64, 0, 1, 2))));
    }

    private void gone() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
    }

    private List<Map<String, Object>> listen(String event) {
        var result = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.tree_" + event), result::add);
        return result;
    }

    @Test
    void liveValuesAndCompletionCard() {
        var starts = listen("started");
        var fells = listen("felled");
        read(1, 20);
        advance(6);
        read(1, 50);
        assertEquals(List.of(Map.of("type", "fig", "percent", 20L)), starts);
        assertEquals("fig", values.get(TreeProgress.TYPE).orElseThrow());
        assertTrue(values.get(TreeProgress.OWN).orElseThrow());
        assertEquals(1L, values.get(TreeProgress.CUTTERS).orElseThrow());
        assertEquals(50L, values.get(TreeProgress.PERCENT).orElseThrow());
        assertEquals(5.0, values.get(TreeProgress.SPEED).orElseThrow());
        assertEquals(10L, values.get(TreeProgress.LEFT).orElseThrow());
        read(1, 94);
        gone();
        chat("TREE GIFT");
        chat("You helped cut 100% of the Fig Tree.");
        assertEquals(List.of(Map.of("type", "fig", "seconds", 6L, "how", "tag")), fells);
        assertEquals(List.of("title Fig Tree felled · 6s", "sound LEVEL_UP"), game.alerts());
        assertEquals(6L, values.get(TreeProgress.LAST).orElseThrow());
        assertTrue(values.get(TreeProgress.PERCENT).isEmpty());
        assertTrue(TreeProgress.render(values).toString().contains("Felled in 6s"));
        advance(3);
        assertEquals(Element.EMPTY, TreeProgress.render(values));
    }

    @Test
    void instantAndLingeringTagWithAlertsDisabled() {
        settings.set(TreeProgress.TITLE, false);
        settings.set(TreeProgress.SOUND, false);
        var fells = listen("felled");
        read(1, 30);
        chat("TIMBER! You felled the entire Fig Tree!");
        read(1, 100);
        gone();
        chat("TREE GIFT");
        assertEquals(List.of(Map.of("type", "fig", "seconds", 0L, "how", "timber")), fells);
        assertTrue(game.alerts().isEmpty());
        assertEquals(1L, values.get(TreeProgress.SESSION).orElseThrow());
    }

    @Test
    void giftWithoutRunWaitsForTypeAndShare() {
        var fells = listen("felled");
        chat("                                TREE GIFT");
        assertEquals(1L, values.get(TreeProgress.SESSION).orElseThrow());
        advance(1);
        chat("You helped cut 15.2% of the Mangrove Tree.");
        assertEquals(15.2, values.get(TreeProgress.SHARE).orElseThrow());
        assertEquals(List.of(Map.of("type", "mangrove", "how", "gift", "share", 15.2)), fells);
        advance(10);
        assertTrue(values.get(TreeProgress.SHARE).isEmpty());
        chat("TREE GIFT");
        advance(3);
        assertEquals(Map.of("type", "unknown", "how", "gift"), fells.getLast());
    }

    @Test
    void giftBeforeDisappearanceAndSessionRate() {
        var fells = listen("felled");
        for (int i = 1; i <= 3; i++) {
            read(i, 20);
            advance(30);
            read(i, 96);
            chat("TREE GIFT");
            gone();
            chat("You helped cut 100% of the Fig Tree.");
        }
        assertEquals(3, fells.size());
        assertEquals(Map.of("type", "fig", "seconds", 30L, "how", "gift", "share", 100.0), fells.getFirst());
        assertEquals(3L, values.get(TreeProgress.SESSION).orElseThrow());
        assertEquals(180.0, values.get(TreeProgress.RATE).orElseThrow());
        var tracker = game.services().trackers().tracker(Id.of("foraging_trees"));
        assertEquals(3, tracker.session("felled_fig"));
        assertEquals("30", tracker.label("best_seconds_fig").orElseThrow());
    }

    @Test
    void almostOnceAndAxeGrace() {
        var almost = listen("almost");
        settings.set(TreeProgress.ALMOST_PERCENT, 80L);
        settings.set(TreeProgress.ALMOST_SOUND, true);
        read(1, 80);
        read(1, 81);
        assertEquals(List.of(Map.of("type", "fig", "percent", 80L)), almost);
        assertEquals(List.of("sound PING"), game.alerts());
        assertFalse(TreeProgress.render(values).equals(Element.EMPTY));
        advance(5);
        assertEquals(Element.EMPTY, TreeProgress.render(values));
        settings.set(TreeProgress.AXE_ONLY, false);
        assertFalse(TreeProgress.render(values).equals(Element.EMPTY));
        var fells = listen("felled");
        gone();
        assertTrue(fells.isEmpty());
        read(2, 81);
        assertEquals(2, almost.size());
    }

    @Test
    void rapidSecondTreeGetsItsOwnGiftAndBest() {
        var fells = listen("felled");
        read(1, 94);
        advance(4);
        gone();
        read(2, 70);
        advance(2);
        chat("TREE GIFT");
        assertEquals(2L, values.get(TreeProgress.SESSION).orElseThrow());
        assertTrue(game.alerts().contains("title Fig Tree felled · 2s"));
        chat("You helped cut 100% of the Fig Tree.");
        assertEquals(2, fells.size());
        assertTrue(TreeProgress.render(values).toString().contains(io.github.maltenn.skyblockultimate.api.ui.Ui.row("Best time", "2s").toString()));
        location("hub");
        location("foraging_3");
        assertEquals(2L, values.get(TreeProgress.SESSION).orElseThrow());
        assertEquals(2L, values.get(TreeProgress.LAST).orElseThrow());
        assertTrue(values.get(TreeProgress.SHARE).isEmpty());
    }

    @Test
    void lostTagCanBeConfirmedByLateChat() {
        var fells = listen("felled");
        read(1, 60);
        advance(6);
        read(1, 70);
        gone();
        assertTrue(game.alerts().isEmpty());
        advance(1);
        chat("TREE GIFT");
        advance(3);
        assertEquals(List.of(Map.of("type", "fig", "how", "gift", "seconds", 7L)), fells);
    }

    @Test
    void scopeAndDirectIslandSwitch() {
        read(1, 95);
        location("foraging_3");
        assertTrue(values.get(TreeProgress.TYPE).isEmpty());
        read(2, 60);
        assertEquals(60L, values.get(TreeProgress.PERCENT).orElseThrow());
        location("hub");
        read(3, 100);
        chat("TREE GIFT");
        advance(3);
        assertTrue(game.alerts().isEmpty());
        assertTrue(values.get(TreeProgress.PERCENT).isEmpty());
        location("foraging_2");
        assertEquals(0L, values.get(TreeProgress.SESSION).orElseThrow());
    }

    @Test
    void anotherPlayersTreeIsNotYours() {
        settings.set(TreeProgress.ANY_TREE, true);
        var fells = listen("felled");
        for (int progress : new int[] {50, 94}) {
            game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                    new SeenEntity(1, "name_tag", "FIG TREE " + progress + "%", 2, 65, 0, 1, 2),
                    new SeenEntity(2, "name_tag", "Finch", 2, 64, 0, 1, 2))));
        }
        assertEquals(94L, values.get(TreeProgress.PERCENT).orElseThrow());
        gone();
        assertEquals(List.of(), fells);
        assertEquals(List.of(), game.alerts());
        assertEquals(0L, values.get(TreeProgress.SESSION).orElseThrow());
        // The game says when it was yours after all.
        chat("TREE GIFT");
        assertEquals(1L, values.get(TreeProgress.SESSION).orElseThrow());
    }

    @Test
    void theResetCommandShowsOnTheNextTree() {
        read(1, 94);
        gone();
        assertEquals(1L, values.get(TreeProgress.SESSION).orElseThrow());
        game.services().trackers().tracker(Id.of("foraging_trees")).resetSession();
        read(2, 20);
        game.ticks(5);
        assertEquals(0L, values.get(TreeProgress.SESSION).orElseThrow());
        assertTrue(values.get(TreeProgress.LAST).isEmpty());
    }
}
