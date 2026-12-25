package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FishMuteTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.mute.enabled", false);
    private static final String PARROT = "minecraft:entity.parrot.ambient";
    private static final String GIFT = "minecraft:item.totem.use";
    private int reads;
    private final List<Sounds.Exact> requests = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private int open;
    private boolean ready = true;
    private long stopped = 50;

    @BeforeEach
    void start(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> f.id().equals(Id.of("fishing.mute"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, modules.toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
    }

    private final Sounds fake = new Sounds() {
        @Override public boolean available() { return true; }
        @Override public Subscription watch(Set<String> ids) { throw new AssertionError(); }
        @Override public boolean quietAvailable() { return ready; }
        @Override public long quieted(Set<String> ids) {
            reads++;
            assertFalse(ids.isEmpty());
            return stopped;
        }
        @Override public Subscription quiet(Sounds.Exact rule) {
            requests.add(rule);
            open++;
            return () -> open--;
        }
    };

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String island) {
        game.services().setSounds(fake);
        enable(true);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void enable(boolean enabled) {
        game.kernel().settings().set(ENABLED, enabled);
        game.kernel().features().refresh();
    }

    private void zone(String area) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + area))));
    }

    @Test
    void zonesAndSettingsReplaceOnlyChangedRules() {
        location("foraging_2");
        assertEquals(0, open);
        zone("Dragon's Lair");
        assertEquals(1, open);
        zone("Murkwater Depths");
        game.kernel().settings().set(FishMute.GAP, 7L);
        assertEquals(1, requests.size());
        game.kernel().settings().set(FishMute.JADE, "thin");
        assertEquals(7000, requests.getLast().gapMs());
        zone("Village");
        assertEquals(0, open);
        game.kernel().settings().set(FishMute.ZONES, "Other, Village ");
        assertEquals(1, open);
        location("hub");
        assertEquals(0, open);
    }

    /** Gap by sound id of the last rules asked for. */
    private Map<String, Integer> last(int rules) {
        return requests.subList(requests.size() - rules, requests.size()).stream()
                .collect(Collectors.toMap(rule -> rule.ids().iterator().next(), Sounds.Exact::gapMs));
    }

    @Test
    void petAndTravel() {
        location("winter");
        assertEquals(Map.of(GIFT, 0), last(1));
        var pet = values.publish(ValueKey.of("pet.name", String.class));
        pet.set("Dolphin");
        assertEquals(2, open);
        assertEquals(Map.of(GIFT, 0, PARROT, 3000), last(2));
        pet.set("Lvl 90 Dolphin");
        assertEquals(3, requests.size());
        location("fishing_1");
        assertEquals(1, open);
        assertEquals(Map.of(PARROT, 3000), last(1));
        pet.clear();
        assertEquals(0, open);
        pet.set("Dolphin");
        location("garden");
        assertEquals(0, open);
    }

    @Test
    void castQuietsOtherPlayersDolphins() {
        location("hub");
        assertEquals(0, open);
        values.publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        assertEquals(Map.of(PARROT, 3000), last(1));
        location("crimson_isle");
        assertEquals(0, open, "a new server starts without a cast");
    }

    @Test
    void countsAtOneSecondAndOnClose() {
        location("winter");
        stopped += 4;
        game.ticks(19);
        assertEquals(1, reads);
        game.ticks(1);
        assertEquals(4L, values.get(FishMute.MUTED).orElseThrow());
        stopped++;
        location("hub");
        assertEquals(5L, values.get(FishMute.TOTAL).orElseThrow());
        int idle = reads;
        stopped += 10;
        game.ticks(40);
        assertEquals(idle, reads);
        location("winter");
        assertEquals(5L, values.get(FishMute.MUTED).orElseThrow());
    }

    @Test
    void offByDefaultAndClosesWhenDisabled() {
        game.services().setSounds(fake);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "winter", null));
        assertTrue(requests.isEmpty());
        enable(true);
        assertEquals(1, open);
        enable(false);
        assertEquals(0, open);
    }

    @Test
    void idleHookHealthDoesNotPollCounts() {
        location("hub");
        ready = false;
        game.ticks(20);
        assertFalse(values.get(FishMute.AVAILABLE).orElseThrow());
        assertEquals(0, reads);
    }

    @Test
    void hookHealth() {
        ready = false;
        location("winter");
        assertFalse(values.get(FishMute.AVAILABLE).orElseThrow());
        assertFalse(values.get(FishMute.ACTIVE).orElseThrow());
        ready = true;
        game.ticks(20);
        assertTrue(values.get(FishMute.AVAILABLE).orElseThrow());
        assertTrue(values.get(FishMute.ACTIVE).orElseThrow());
    }
}
