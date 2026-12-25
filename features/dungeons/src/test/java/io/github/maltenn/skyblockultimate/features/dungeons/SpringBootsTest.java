package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.SpringBoots.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.SpringCharge.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class SpringBootsTest {
    private static final String ENTRY = "[BOSS] Maxor: WELL! WELL! WELL! LOOK WHO'S HERE!";
    private static final String STORM = "[BOSS] Storm: Pathetic Maxor, just like expected.";
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> boots;
    private Settings settings;
    private Vec3 feet = new Vec3(0, 64, 0);
    private long now;
    private int watches;
    private final List<Alerts.Sound> sounds = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var id = Id.of("dungeons.spring_boots");
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(id)).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        boots = values.publish(SkyblockValues.ARMOR_BOOTS);
        game.services().setSounds(new Sounds() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                assertEquals(Set.of(PLING, LAUNCH, EAT), ids);
                watches++;
                return () -> watches--;
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.services().alerts().setOutput(new ClientOutput() {
            public void chat(String text) { fail(text); }
            public void sound(Alerts.Sound sound) {
                sounds.add(sound);
                game.kernel().events().post(new SoundHeard(PLING, 1, 1, feet, true, now));
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("dungeon");
        floor("F7");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String island) {
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, island, null));
    }

    private void floor(String floor) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("The Catacombs (" + floor + ")"))));
    }

    private void wear() {
        boots.set(new SkyblockItem("SPRING_BOOTS", Optional.empty(), "", List.of(), 1, Optional.empty(),
                "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
        assertEquals(1, watches);
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private void play(String id) {
        game.kernel().events().post(new SoundHeard(id, 1, 1, feet, false, now));
    }

    private void charge(int count) {
        for (int i = 0; i < count; i++) play(PLING);
    }

    private void advance(long millis) {
        now += millis;
        game.ticks(1);
    }

    private void jump(double blocks) {
        play(LAUNCH);
        feet = feet.add(0, blocks, 0);
        advance(50);
        feet = feet.add(0, -blocks, 0);
        advance(50);
    }

    private List<Map<String, Object>> listen(String event) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.spring_" + event), events::add);
        return events;
    }

    private void hidden() { assertSame(Element.EMPTY, SpringCard.content(values)); }

    @Test
    void equipmentAndTimeout() {
        charge(1);
        hidden();
        assertEquals(0, watches);
        wear();
        hidden();
        charge(2);
        assertTrue(values.get(CHARGING).orElseThrow());
        assertEquals(2L, values.get(STEPS).orElseThrow());
        assertFalse(values.get(READY).orElseThrow());
        assertTrue(values.get(HEIGHT).isEmpty());
        assertTrue(SpringCard.content(values).toString().contains("Charge 2"));
        settings.set(HUD, false);
        hidden();
        settings.set(HUD, true);
        advance(300);
        settings.set(GAP_MS, 300L);
        assertFalse(values.get(CHARGING).orElseThrow());
        advance(999);
        assertNotSame(Element.EMPTY, SpringCard.content(values));
        advance(1);
        hidden();
        charge(2);
        boots.clear();
        assertEquals(0, watches);
        assertTrue(values.get(STEPS).isEmpty());
        advance(1000);
        hidden();
    }

    @Test
    void onlyCrossingsDuringMaxor() {
        var calls = listen("ready");
        wear();
        charge(5);
        chat(ENTRY);
        charge(1);
        assertTrue(game.alerts().isEmpty());
        assertTrue(SpringCard.content(values).toString().contains("For the crystals"));
        play(EAT);
        charge(6);
        assertEquals(List.of("title Boots ready"), game.alerts());
        assertTrue(sounds.isEmpty());
        assertTrue(values.get(READY).orElseThrow());
        chat(STORM);
        play(EAT);
        charge(5);
        assertFalse(values.get(WINDOW).orElseThrow());
        assertNotSame(Element.EMPTY, SpringCard.content(values));
        assertEquals(List.of(Map.of("steps", 5L)), calls);
        assertEquals(1, game.alerts().size());
    }

    @Test
    void bossAndNever() {
        floor("M7");
        wear();
        settings.set(ALERT_WHERE, "boss");
        settings.set(SOUND, true);
        chat(ENTRY);
        chat(STORM);
        charge(5);
        assertEquals(List.of(Alerts.Sound.PING), sounds);
        assertEquals(5L, values.get(STEPS).orElseThrow());
        play(EAT);
        settings.set(ALERT_WHERE, "never");
        charge(5);
        play(EAT);
        settings.set(ALERT_WHERE, "boss");
        chat(" ☠ Defeated Necron in 6m 23s");
        charge(5);
        assertEquals(1, sounds.size());
    }

    @Test
    void heightsAndRecords() {
        var jumps = listen("jump");
        var records = listen("record");
        var calls = listen("ready");
        wear();
        charge(3);
        jump(18.5);
        assertEquals(18.5, values.get(LAST_JUMP).orElseThrow());
        var fields = Map.of("steps", 3L, "height", 18.5);
        assertEquals(List.of(fields), jumps);
        assertEquals(jumps, records);
        settings.set(READY_HEIGHT, 18L);
        settings.set(TITLE, false);
        chat(ENTRY);
        charge(3);
        assertEquals(List.of(fields), calls);
        assertTrue(game.alerts().isEmpty());
        assertTrue(SpringCard.content(values).toString().contains("18.5 blocks"));
        assertEquals(18.5, values.get(HEIGHT).orElseThrow());
        jump(12);
        assertEquals(2, jumps.size());
        assertEquals(1, records.size());
        charge(3);
        assertEquals(18.5, values.get(HEIGHT).orElseThrow());
        settings.set(FORGET, true);
        assertFalse(settings.get(FORGET));
        assertTrue(values.get(HEIGHT).isEmpty());
        assertFalse(values.get(READY).orElseThrow());
    }

    @Test
    void profileReload() {
        String first = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(first);
        wear();
        charge(2);
        jump(6);
        chat("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17");
        charge(2);
        assertTrue(values.get(HEIGHT).isEmpty());
        chat(first);
        charge(2);
        assertEquals(6.0, values.get(HEIGHT).orElseThrow());
    }

    @Test
    void unknownFloorAndImmediateMarkChange() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        wear();
        chat(ENTRY);
        assertTrue(values.get(WINDOW).orElseThrow());
        charge(2);
        settings.set(READY_STEPS, 2L);
        assertTrue(values.get(READY).orElseThrow());
        assertTrue(game.alerts().isEmpty());
        play(EAT);
        charge(2);
        assertEquals(List.of("title Boots ready"), game.alerts());
    }

    @Test
    void launchAtDeadlineBeforeNextTickCannotRecord() {
        wear();
        charge(3);
        now += 700;
        jump(12);
        assertTrue(values.get(LAST_JUMP).isEmpty());
        assertTrue(values.get(STEPS).isEmpty());
        charge(1);
        assertEquals(1L, values.get(STEPS).orElseThrow());
    }

    @Test
    void wrongFloorAndWorldChange() {
        wear();
        floor("F5");
        chat(ENTRY);
        charge(5);
        assertTrue(game.alerts().isEmpty());
        game.accept(new Facts.Location("m78CK", "SKYBLOCK", null, "dungeon", null));
        // Same-island transfers reach features on the first fresh connection sample.
        game.accept(new Facts.Network(1000, 1000, null, null, null, null, null, 20L, 1000L, List.of(), null, 0));
        cleared();
    }

    @Test
    void islandExitDuringJump() {
        wear();
        chat(ENTRY);
        charge(2);
        play(LAUNCH);
        location("hub");
        assertEquals(0, watches);
        charge(5);
        cleared();
    }

    @Test
    void disableDuringCharge() {
        wear();
        charge(2);
        jump(10);
        charge(1);
        settings.set(Setting.toggle("dungeons.spring_boots.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(0, watches);
        cleared();
    }

    private void cleared() {
        feet = feet.add(0, 12, 0);
        advance(100);
        hidden();
        advance(3000);
        for (var key : List.of(CHARGING, STEPS, HEIGHT, READY, LAST_JUMP, WINDOW)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
    }

    @Test
    void anotherFeaturesPingIsNoCharge() {
        wear();
        // Sounds of the interface are relative. The game server never sends those.
        game.kernel().events().post(new SoundHeard(PLING, 2, 1, new Vec3(0, 0, 0), true, now));
        hidden();
        charge(1);
        game.kernel().events().post(new SoundHeard(PLING, 2, 1, new Vec3(0, 0, 0), true, now));
        assertEquals(1L, values.get(SpringBoots.STEPS).orElseThrow());
    }
}
