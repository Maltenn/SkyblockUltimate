package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.chat.ChatChannel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.domain.chat.ChatPatterns;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatBridgeTest {
    private ReplayHarness harness;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        settings = harness.kernel().services().get(Settings.class);
    }

    @AfterEach
    void checkErrors() {
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void displaysReplacementButReadersSeeOriginalAndRulesGetFullMessage() {
        var filter = harness.services().chatFilter();
        var values = harness.kernel().services().get(Values.class);
        var events = new ArrayList<Map<String, Object>>();
        harness.services().triggers().listen(ChatBridge.MESSAGE, events::add);
        var seen = new ArrayList<String>();
        harness.chat().on(Id.of("test"), BridgePatterns.GUILD_LINE, match -> seen.add(match.text()));
        String line = "Guild > [VIP] GuildBot [Bot]: Alex: hello";
        assertTrue(filter.decide(line).keeps());
        settings.set(ChatBridge.BOTS, "GuildBot");
        assertEquals("Guild > Discord [Alex]: hello", filter.decide(line).replacement().orElseThrow());
        assertEquals(java.util.Optional.of(line), filter.decide(line).hover());
        settings.set(ChatBridge.COLOUR, false);
        assertTrue(filter.decide(line).spans().isEmpty());
        assertEquals("Guild > Discord [Alex]: hello", filter.decide(line).replacement().orElseThrow());
        settings.set(ChatBridge.COLOUR, true);
        events.clear();
        settings.set(ChatBridge.BOTS, "GuildBot");
        filter.decide(line);
        harness.accept(new Facts.Chat(GameText.of(line), false));
        assertEquals(List.of(line), seen);
        assertEquals(List.of(Map.of("name", "Alex", "message", "hello", "bot", "GuildBot", "channel", "guild")), events);
        String message = "x".repeat(119) + "😀 end";
        filter.decide("Officer > GuildBot: Sam » " + message);
        assertEquals("Sam", values.get(ChatBridge.LAST_NAME).orElseThrow());
        assertEquals("x".repeat(119), values.get(ChatBridge.LAST_MESSAGE).orElseThrow());
        assertEquals(6L, values.get(ChatBridge.COUNT).orElseThrow());
        assertEquals(message, events.getLast().get("message"));
        assertEquals("officer", events.getLast().get("channel"));
        settings.set(Setting.toggle("everyday.chat_bridge.enabled", true), false);
        harness.kernel().features().refresh();
        assertTrue(filter.decide(line).keeps());
        assertTrue(values.get(ChatBridge.COUNT).isEmpty());
        assertTrue(values.get(ChatBridge.LAST_NAME).isEmpty());
        assertTrue(values.get(ChatBridge.LAST_MESSAGE).isEmpty());
        assertEquals(2, events.size());
    }

    @Test
    void defaultKeepsBothChannelsInGuildTab() {
        var catalog = new PatternCatalog();
        ChatPatterns.register(catalog);
        var classifier = new ChatClassifier(catalog);
        var filter = harness.services().chatFilter();
        settings.set(ChatBridge.BOTS, "Bot");
        for (String channel : List.of("Guild", "Officer")) {
            String line = channel + " > Bot: Big Alex.dev: hello";
            settings.set(ChatBridge.STYLE, "guild");
            var result = classifier.classify(filter.decide(line).replacement().orElseThrow());
            assertEquals(ChatChannel.GUILD, result.channel());
            assertTrue(result.fold().isEmpty());
            settings.set(ChatBridge.STYLE, "short");
            assertEquals(ChatChannel.SYSTEM, classifier.classify(filter.decide(line).replacement().orElseThrow()).channel());
        }
    }
}
