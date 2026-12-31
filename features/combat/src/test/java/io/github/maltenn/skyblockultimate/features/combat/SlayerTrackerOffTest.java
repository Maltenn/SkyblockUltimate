package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The slayer card switched off: the other slayer features still know the quest. */
class SlayerTrackerOffTest {
    private static final String PROFILE = "11111111-1111-1111-1111-111111111111";
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Instant now = Instant.ofEpochMilli(1_000_000);

    private void off(String feature) {
        game.kernel().settings().set(Setting.toggle(feature + ".enabled", true), false);
        game.kernel().features().refresh();
    }

    private void quest(String progress) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Slayer Quest"),
                GameText.of("Revenant Horror V"), GameText.of(progress))));
    }

    @Test
    void theKillIsStillTold() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().getFirst());
        off("combat.slayer");
        var slain = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("slayer.boss_slain"), slain::add);
        game.warp("mini1A", "hub", "Apple", PROFILE);
        chat("  SLAYER QUEST STARTED!");
        quest("(0/10k) Combat");
        now = now.plusSeconds(90);
        quest("Slay the boss!");
        now = now.plusSeconds(30);
        chat("  NICE! SLAYER BOSS SLAIN!");
        chat("  SLAYER QUEST COMPLETE!");
        assertEquals(List.of(Map.of("boss", "Revenant Horror V", "seconds", 120L)), slain);

        // An instant claim says it in one line.
        chat("  SLAYER QUEST STARTED!");
        quest("(0/10k) Combat");
        quest("Slay the boss!");
        chat("  SLAYER QUEST COMPLETE!");
        assertEquals(2, slain.size());
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    @Test
    void everyOtherSlayerFeatureKnowsTheQuest() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(1_000_000),
                new GeneratedModule().modules().getFirst());
        values = game.kernel().services().get(Values.class);
        off("combat.slayer");
        game.warp("mini1A", "hub", "Apple", PROFILE);
        quest("(1,777/10k) Combat");
        assertEquals(Optional.of("Revenant Horror V"), values.get(SlayerTracker.BOSS));
        assertEquals(Optional.of(1777L), values.get(SlayerTracker.XP_CURRENT));
        assertTrue(game.session().mobs().wanted(), "minibosses and the boss are looked for");

        // Whoever reads the sidebar for the rest can go off too.
        for (var feature : new GeneratedModule().modules().getFirst().features()) {
            String id = feature.id().value();
            if (!id.equals("combat.slayer_minibosses") && !id.equals("combat.slayer")) off(id);
        }
        game.ticks(1);
        assertEquals(Optional.of("Revenant Horror V"), values.get(SlayerTracker.BOSS));
        quest("Slay the boss!");
        assertEquals(Optional.of("Slay the boss!"), values.get(SlayerTracker.PROGRESS));
        assertTrue(values.get(SlayerTracker.XP_CURRENT).isEmpty());

        // The card back on does not read a second time.
        game.kernel().settings().set(Setting.toggle("combat.slayer.enabled", true), true);
        game.kernel().features().refresh();
        game.warp("mini2B", "hub", "Apple", PROFILE);
        quest("Slay the boss!");
        assertEquals(Optional.of("Revenant Horror V"), values.get(SlayerTracker.BOSS));
        assertEquals(List.of(), game.errors());
    }
}
