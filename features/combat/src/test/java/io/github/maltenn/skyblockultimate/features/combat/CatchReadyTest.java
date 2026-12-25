package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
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

class CatchReadyTest {
    private static final String HUNTAXE = "NEX_TITANUM";
    private static final String HOLE = "LARGE_POCKET_BLACK_HOLE";
    private ReplayHarness game;
    private Settings settings;
    private ValuePublisher<SkyblockItem> hand;
    private final List<String> sounds = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        // Bars and other outlines of this module would mix with ours.
        settings.set(Setting.toggle("combat.health.enabled", true), false);
        hand = game.kernel().services().get(Values.class).publish(SkyblockValues.HELD_ITEM);
        game.services().alerts().log().listen(entry -> {
            if (entry.feature().equals("combat.catch_ready") && entry.kind().equals("sound")) sounds.add(entry.text());
        });
        game.warp("mini1", "crimson_isle", "Apple", "abc");
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), game.errors());
    }

    private void hold(String id) {
        hand.set(new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
    }

    /** One mob per health text, three blocks apart, starting three blocks away. */
    private void read(String... health) {
        var seen = new ArrayList<SeenEntity>();
        for (int i = 0; i < health.length; i++) {
            int x = 3 + 3 * i;
            seen.add(new SeenEntity(x, SeenEntity.MOB, null, x, 64, 0, 0.6, 2.9));
            seen.add(new SeenEntity(x + 100, SeenEntity.NAME_TAG, "[Lv90] Flare " + health[i] + "❤", x, 67, 0, 0.5, 2));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, seen));
    }

    private void hit(int id) {
        game.kernel().events().post(new EntityAttacked(id, new Vec3(id, 64, 0), 0));
    }

    /** Where the outlined mobs stand. */
    private List<Long> marked() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Outline.class::isInstance)
                .map(Shape.Outline.class::cast).peek(o -> assertFalse(o.throughWalls()))
                .map(o -> Math.round((o.box().min().x() + o.box().max().x()) / 2)).toList();
    }

    @Test
    void marksOnlyBelowTenPercentAndOnlyWithATool() {
        read("500/10k", "9k/10k");
        assertEquals(List.of(), marked());
        for (String tool : List.of("VENATOR_GENESIS", "SILVA_DOMINUS", "CURSUS_FERAE", "APEX_PRAEDATOR", HUNTAXE,
                "SMALL_POCKET_BLACK_HOLE", "MEDIUM_POCKET_BLACK_HOLE", HOLE)) {
            hold(tool);
            read("999/10k", "1,000/10k", "0/10k", "50/1,000");
            assertEquals(List.of(3L, 12L), marked(), tool);
            hold("HYPERION");
            assertEquals(List.of(), marked(), "gone at once on a swap");
        }
        assertEquals(List.of(), sounds);
    }

    @Test
    void oneSoundForTheMobYouFight() {
        hold(HUNTAXE);
        read("5k/10k", "5k/10k");
        hit(3);
        read("900/10k", "900/10k");
        assertEquals(List.of(3L, 6L), marked());
        assertEquals(1, sounds.size());
        read("2k/10k", "2k/10k");
        hit(3);
        read("900/10k", "900/10k");
        assertEquals(1, sounds.size(), "a mob that heals does not repeat it");
    }

    @Test
    void someoneElsesHitsAndAMobAlreadyLowAreSilent() {
        hold(HUNTAXE);
        read("900/10k", "5k/10k");
        hit(3);
        read("800/10k", "900/10k");
        assertEquals(List.of(3L, 6L), marked());
        assertEquals(List.of(), sounds);
    }

    @Test
    void theMarkStaysFromHuntaxeToBlackHoleAndLeavesWithTheMob() {
        hold(HUNTAXE);
        read("5k/10k");
        hit(3);
        read("900/10k");
        hold(HOLE);
        assertEquals(List.of(3L), marked());
        read("900/10k");
        assertEquals(1, sounds.size());
        read();
        assertEquals(List.of(), marked());
    }

    @Test
    void aWarpStartsOver() {
        hold(HUNTAXE);
        read("5k/10k");
        hit(3);
        game.warp("mini2", "crimson_isle", "Apple", "abc");
        hold(HUNTAXE);
        assertEquals(List.of(), marked());
        read("900/10k");
        assertEquals(List.of(3L), marked());
        assertEquals(List.of(), sounds);
    }

    @Test
    void unknownMaximumOtherPlayersBossAndFarMobsStayUnmarked() {
        hold(HOLE);
        read("900");
        assertEquals(List.of(), marked());
        read("9k/10k", "9k/10k", "9k/10k", "9k/10k", "9k/10k", "900/10k");
        assertEquals(List.of(), marked(), "18 blocks away");
        settings.set(CatchReady.RANGE, 20L);
        read("9k/10k", "9k/10k", "9k/10k", "9k/10k", "9k/10k", "900/10k");
        assertEquals(List.of(18L), marked());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(3, SeenEntity.MOB, null, 3, 64, 0, 0.6, 2.9),
                new SeenEntity(103, SeenEntity.NAME_TAG, "[Lv90] Flare 900/10k❤", 3, 67, 0, 0.5, 2),
                new SeenEntity(104, SeenEntity.NAME_TAG, "Spawned by: Somebody", 3, 66.7, 0, 0.5, 2))));
        assertEquals(List.of(), marked());
    }

    @Test
    void readsNoMobsWithoutTheToolAndSoundCanBeOff() {
        settings.set(CatchReady.SOUND, false);
        hold(HUNTAXE);
        read("5k/10k");
        hit(3);
        read("900/10k");
        assertEquals(List.of(3L), marked());
        assertEquals(List.of(), sounds);
        hand.clear();
        assertTrue(marked().isEmpty());
    }
}
