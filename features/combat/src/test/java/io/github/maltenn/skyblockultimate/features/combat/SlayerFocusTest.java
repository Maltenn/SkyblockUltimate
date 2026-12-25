package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Veil;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlayerFocusTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("combat.slayer_focus.enabled", false);
    private static final String GHOUL = "[Lv30] Crypt Ghoul 2,000/2,000❤";
    private final List<SeenEntity> rows = new ArrayList<>();
    private ReplayHarness game;
    private RenderLimitRegistry registry;
    private Settings settings;
    private Instant now = Instant.EPOCH;
    private Look look = new Look(180, 0);
    private boolean partyWorks;

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("combat.slayer_focus"))).toList()));
        game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        registry = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
        registry.reportView(true, true);
        settings = game.kernel().settings();
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(new Vec3(0, 64, 0)); }
            @Override public Optional<Look> look() { return Optional.of(look); }
        });
        game.services().setParty(new Party() {
            @Override public boolean available() { return partyWorks; }
            @Override public boolean refresh() { return partyWorks; }
            @Override public Optional<String> name(String id) { return id.equals(SlayerFocusTest.uuid(61)) ? Optional.of("Friend") : Optional.empty(); }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void mob(int id, String text, double x, double z) {
        rows.add(new SeenEntity(id, SeenEntity.MOB, null, x, 64, z, 0.6, 1.95));
        rows.add(new SeenEntity(id + 1, SeenEntity.NAME_TAG, text, x, 66.2, z, 0, 0));
    }

    private void boss(int id, String name, String owner, double x, double z) {
        mob(id, "☠ " + name + " 1.5M❤", x, z);
        rows.add(new SeenEntity(id + 2, SeenEntity.NAME_TAG, "Spawned by: " + owner, x, 65.9, z, 0, 0));
    }

    private static String uuid(int id) {
        return new UUID(0x4000, Long.MIN_VALUE + id).toString();
    }

    private void player(int id, String variant, double x, double z) {
        rows.add(new SeenEntity(id, SeenEntity.BODY, "minecraft:player", x, 64, z, 0.6, 1.8, variant, null));
        if (variant.equals("real")) {
            rows.add(new SeenEntity(id, SeenEntity.PLAYER_PROFILE, "P" + id, x, 64, z, 0.6, 1.8, uuid(id), null));
        }
    }

    private void read() {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.copyOf(rows)));
        rows.clear();
    }

    private Set<Integer> faded() {
        return registry.veils().stream().findFirst().map(Veil::bodies).orElse(Set.of());
    }

    @Test
    void fadesOnlyWhatIsNearTheLineAndOnlyInTheFight() {
        mob(10, GHOUL, 0, 5);
        read();
        assertEquals(List.of(), registry.veils());
        boss(1, "Revenant Horror", "Me", 0, 10);
        boss(5, "Revenant Horror", "Other", 2, 10);
        mob(10, GHOUL, 0, 5);
        mob(20, GHOUL, 0, -12);
        mob(30, "[Lv90] Revenant Champion 90,000/90,000❤", 1, 5);
        mob(40, "Undertaker", 1, 6);
        mob(50, "[Lv50] Me's Tank Zombie 10,000/10,000❤", -1, 5);
        read();
        assertEquals(Set.of(5, 10), faded());
        assertEquals(30, registry.veils().getFirst().opacity());
        mob(10, GHOUL, 0, 5);
        read();
        assertEquals(List.of(), registry.veils());
    }

    @Test
    void whatYouHitOrAimAtStays() {
        look = new Look(0, 0);
        boss(1, "Revenant Horror", "Me", 0, 10);
        mob(10, GHOUL, 0, 5);
        mob(20, GHOUL, 2, 5);
        read();
        assertEquals(Set.of(20), faded());
        game.kernel().events().post(new EntityAttacked(20, new Vec3(2, 64, 5), 0));
        assertEquals(Set.of(), faded());
        now = now.plusSeconds(6);
        boss(1, "Revenant Horror", "Me", 0, 10);
        mob(10, GHOUL, 0, 5);
        mob(20, GHOUL, 2, 5);
        read();
        assertEquals(Set.of(20), faded());
    }

    private void crowd() {
        boss(1, "Revenant Horror", "Me", 0, 10);
        player(60, "real", 1, 5);
        player(61, "real", 1, 6);
        player(62, "npc", 1, 7);
        read();
    }

    @Test
    void strangersFadeAndThePartyStays() {
        partyWorks = true;
        crowd();
        crowd();
        assertEquals(Set.of(), faded(), "the party is not known yet");
        game.kernel().events().post(new PartyChanged(new PartyInfo(true, List.of(
                new PartyMember(uuid(1), PartyRole.LEADER, true),
                new PartyMember(uuid(61), PartyRole.MEMBER, false)), 0)));
        boss(70, "Revenant Horror", "Friend", 1, 9);
        boss(80, "Revenant Horror", "Other", -1, 9);
        crowd();
        assertEquals(Set.of(60, 80), faded(), "their bosses stay too");
        settings.set(SlayerFocus.PLAYERS, false);
        assertEquals(Set.of(80), faded());
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
    }

    @Test
    void aBossWaitsForThePartyAnswerToo() {
        partyWorks = true;
        boss(1, "Revenant Horror", "Me", 0, 10);
        boss(70, "Revenant Horror", "Friend", 1, 9);
        read();
        assertEquals(Set.of(), faded(), "it may be a party member's");
        now = now.plusSeconds(3);
        boss(1, "Revenant Horror", "Me", 0, 10);
        boss(70, "Revenant Horror", "Friend", 1, 9);
        read();
        assertEquals(Set.of(70), faded());
    }

    @Test
    void withoutAnAnswerPlayersFadeAfterTwoSeconds() {
        partyWorks = true;
        crowd();
        now = now.plusSeconds(3);
        crowd();
        assertEquals(Set.of(60, 61), faded());
    }

    @Test
    void hidingTakesTheNamesToo() {
        settings.set(SlayerFocus.LOOK, "hide");
        boss(1, "Revenant Horror", "Me", 0, 10);
        mob(10, GHOUL, 0, 5);
        read();
        assertEquals(0, registry.veils().getFirst().opacity());
        var tag = new Tag(11, GHOUL, List.of(new Span(GHOUL, 0, false)));
        assertTrue(game.services().nameTagText().edit(tag).orElseThrow().hidden());
        settings.set(SlayerFocus.LOOK, "fade");
        assertTrue(game.services().nameTagText().edit(tag).isEmpty());
    }

    @Test
    void unknownSpidersNearTheBroodfatherStay() {
        location("spiders_den");
        String unknown = "[Lv50] Tiny Thing 5,000/5,000❤";
        mob(10, unknown, 0, 5);
        read();
        boss(1, "Tarantula Broodfather", "Me", 0, 10);
        mob(10, unknown, 0, 5);
        mob(20, unknown, 1, 5);
        mob(30, "[Lv50] Splitter Spider 5,000/5,000❤", 1, 6);
        read();
        assertEquals(Set.of(10, 30), faded());
    }

    @Test
    void whatYourBossCalledStays() {
        location("crimson_isle");
        boss(1, "Inferno Demonlord", "Me", 0, 10);
        mob(10, "[Lv200] ⓆⓊⒶⓏⒾⒾ 10M/10M❤", 0, 5);
        mob(20, "[Lv200] ⓉⓎⓅⒽⓄⒺⓊⓈ 10M/10M❤", 1, 5);
        mob(30, "[Lv70] Smoldering Blaze 95,000/95,000❤", 1, 6);
        read();
        assertEquals(Set.of(30), faded());
        location("the_park");
        read();
        boss(1, "Packmaster Soul", "Me", 0, 10);
        mob(10, "[Lv356] \uE079 Warrior Wolf 2.3M/4M❤", 0, 5);
        mob(20, "[Lv50] Alpha Chief Pup 50k/50k❤", 1, 5);
        mob(30, "[Lv45] Howling Spirit 7,000/7,000❤", 1, 6);
        read();
        assertEquals(Set.of(30), faded());
    }

    @Test
    void fireballsOnlyAroundADemonlord() {
        location("crimson_isle");
        boss(1, "Inferno Demonlord", "Me", 0, 10);
        read();
        var clear = registry.veils().getFirst().clear().iterator().next();
        assertTrue(clear.types().contains("minecraft:small_fireball"));
        assertEquals(10, clear.center().z(), 0.01);
        settings.set(SlayerFocus.FIREBALLS, false);
        assertEquals(List.of(), registry.veils());
    }

    @Test
    void aWarpOrSwitchingOffEndsIt() {
        crowd();
        crowd();
        assertEquals(Set.of(60, 61), faded());
        game.warp("mini2", "hub", "Apple", "abc");
        assertEquals(List.of(), registry.veils());
        location("hub");
        crowd();
        crowd();
        assertEquals(Set.of(60, 61), faded());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertEquals(List.of(), registry.veils());
    }
}
