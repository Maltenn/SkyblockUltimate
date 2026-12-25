package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.world.SoundQuietRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MuteSoundsTest {
    private static final String BAT = "minecraft:entity.bat.ambient";
    private static final String PLING = "minecraft:block.note_block.pling";
    @TempDir Path folder;
    private final SoundQuietRegistry rules = new SoundQuietRegistry();
    private long now = 5_000_000;
    private ReplayHarness game;
    private Settings settings;
    private EditList opened;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setSounds(new Sounds() {
            @Override public boolean available() { return true; }
            @Override public boolean quietAvailable() { return true; }
            @Override public Subscription watch(Set<String> ids) { return () -> {}; }
            @Override public Subscription quiet(Level level) { return rules.add(level); }
        });
        game.services().installListEditor(list -> {
            opened = list;
            return true;
        });
        settings = game.kernel().settings();
        on("hub");
    }

    private void on(String mode) {
        game.warp("mini" + mode, mode, "Apple", "00000000-0000-0000-0000-000000000001");
    }

    private void hear(String id, double pitch, boolean relative) {
        game.kernel().events().post(new SoundHeard(id, (float) pitch, 1, new Vec3(0, 70, 0), relative, now));
        now += 1000;
    }

    private List<String> open() {
        assertTrue(game.services().modCommands().run("mute").done());
        return opened.entries().stream().map(EditList.Entry::name).toList();
    }

    private String first() { return opened.entries().getFirst().id(); }

    private EditList.Field field(String id) {
        return opened.entries().getFirst().fields().stream().filter(f -> f.id().equals(id)).findFirst().orElseThrow();
    }

    @Test
    void theLastSoundIsOnTopAndMutedInOneStep() {
        hear(PLING, 1, false);
        hear(BAT, 0.9, false);
        hear(BAT, 1.1, false);
        hear("minecraft:ui.button.click", 1, true);
        assertEquals(List.of("Bat ambient", "Note block pling"), open());
        assertEquals("2 s ago · 2 times", opened.entries().getFirst().detail());
        assertFalse(opened.removable(first()));
        assertEquals("", settings.get(MuteSounds.RULES));

        opened.set(first(), "level", "0");
        assertEquals(0, rules.gain(BAT, 1, 0.9f));
        assertEquals(1, rules.gain(PLING, 1, 1f));
        assertEquals("Muted · 2 s ago · 2 times", opened.entries().getFirst().detail());
        // Turned-down ones come first from now on, and a sound muted as a whole is not listed twice.
        hear(PLING, 1, false);
        assertEquals(List.of("Bat ambient", "Note block pling"), open());
        opened.remove(first());
        assertEquals(1, rules.gain(BAT, 1, 0.9f));
        assertEquals("", settings.get(MuteSounds.RULES));
        assertEquals(List.of(), game.errors());
    }

    @Test
    void theNewLevelIsHeardAtOnce() {
        var played = new java.util.ArrayList<String>();
        var heard = new HeardSounds();
        heard.hear(new SoundHeard(PLING, 1.5f, 1, new Vec3(0, 70, 0), false, now), "hub");
        var list = new MuteList(settings, heard.recent(now), now, choice -> played.add(choice.spec()));
        String id = list.entries().getFirst().id();
        list.set(id, "level", "25");
        list.set(id, "island", "hub");
        list.set(id, "level", "0");
        assertEquals(List.of("game:" + PLING + " 0.25 1.5"), played);
        // Sounds of a resource pack may have a path.
        id = list.add(Map.of("sound", "pack:mob/growl"));
        list.set(id, "level", "50");
        assertEquals("game:pack:mob/growl 0.5", played.getLast());
    }

    @Test
    void onePitchOnOneIsland() {
        hear(PLING, 2, false);
        hear(PLING, 1.4920635, false);
        open();
        assertEquals(List.of("Every", "1.49", "2.00"), field("pitch").options().stream().map(EditList.Option::name).toList());
        assertEquals(List.of("Everywhere", "Hub"), field("island").options().stream().map(EditList.Option::name).toList());
        opened.set(first(), "level", "25");
        opened.set(first(), "pitch", field("pitch").options().get(1).value());
        opened.set(first(), "island", "hub");
        assertEquals(.25f, rules.gain(PLING, 1, 1.4920635f));
        assertEquals(1, rules.gain(PLING, 1, 2f));
        // The rest of the sound stays to choose from.
        assertEquals(List.of("Note block pling", "Note block pling"), open());
        on("garden");
        assertFalse(rules.adjusting());
        on("hub");
        assertEquals(.25f, rules.gain(PLING, 1, 1.4920635f));
    }

    @Test
    void whatWasHeardSurvivesAWarpButNotTenMinutes() {
        hear(BAT, 1, false);
        on("dynamic");
        hear(PLING, 1, false);
        assertEquals(List.of("Note block pling", "Bat ambient"), open());
        now += HeardSounds.FORGET;
        assertEquals(List.of(), open());
        for (int i = 0; i < 100; i++) hear("minecraft:entity.test" + i, 1, false);
        for (int i = 0; i < 10; i++) hear(BAT, 1 + i / 10.0, false);
        assertEquals(HeardSounds.MOST, open().size());
        assertEquals(HeardSounds.PITCHES + 1, field("pitch").options().size());
    }

    @Test
    void namesTypedByHandAndDamagedSaves() {
        open();
        opened.add(Map.of("sound", " Entity.Bat.Ambient "));
        assertEquals(BAT + "|||0", settings.get(MuteSounds.RULES));
        assertThrows(IllegalArgumentException.class, () -> opened.add(Map.of("sound", "")));
        assertThrows(IllegalArgumentException.class, () -> opened.add(Map.of("sound", "a bat")));
        assertEquals("Bat ambient · Muted", game.services().modCommands().run("mute list").text());
        settings.set(MuteSounds.RULES, "x;||||;" + BAT + "|high||0;" + BAT + "|NaN||0;" + BAT + "||hub|150;" + PLING + "|1.5|hub|10");
        assertEquals(1, rules.gain(BAT, 1, 1f));
        assertEquals(.1f, rules.gain(PLING, 1, 1.5f));
        assertEquals(List.of("Note block pling"), open());
        assertTrue(game.services().modCommands().run("mute reset").text().endsWith("/sbu mute reset confirm"));
        assertTrue(rules.adjusting(), "asks first");
        assertTrue(game.services().modCommands().run("mute reset confirm").done());
        assertFalse(rules.adjusting());
        assertFalse(game.services().modCommands().run("mute loud").done());
    }

    @Test
    void theEditorNeverHoldsMoreThanFits() {
        open();
        for (int i = 0; i < SoundRule.MOST; i++) opened.add(Map.of("sound", "entity.test" + i));
        assertThrows(IllegalArgumentException.class, () -> opened.add(Map.of("sound", "entity.more")));
        assertEquals(SoundRule.MOST, SoundRule.parse(settings.get(MuteSounds.RULES)).size());
        assertEquals(SoundRule.MOST, new MuteList(settings, _ -> {}).entries().size());
    }
}
