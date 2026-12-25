package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.SecretChime.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SecretChimeTest {
    private static final Vec3 P = new Vec3(0, 64, 0);
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final Set<String> muted = new HashSet<>();
    private final List<SoundChoice> played = new ArrayList<>();
    private long now = 10000;
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("dungeon.secret_chime"), events::add);
        game.services().setSounds(new Sounds() {
            public boolean available() { return true; }
            public boolean quietAvailable() { return true; }
            public Subscription watch(Set<String> ids) { return () -> {}; }
            public Subscription quiet(Map<String, Integer> rules) {
                muted.addAll(rules.keySet());
                return () -> muted.removeAll(rules.keySet());
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void start(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: 5s"))));
        now += 2000;
    }

    private void chest() {
        game.kernel().events().post(new BlockUsed("minecraft:chest", P, now));
    }

    // The harness's default output only accepts built-in cues.
    private void recordGameSounds() {
        game.services().setOutput(new ClientOutput() {
            public void chat(String text) {}
            public void sound(Alerts.Sound cue) { fail("Unexpected fallback " + cue); }
            public boolean play(SoundChoice choice, double volume, Path file) {
                played.add(choice);
                return true;
            }
        });
    }

    private void gain() {
        game.kernel().events().post(new ItemGained("SPIRIT_LEAP", "", "Spirit Leap", 1));
    }

    @Test
    void holdAndLeave() {
        recordGameSounds();
        start("F1");
        game.kernel().events().post(new ConnectionSample(now, 1000, null, null, null, null, null, null,
                null, List.of(400L), null, 0, false));
        chest();
        now += 500;
        game.ticks(2);
        assertTrue(events.isEmpty());
        now += 250;
        game.ticks(4);
        assertEquals(List.of(SoundChoice.parse("game:block.note_block.chime 80% 1.6").orElseThrow()), played);
        assertEquals("chest", values.get(LAST).orElseThrow());
        assertEquals(0L, values.get(CONFIRMED).orElseThrow());
        game.accept(new Facts.Location("hub1", "SKYBLOCK", null, "hub", null));
        assertTrue(values.get(COUNT).isEmpty());
        assertTrue(values.get(LAST).isEmpty());
    }

    @Test
    void silentAndDisabled() {
        start("F1");
        settings.set(ITEMS, false);
        gain();
        assertTrue(events.isEmpty());
        assertTrue(values.get(COUNT).isEmpty());
        settings.set(SOUND, "none");
        chest();
        gain();
        assertEquals(List.of(Map.of("count", 1L, "kind", "chest", "confirmed", "true")), events);
        assertEquals(1L, values.get(CONFIRMED).orElseThrow());
        assertTrue(game.alerts().isEmpty());
    }

    @Test
    void settleGapAndReset() {
        gain();
        start("F1");
        now -= 1000;
        gain();
        assertTrue(events.isEmpty());
        now += 1000;
        settings.set(ITEM_SOUND, "level_up");
        gain();
        game.kernel().events().post(new BlockUsed("minecraft:player_head", P, now));
        assertEquals(List.of("sound LEVEL_UP"), game.alerts());
        assertEquals(2, events.size());
        assertEquals(2L, values.get(COUNT).orElseThrow());
        start("F2");
        assertTrue(values.get(COUNT).isEmpty());
    }

    @Test
    void entranceAndRefusedClicks() {
        start("E");
        chest();
        game.accept(DungeonsTest.chat("That chest is locked!"));
        chest();
        game.accept(DungeonsTest.chat("This chest has already been searched!"));
        now += 500;
        game.ticks(2);
        assertTrue(events.isEmpty());
        game.accept(DungeonsTest.chat(SplitCues.OPEN.examples().getFirst()));
        gain();
        assertTrue(events.isEmpty());
    }

    @Test
    void bossAndScore() {
        recordGameSounds();
        settings.set(MUTE_CHEST, true);
        settings.set(MUTE_LEVER, true);
        assertTrue(muted.isEmpty());
        start("F1");
        assertEquals(Set.of("minecraft:block.chest.open", "minecraft:block.lever.click"), muted);
        game.accept(DungeonsTest.chat(SplitCues.ENTRY.examples().getFirst()));
        assertTrue(muted.isEmpty());
        gain();
        assertTrue(events.isEmpty());
        settings.set(IN_BOSS, true);
        gain();
        assertTrue(muted.isEmpty());
        assertEquals(1, events.size());
        game.accept(DungeonsTest.chat("Team Score: 287 (S)"));
        gain();
        assertEquals(1, events.size());
    }

    private void bat(double hp, String sound, int x) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(new Facts.SeenEntity(123,
                Facts.SeenEntity.BODY, "minecraft:bat", x, 64, 0, 1, 1, "", null, hp, hp))));
        game.kernel().events().post(new SoundHeard(sound, 1f, .1f, P.add(x, 0, 0), false, now));
    }

    @Test
    void deathOnly() {
        recordGameSounds();
        start("F1");
        bat(100, "minecraft:entity.bat.hurt", 1);
        bat(6, DEATH, 1);
        bat(100, DEATH, 9);
        assertTrue(events.isEmpty());
        bat(100, DEATH, 2);
        bat(100, DEATH, 2);
        assertEquals(1, events.size());
        bat(200, DEATH, 3);
        assertEquals(2, events.size());
    }

    @Test
    void refillFromSacksIsNoSecret() {
        recordGameSounds();
        start("F1");
        game.accept(new Facts.Chat(GameText.of("Moved 16 Spirit Leap from your Sacks to your inventory."), false));
        gain();
        assertTrue(events.isEmpty());
        now += 1000;
        gain();
        assertEquals(1, events.size());
        game.accept(new Facts.Chat(GameText.of("Moved 1,024 Decoy from your Sacks to your inventory."), false));
        gain();
        assertEquals(2, events.size());
    }
}
