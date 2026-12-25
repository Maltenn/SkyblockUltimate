package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.AbilityAreas.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AbilityUsed;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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

class AbilityAreasTest {
    private ReplayHarness game;
    private Instant now = Instant.EPOCH;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private Vec3 feet = new Vec3(0, 64, 0);
    private Vec3 hit = new Vec3(0, 64, 10);
    private boolean available = true;
    private int reads;
    private double reach;
    private final List<Map<String, Object>> casts = new ArrayList<>(), ends = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> List.of("combat.ability_areas", "combat.fire_freeze")
                        .contains(f.id().value())).toList()));
        values = game.session().values();
        settings = game.kernel().settings();
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
            public boolean aimAvailable() { return available; }
            public Optional<Vec3> aim(double requested) {
                reads++;
                reach = requested;
                return Optional.ofNullable(hit);
            }
        });
        game.services().triggers().listen(Id.of("combat.fire_veil_cast"), casts::add);
        game.services().triggers().listen(Id.of("combat.fire_veil_ended"), ends::add);
        location("hub");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private SkyblockItem item(String id) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void click(String id) {
        game.kernel().events().post(new ItemUsed(item(id), feet.add(0, 1.62, 0), new Vec3(0, 0, 1), now.toEpochMilli()));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    private Shape.Line first() { return (Shape.Line) shapes().getFirst(); }
    private boolean hidden() { return game.services().renderLimits().current().local().particles().stream()
            .anyMatch(spot -> spot.types().equals(java.util.Set.of("minecraft:flame"))); }

    private void empty() {
        assertTrue(shapes().isEmpty());
        assertFalse(game.session().mobs().wanted());
        assertFalse(hidden());
        for (var key : List.of(FIRE_VEIL_CONFIRMED, FIRE_VEIL_TENTHS, FIRE_VEIL_MOBS, GYRO_MOBS, GYRO_DISTANCE)) {
            assertTrue(values.get(key).isEmpty());
        }
    }

    @Test
    void bothRingsFollowAndCountSeparately() {
        settings.set(HIDE_FLAMES, true);
        click("FIRE_VEIL_WAND");
        assertTrue(hidden());
        assertEquals(127, first().argb() >>> 24);
        assertTrue(content(values).toString().contains("Maybe burning"));
        held.set(item("GYROKINETIC_WAND"));
        game.accept(new Facts.Chat(GameText.of("-500 Mana (Fire Veil)"), true));
        game.kernel().events().post(new AbilityUsed("Fire Veil", 500));
        assertEquals(List.of(Map.of("confirmed", true, "island", "hub")), casts);
        assertTrue(values.get(FIRE_VEIL_CONFIRMED).orElseThrow());
        assertEquals(255, first().argb() >>> 24);
        var near = new Facts.SeenEntity(1, Facts.SeenEntity.NAME_TAG, "[Lv90] Zombie 2,000/2,000\uE010", 0, 66, 2, .5, 1);
        var far = new Facts.SeenEntity(2, Facts.SeenEntity.NAME_TAG, "[Lv90] Zombie 2,000/2,000\u2764", 0, 66, 12, .5, 1);
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(near, far)));
        game.ticks(2);
        assertEquals(96, shapes().size());
        assertEquals(1L, values.get(FIRE_VEIL_MOBS).orElseThrow());
        assertEquals(2L, values.get(GYRO_MOBS).orElseThrow());
        assertEquals(10.0, values.get(GYRO_DISTANCE).orElseThrow());
        assertTrue(content(values).toString().contains("Gyro"));
        held.clear();
        feet = feet.add(3, 0, 0);
        now = now.plusMillis(4500);
        game.ticks(2);
        var veil = game.services().renderLimits().current().local().particles().iterator().next();
        assertTrue(veil.center().distanceTo(feet) < .25, "Follows you, so the wand next to you keeps its flames");
        assertTrue(game.services().renderLimits().current().hiddenParticles().isEmpty());
        assertEquals(6.5, first().from().x());
        assertEquals(0xFFFF4646, first().argb());
        assertEquals(10L, values.get(FIRE_VEIL_TENTHS).orElseThrow());
        now = now.plusMillis(1000);
        game.ticks(3);
        empty();
        assertEquals(List.of(Map.of("seconds", 5.5)), ends);
        assertTrue(values.get(FireFreeze.PHASE).isEmpty());
    }

    @Test
    void onlyReadWithWandAndRedrawAtThresholdOrColorChange() {
        game.ticks(3);
        assertEquals(0, reads);
        held.set(item("GYROKINETIC_WAND"));
        game.ticks(1);
        assertEquals(24, reach);
        assertTrue(game.session().mobs().wanted());
        var initial = shapes();
        hit = new Vec3(.09, 64, 10);
        game.ticks(2);
        assertSame(initial, shapes());
        hit = new Vec3(.1, 64, 10);
        game.ticks(1);
        assertNotSame(initial, shapes());
        assertEquals(4, reads);
        assertEquals(64.1, first().from().y());
        var cooldowns = values.publish(AbilityCooldowns.COOLDOWNS);
        cooldowns.set(new AbilityCooldowns(List.of(new AbilityCooldowns.Entry("Gyro", "GYROKINETIC_WAND", 0, 1000))));
        game.ticks(1);
        assertEquals(0x7F999999, first().argb());
        cooldowns.set(new AbilityCooldowns(List.of(
                new AbilityCooldowns.Entry("Cells Alignment", "GYROKINETIC_WAND", 0, 500))));
        game.ticks(1);
        assertEquals(0xFF62D6FF, first().argb(), "the other ability of the wand is not the pull");
        cooldowns.clear();
        game.ticks(1);
        assertEquals(0xFF62D6FF, first().argb());
        settings.set(GYRO_COLOR, "123456");
        assertEquals(0xFF123456, first().argb());
        settings.set(GYRO_COLOR, "invalid");
        assertEquals(0xFF62D6FF, first().argb());
        settings.set(GYRO_REACH, 30.0);
        game.ticks(1);
        assertEquals(30, reach);
        available = false;
        game.ticks(1);
        empty();
        available = true;
        hit = null;
        game.ticks(1);
        empty();
        held.clear();
        int before = reads;
        game.ticks(3);
        assertEquals(before, reads);
    }

    @Test
    void discAndSphereAreOneShapeEach() {
        held.set(item("GYROKINETIC_WAND"));
        click("FIRE_VEIL_WAND");
        game.ticks(1);
        assertEquals(96, shapes().size(), "two rings by default");
        settings.set(VEIL_STYLE, "disc");
        settings.set(GYRO_STYLE, "sphere");
        assertEquals(List.of(new Shape.Round(new Vec3(0, 64.1, 0), 3.5, 0x7FFFA340, false),
                new Shape.Round(new Vec3(0, 64, 10), 10, 0xFF62D6FF, true)), shapes());
        feet = feet.add(2, 0, 0);
        hit = null;
        game.ticks(1);
        assertEquals(List.of(new Shape.Round(new Vec3(2, 64.1, 0), 3.5, 0x7FFFA340, false)), shapes());
        settings.set(VEIL_RADIUS, 5.0);
        assertEquals(5, ((Shape.Round) shapes().getFirst()).radius());
        now = now.plusMillis(6000);
        game.ticks(1);
        empty();
    }

    @Test
    void coveredManaLineKeepsEstimateAndSamplesEverySecondTick() {
        int idle = game.kernel().scheduler().pending();
        click("FIRE_VEIL_WAND");
        assertEquals(55L, values.get(FIRE_VEIL_TENTHS).orElseThrow());
        now = now.plusMillis(2000);
        game.ticks(1);
        assertEquals(55L, values.get(FIRE_VEIL_TENTHS).orElseThrow());
        game.ticks(1);
        assertEquals(35L, values.get(FIRE_VEIL_TENTHS).orElseThrow());
        assertFalse(values.get(FIRE_VEIL_CONFIRMED).orElseThrow());
        assertTrue(content(values).toString().contains("Maybe burning"));
        settings.set(CARD, false);
        assertEquals(io.github.maltenn.skyblockultimate.api.ui.Element.EMPTY, content(values));
        settings.set(VEIL_COLOR, "80112233");
        assertEquals(0x40112233, first().argb());
        now = now.plusMillis(3500);
        game.ticks(1);
        empty();
        assertTrue(casts.isEmpty());
        assertEquals(1, ends.size());
        assertEquals(idle, game.kernel().scheduler().pending());
    }

    @Test
    void safetyResetsAndDisable() {
        settings.set(HIDE_FLAMES, true);
        for (var mode : List.of("dungeon", "kuudra", "kuudras_hollow")) {
            location(mode);
            empty();
            click("FIRE_VEIL_WAND");
            assertFalse(hidden());
        }
        location("dynamic");
        empty();
        click("FIRE_VEIL_WAND");
        assertTrue(hidden());
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dynamic", null));
        empty();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"))));
        settings.set(COUNT, false);
        click("FIRE_VEIL_WAND");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m2B"))));
        empty();
        settings.set(COUNT, true);
        location("combat_3");
        click("FIRE_VEIL_WAND");
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b11"), false));
        empty();
        held.set(item("FIRE_VEIL_WAND"));
        game.kernel().events().post(new AbilityUsed("Fire Veil", 500));
        assertTrue(hidden());
        settings.set(VEIL_RADIUS, 5.0);
        assertEquals(5, first().from().x());
        settings.set(COUNT, false);
        assertFalse(game.session().mobs().wanted());
        settings.set(COUNT, true);
        held.set(item("GYROKINETIC_WAND"));
        game.ticks(1);
        assertEquals(96, shapes().size());
        settings.set(Setting.toggle("combat.ability_areas.enabled", true), false);
        game.kernel().features().refresh();
        empty();
        assertTrue(ends.isEmpty());
        click("FIRE_FREEZE_STAFF");
        assertEquals(32, shapes().size());
    }
}
