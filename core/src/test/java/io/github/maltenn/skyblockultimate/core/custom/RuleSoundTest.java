package io.github.maltenn.skyblockultimate.core.custom;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.nio.file.Path;
import java.time.InstantSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RuleSoundTest {
    @Test void aFileNameWithOurWordsInIt() {
        var rule = RuleSpec.parse("x", "chat x do sound file:boss for icon heading.ogg 50% toast ok for 4");
        assertEquals("file:\"boss for icon heading.ogg\" 0.5", rule.soundChoice().orElseThrow().spec());
        assertEquals(4, rule.look().seconds());
        assertEquals("file:horn.wav", RuleSpec.parse("x", "chat x do sound file:horn.wav title a.ogg")
                .soundChoice().orElseThrow().spec());
    }

    @Test void soundActions() {
        var file = RuleSpec.parse("drop", "chat x do sound file:\"rare drop.ogg\" 70% cooldown 4");
        assertTrue(file.describe().contains("sound file:\"rare drop.ogg\" 0.7"));
        assertTrue(file.sound().isEmpty());
        assertEquals(4, file.cooldownSeconds());
        assertEquals("game:minecraft:block.note_block.chime 0.8 1.5",
                RuleSpec.parse("x", "chat x do sound game:block.note_block.chime 0.8 1.5 toast ok")
                        .soundChoice().orElseThrow().spec());
        assertEquals("none", RuleSpec.parse("x", "chat x do sound none").soundChoice().orElseThrow().spec());
    }

    @Test void persistence(@TempDir Path folder) {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        Alerts alerts = new Alerts() {
            public void title(String text, double seconds) {}
            public void chat(String text) {}
            public void sound(Sound cue) {}
        };
        var content = new CustomContent(thread, new ValueRegistry(thread), alerts, InstantSource.system(),
                (owner, action, error) -> fail(error), folder.resolve("custom.json"), Runnable::run, problem -> fail(problem));
        content.loadJson("{\"rules\":[{\"name\":\"old\",\"chatContains\":\"x\",\"sound\":\"bell\"}]}");
        assertEquals(Alerts.Sound.BELL, content.rules().getFirst().sound().orElseThrow());
        assertTrue(content.toJson().contains("\"sound\": \"bell\""));
        assertFalse(content.toJson().contains("sound_choice"));
        content.removeRule("old");
        content.putRule(RuleSpec.parse("new", "chat x do sound file:a.wav"));
        String json = content.toJson();
        assertTrue(json.contains("\"sound_choice\": \"file:a.wav\""));
        assertFalse(json.contains("\"sound\":"));
        content.loadJson(json);
        assertEquals(json, content.toJson());
    }
}
