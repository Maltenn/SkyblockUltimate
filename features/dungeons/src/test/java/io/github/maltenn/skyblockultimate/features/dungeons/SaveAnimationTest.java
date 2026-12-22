package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static io.github.maltenn.skyblockultimate.features.dungeons.SaveAnimation.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.ItemFlourish.Request;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.alert.ClientOutput;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class SaveAnimationTest {
    private static final String MASK = "Your Bonzo's Mask saved your life!";
    private static final String WIND = "Second Wind Activated! Your Spirit Mask saved your life!";
    private static final String PET = "Your Phoenix Pet saved you from certain death!";
    private static final String EYE = "Your Remnant of the Eye saved you from certain death!";
    private static final String TOTEM = "minecraft:totem_of_undying";
    private static final Setting<Boolean> ENABLED = Setting.toggle("dungeons.save_animation.enabled", false);
    private final List<SoundChoice> sounds = new ArrayList<>();
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;
    @TempDir Path folder;

    private void start(boolean timer, boolean enabled) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("dungeons.save_animation"))
                        || timer && f.id().equals(Id.of("dungeons.invincibility"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only);
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().triggers().listen(Id.of("dungeon.save_animation"), events::add);
        game.services().setOutput(new ClientOutput() {
            public void chat(String text) { fail(text); }
            public void sound(Alerts.Sound cue) { sounds.add(SoundChoice.of(cue)); }
            public boolean play(SoundChoice choice, double volume, Path file) {
                sounds.add(choice);
                return true;
            }
        });
        if (enabled) settings.set(ENABLED, true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
    }

    @AfterEach
    void noErrors() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void expect(String line, String id, boolean worn) {
        game.accept(chat(line));
        assertEquals(new Request(id, TOTEM, worn, true, true), game.services().itemFlourish().take().orElseThrow());
    }

    private void quiet() {
        assertTrue(game.services().itemFlourish().take().isEmpty());
        assertTrue(sounds.isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    void offByDefault() {
        start(false, false);
        game.accept(chat(MASK));
        quiet();
    }

    @Test
    void allFourWithoutTimer() {
        start(false, true);
        game.accept(chat("Party > Someone: " + MASK));
        quiet();
        expect(MASK, "BONZO_MASK", false);
        expect(WIND, "SPIRIT_MASK", false);
        expect(PET, "PET:PHOENIX", false);
        expect(EYE, "REMNANT_OF_THE_EYE", false);
        assertEquals(List.of(Map.of("saver", "bonzo"), Map.of("saver", "spirit"),
                Map.of("saver", "phoenix"), Map.of("saver", "remnant")), events);
        assertEquals(Collections.nCopies(4, SoundChoice.parse("game:minecraft:item.totem.use 50%").orElseThrow()), sounds);
    }

    @Test
    void onlyMatchingHelmet() {
        start(false, true);
        var helmet = values.publish(SkyblockValues.ARMOR_HELMET);
        for (String id : List.of("STARRED_BONZO_MASK", "SPIRIT_MASK")) {
            helmet.set(ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"}"), id, List.of(), 1).orElseThrow());
            if (id.equals("SPIRIT_MASK")) {
                expect(MASK, "BONZO_MASK", false);
                expect(WIND, id, true);
            } else {
                expect("Your ⚚ Bonzo's Mask saved your life!", id, true);
            }
            now += 1000;
        }
    }

    @Test
    void individualSwitches() {
        start(false, true);
        Map.of(BONZO, MASK, SPIRIT, WIND, PHOENIX, PET, REMNANT, EYE).forEach((key, line) -> {
            settings.set(key, false);
            game.accept(chat(line));
            quiet();
            settings.reset(key);
        });
    }

    @Test
    void separateOutputs() {
        start(false, true);
        settings.set(ITEM, false);
        settings.set(SOUND, "none");
        game.accept(chat(MASK));
        assertEquals(new Request("BONZO_MASK", TOTEM, false, false, true), game.services().itemFlourish().take().orElseThrow());
        settings.set(ITEM, true);
        settings.set(PARTICLES, false);
        settings.set(SOUND, "bad sound spec");
        game.accept(chat(PET));
        assertEquals(new Request("PET:PHOENIX", TOTEM, false, true, false), game.services().itemFlourish().take().orElseThrow());
        assertTrue(sounds.isEmpty());
        settings.reset(SOUND);
        settings.set(ITEM, false);
        game.accept(chat(EYE));
        assertTrue(game.services().itemFlourish().take().isEmpty());
        assertEquals(1, sounds.size());
    }

    @Test
    void repeatsWithinOneSecond() {
        start(false, true);
        expect(MASK, "BONZO_MASK", false);
        game.accept(chat(MASK));
        now = 999;
        game.accept(chat(MASK));
        assertTrue(game.services().itemFlourish().take().isEmpty());
        assertEquals(1, events.size());
        assertEquals(1, sounds.size());
        now = 1000;
        expect(MASK, "BONZO_MASK", false);
    }

    @Test
    void availabilityFollowsHook() {
        start(false, true);
        assertEquals(Optional.of(false), values.get(AVAILABLE));
        game.services().itemFlourish().report(true);
        game.ticks(20);
        assertEquals(Optional.of(true), values.get(AVAILABLE));
    }

    @Test
    void sharedPatternsAndIndependentTimer() {
        start(true, true);
        var procs = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.saver_proc"), procs::add);
        expect(MASK, "BONZO_MASK", false);
        assertEquals(1, events.size());
        assertEquals(1, sounds.stream().filter(s -> s.name().equals("minecraft:item.totem.use")).count());
        assertEquals(1, game.alerts().stream().filter(a -> a.startsWith("title ")).count());
        expect(EYE, "REMNANT_OF_THE_EYE", false);
        assertEquals(1, procs.size());
        settings.set(Setting.toggle("dungeons.invincibility.enabled", true), false);
        game.kernel().features().refresh();
        expect(PET, "PET:PHOENIX", false);
        assertEquals(1, procs.size());
    }

    @Test
    void noReplayAcrossWarps() {
        start(false, true);
        expect(MASK, "BONZO_MASK", false);
        events.clear();
        sounds.clear();
        for (String mode : List.of("hub", "combat_3")) {
            game.warp("mini-" + mode, mode, "Apple", "12345678123412341234123456789012").ticks(25);
            quiet();
        }
        expect(EYE, "REMNANT_OF_THE_EYE", false);
        assertEquals(List.of(Map.of("saver", "remnant")), events);
        assertEquals(1, sounds.size());
    }
}
