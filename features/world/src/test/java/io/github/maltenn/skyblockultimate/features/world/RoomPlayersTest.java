package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyMember;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyRole;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The party rules of the shared helper, through the Dance Room. */
class RoomPlayersTest {
    private static final String ME = "00000000-0000-4000-8000-000000000001",
            FRIEND = "00000000-0000-4000-8000-000000000002";
    private ReplayHarness game;
    private String friend = "Friend";
    private int requests;
    private Vec3 feet = new Vec3(-264, 33, -106);

    @BeforeEach void boot(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_dance"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setParty(new Party() {
            public boolean available() { return true; }
            public boolean refresh() { requests++; return true; }
            public Optional<String> uuid(String name) { return Optional.empty(); }
            public Optional<String> name(String uuid) {
                return uuid.equals(FRIEND) ? Optional.ofNullable(friend) : Optional.empty();
            }
            public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "rift", null));
        area("Mirrorverse");
    }

    @AfterEach void clean() { assertEquals(List.of(), game.errors()); }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    private Local local() { return game.services().renderLimits().current().local(); }

    private void party() {
        game.kernel().events().post(new PartyChanged(new PartyInfo(true, List.of(
                new PartyMember(ME, PartyRole.LEADER, true), new PartyMember(FRIEND, PartyRole.MEMBER, false)), 0)));
    }

    @Test void nobodyGoesBeforeThePartyIsKnown() {
        assertEquals(1, requests);
        game.ticks(30);
        assertEquals(Local.NONE, local());
        party();
        assertEquals(Set.of(RiftDance.ROOM), local().players());
        assertEquals(Set.of("friend"), local().keepPlayers());
        assertEquals(1, requests, "one request per visit");
        area("Wyld Woods");
        assertEquals(Local.NONE, local());
        area("Mirrorverse");
        assertEquals(2, requests);
    }

    @Test void withoutAnAnswerItStartsAfterTwoSeconds() {
        game.ticks(38);
        assertEquals(Local.NONE, local());
        game.ticks(4);
        assertEquals(Set.of(RiftDance.ROOM), local().players());
    }

    @Test void aMemberWhoArrivesLaterIsKeptToo() {
        friend = null;
        party();
        assertTrue(local().keepPlayers().isEmpty());
        friend = "Friend";
        game.ticks(20);
        assertEquals(Set.of("friend"), local().keepPlayers());
    }

    @Test void leavingWhileWaitingHidesNobody() {
        area("Wyld Woods");
        game.ticks(60);
        party();
        assertEquals(Local.NONE, local());
    }
}
