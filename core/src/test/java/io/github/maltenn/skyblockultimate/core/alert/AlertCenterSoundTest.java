package io.github.maltenn.skyblockultimate.core.alert;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.Alerts.Sound;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary.Mode;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary.SoundSetup;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.TickScheduler;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AlertCenterSoundTest {
    @Test void scopedAndFallback() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var scheduler = new TickScheduler(thread, (id, action, error) -> fail(error));
        var values = new ValueRegistry(thread);
        var output = new ArrayList<String>();
        var problems = new ArrayList<String>();
        var center = new AlertCenter(thread, values, scheduler.scopedTo(Id.of("test")), null, Runnable::run, problems::add);
        center.setOutput(new ClientOutput() {
            public void sound(Sound cue) { output.add(cue.name()); }
            public void chat(String text) { output.add(text); }
        });
        center.configure(new SoundSetup(Mode.NORMAL, 1, Map.of(
                "dungeons.quiz", SoundChoice.of(Sound.RARE),
                "cue:warning", SoundChoice.parse("game:unknown").orElseThrow(),
                "cue:bell", SoundChoice.parse("file:gone").orElseThrow())));
        var view = center.forFeature(Id.of("dungeons.quiz"));
        view.title("hello", 2);
        assertEquals("hello", values.get(AlertCenter.TITLE).orElseThrow());
        view.chat("hi");
        center.chat("again");
        view.sound(Sound.BELL);
        center.sound(Sound.BELL);
        center.sound(Sound.BELL);
        center.sound(Sound.WARNING);
        assertEquals(List.of("[SBU] hi", "[SBU] again", "RARE", "BELL", "BELL", "WARNING"), output);
        assertEquals(2, problems.size());
    }

    @Test void previewIgnoresRoutesAndModeAndStopsTheOneBefore() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var scheduler = new TickScheduler(thread, (id, action, error) -> fail(error));
        var center = new AlertCenter(thread, new ValueRegistry(thread), scheduler.scopedTo(Id.of("test")));
        var output = new ArrayList<String>();
        center.setOutput(new ClientOutput() {
            public void sound(Sound cue) { fail("No fallback in a preview"); }
            public void chat(String text) {}
            public void stopPreview() { output.add("stop"); }
            public boolean preview(SoundChoice choice, double volume, Path file, Runnable failed) {
                output.add(choice.name() + "@" + volume);
                return !choice.name().contains("unknown");
            }
        });
        center.configure(new SoundSetup(Mode.OFF, 0.5, Map.of("cue:bell", SoundChoice.of(Sound.RARE))));
        var failed = new ArrayList<String>();
        center.preview(SoundChoice.parse("bell 0.5").orElseThrow(), () -> failed.add("bell"));
        center.preview(SoundChoice.parse("none").orElseThrow(), () -> failed.add("none"));
        center.preview(SoundChoice.parse("game:unknown").orElseThrow(), () -> failed.add("game"));
        center.preview(SoundChoice.parse("file:gone").orElseThrow(), () -> failed.add("file"));
        assertEquals(List.of("stop", "bell@0.25", "stop", "stop", "minecraft:unknown@0.5", "stop"), output);
        assertEquals(List.of("game", "file"), failed);
    }

    @Test void asynchronousFailureAndDisabledDevice(@TempDir Path root) throws Exception {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var scheduler = new TickScheduler(thread, (id, action, error) -> fail(error));
        var problems = new ArrayList<String>();
        var center = new AlertCenter(thread, new ValueRegistry(thread), scheduler.scopedTo(Id.of("test")),
                root, Runnable::run, problems::add);
        var path = Files.createFile(Files.createDirectory(root.resolve("sounds")).resolve("drop.wav"));
        var calls = new ArrayList<String>();
        class Device implements ClientOutput {
            Runnable failure;
            boolean available = true;
            public void chat(String text) {}
            public void sound(Sound cue) { fail("Expected volume-aware fallback"); }
            public boolean filesAvailable() { return available; }
            public boolean play(SoundChoice choice, double volume, Path file) {
                calls.add(choice.spec() + "@" + volume);
                return true;
            }
            public boolean play(SoundChoice choice, double volume, Path file, Runnable started, Runnable failed) {
                if (file == null) return ClientOutput.super.play(choice, volume, null, started, failed);
                assertEquals(path, file);
                failure = failed;
                return play(choice, volume, file);
            }
        }
        var device = new Device();
        center.setOutput(device);
        center.configure(new SoundSetup(Mode.NORMAL, 0.5, Map.of(
                "rule:drop", SoundChoice.parse("file:drop.wav 60%").orElseThrow())));
        center.pollSounds();
        center.play("rule:drop", SoundChoice.of(Sound.RARE));
        device.available = false;
        device.failure.run();
        assertFalse(center.filesAvailable());
        center.play("rule:drop", SoundChoice.of(Sound.RARE));
        assertEquals(List.of("file:drop.wav 0.6@0.3", "rare@0.5", "rare@0.5"), calls);
        assertEquals(List.of("Sound unavailable: drop.wav"), problems);
    }

    @Test void legacyAlerts() {
        var sounds = new ArrayList<Sound>();
        Alerts plain = new Alerts() {
            public void title(String text, double seconds) {}
            public void chat(String text) {}
            public void sound(Sound cue) { sounds.add(cue); }
        };
        for (String spec : List.of("bell", "game:test", "file:a", "none")) plain.play(SoundChoice.parse(spec).orElseThrow());
        assertEquals(List.of(Sound.BELL, Sound.PING, Sound.PING), sounds);
    }
}
