package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlayerQuestCleanupTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("combat.quest_cleanup.enabled", false);
    private static final String GHOUL = "[Lv30] Crypt Ghoul 2,000/2,000❤";
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Look look = new Look(180, 0);

    @BeforeEach
    void start(@TempDir Path folder) {
        var keep = Set.of(Id.of("combat.quest_cleanup"), Id.of("combat.slayer"));
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> keep.contains(f.id())).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
            @Override public Optional<Look> look() { return Optional.of(look); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        enable(true);
        quest("Revenant Horror IV");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void enable(boolean on) {
        game.kernel().settings().set(ENABLED, on);
        game.kernel().features().refresh();
    }

    private void quest(String boss) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), boss == null ? List.of(GameText.of("⏣ Graveyard"))
                : List.of(GameText.of("⏣ Graveyard"), GameText.of("Slayer Quest"), GameText.of(boss),
                        GameText.of("100/2000 Combat XP"))));
    }

    private static void mob(List<SeenEntity> rows, int id, String text, double x, double z) {
        rows.add(new SeenEntity(id, SeenEntity.MOB, null, x, 64, z, 0.6, 1.95));
        rows.add(new SeenEntity(id + 1, SeenEntity.NAME_TAG, text, x, 66.2, z, 0, 0));
    }

    private void see(Object... idTextZ) {
        var rows = new ArrayList<SeenEntity>();
        for (int i = 0; i < idTextZ.length; i += 3) mob(rows, (int) idTextZ[i], (String) idTextZ[i + 1], 0, (int) idTextZ[i + 2]);
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private boolean hidden(int id, String text) {
        return game.services().nameTagText().edit(new Tag(id, text, List.of(new Span(text, 0, false))))
                .filter(NameTagText.Edit::hidden).isPresent();
    }

    private Set<Spot> spots() {
        return game.services().renderLimits().current().local().particles();
    }

    @Test
    void namesOfUnhurtQuestMobsOnly() {
        String hurt = "[Lv30] Crypt Ghoul 1,500/2,000❤", wolf = "[Lv15] Wolf 250/250❤";
        see(10, GHOUL, 5, 20, hurt, 10, 30, wolf, 15);
        assertTrue(hidden(11, GHOUL));
        assertFalse(hidden(11, hurt), "hurt since the last read");
        assertFalse(hidden(21, hurt));
        assertFalse(hidden(31, wolf), "not this quest");
        game.kernel().settings().set(SlayerQuestCleanup.FULL_NAMES, false);
        assertFalse(hidden(11, GHOUL));
    }

    @Test
    void theAimedMobShowsItsName() {
        look = new Look(0, 0);
        see(10, GHOUL, 5, 20, GHOUL, 10);
        assertFalse(hidden(11, GHOUL));
        assertTrue(hidden(21, GHOUL), "the one behind it");
    }

    @Test
    void onlyDuringAQuestOfThisIsland() {
        see(10, GHOUL, 5);
        assertTrue(hidden(11, GHOUL));
        quest("Voidgloom Seraph III");
        assertFalse(hidden(11, GHOUL));
        quest("Revenant Horror IV");
        assertTrue(hidden(11, GHOUL));
        quest(null);
        assertFalse(hidden(11, GHOUL));
        quest("Revenant Horror IV");
        enable(false);
        assertFalse(hidden(11, GHOUL));
    }

    @Test
    void puffsAroundAHitForThreeSeconds() {
        see(10, GHOUL, 5);
        assertEquals(Set.of(), spots());
        game.kernel().events().post(new EntityAttacked(99, new Vec3(1, 64, 1), 0));
        assertEquals(Set.of(), spots(), "not a mob we know");
        game.kernel().events().post(new EntityAttacked(10, new Vec3(0, 64, 5), 0));
        assertEquals(Set.of(new Spot(new Vec3(0, 64, 5), 2.5, SlayerQuestCleanup.PUFFS)), spots());
        now = now.plusSeconds(4);
        game.ticks(10);
        assertEquals(Set.of(), spots());
    }

    @Test
    void puffsWhereABowKilled() {
        see(10, GHOUL, 9);
        now = now.plusMillis(200);
        see();
        now = now.plusMillis(800);
        var death = new MobDied(10, "Crypt Ghoul", OptionalLong.of(2000), List.of(GHOUL), false, true);
        game.kernel().events().post(new KillCredited(death, KillCredited.Proof.COMBAT_XP));
        assertEquals(new Vec3(0, 64, 9), spots().iterator().next().center());
        game.warp("mini2", "hub", "Apple", "abc");
        assertEquals(Set.of(), spots());
    }

    @Test
    void theBossKeepsItsParticles() {
        see(10, GHOUL, 5);
        game.kernel().events().post(new EntityAttacked(10, new Vec3(0, 64, 5), 0));
        assertEquals(1, spots().size());
        var rows = new ArrayList<SeenEntity>();
        mob(rows, 40, "☠ Revenant Horror 1.5M❤", 0, 4);
        rows.add(new SeenEntity(42, SeenEntity.NAME_TAG, "Spawned by: Me", 0, 65.9, 4, 0, 0));
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
        assertEquals(Set.of(), spots());
    }
}
