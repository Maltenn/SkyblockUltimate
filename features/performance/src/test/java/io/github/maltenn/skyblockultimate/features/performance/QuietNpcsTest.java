package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyMember;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyRole;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuietNpcsTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.quiet_npcs.enabled", false);
    private static final String FRIEND = "00000000-0000-4000-8000-000000000002";
    private ReplayHarness game;
    private RenderLimitRegistry registry;
    private boolean online;
    private int requests;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        registry = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
        game.services().setParty(new Party() {
            @Override public boolean available() { return online; }
            @Override public boolean refresh() { return ++requests > 0; }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<String> name(String uuid) {
                return uuid.equals(FRIEND) ? Optional.of("Friend") : Optional.empty();
            }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        game.kernel().settings().set(ENABLED, true);
    }

    private void banker(String island) {
        game.warp("mini1", island, "Apple", "abc");
        game.accept(new Facts.Entities("Me", 0, 70, 0, List.of(
                new Facts.SeenEntity(1, Facts.SeenEntity.PLAYER, "", 5, 70, 5, .6, 1.8),
                new Facts.SeenEntity(2, Facts.SeenEntity.NAME_TAG, "Banker", 5, 70, 5, .5, 1.975),
                new Facts.SeenEntity(3, Facts.SeenEntity.NAME_TAG, "CLICK", 5, 69.75, 5, .5, 1.975),
                new Facts.SeenEntity(4, Facts.SeenEntity.NAME_TAG, "CLICK TO JOIN", 9, 69.75, 9, .5, 1.975))));
        game.ticks(5);
    }

    private Set<Box> hidden() {
        return registry.current().local().players();
    }

    @Test
    void onlyAroundWhatCanBeClicked() {
        assertTrue(QuietNpcs.CLICK.compiled().matcher("CLICK").matches());
        banker("hub");
        assertEquals(Set.of(new Box(new Vec3(3, 68.75, 3), new Vec3(7, 71.75, 7))), hidden());
        game.kernel().settings().set(QuietNpcs.DISTANCE, 1L);
        assertEquals(Set.of(new Box(new Vec3(4, 68.75, 4), new Vec3(6, 71.75, 6))), hidden());
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertTrue(hidden().isEmpty());
        assertTrue(game.errors().isEmpty());
    }

    @Test
    void thePartyStaysAndIsAskedForOnce() {
        online = true;
        banker("hub");
        assertTrue(hidden().isEmpty(), "nobody disappears before the party is known");
        game.kernel().events().post(new PartyChanged(new PartyInfo(true,
                List.of(new PartyMember(FRIEND, PartyRole.LEADER, false)), 0)));
        assertFalse(hidden().isEmpty());
        assertEquals(Set.of("friend"), registry.current().local().keepPlayers());
        game.ticks(60);
        assertEquals(1, requests);
    }

    @Test
    void aMissingAnswerStopsNothing() {
        online = true;
        banker("hub");
        game.ticks(45);
        assertFalse(hidden().isEmpty());
    }

    @Test
    void notWhereTheOthersAreGuestsOrTeam() {
        for (String island : List.of("dynamic", "garden", "dungeon")) {
            banker(island);
            assertTrue(hidden().isEmpty(), island);
        }
    }
}
