package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Effect;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Inline;
import io.github.maltenn.skyblockultimate.core.alert.ChatLine;
import io.github.maltenn.skyblockultimate.platform.capture.ChatFilterHook;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class OwnChatTest {
    /** Click events read the game's registries. Whoever touches them first without this breaks every later test. */
    @BeforeAll
    static void registries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** The style of the first run with this text. */
    private static Style style(Component line, String text) {
        return line.<Style>visitUnbounded((style, run) -> run.contains(text) ? Optional.of(style) : Optional.empty(), Style.EMPTY)
                .orElseThrow(() -> new AssertionError(text + " is not one run of " + line));
    }

    private static String hover(Style style) {
        return ((HoverEvent.ShowText) style.getHoverEvent()).value().getString();
    }

    private static ChatLine of(String feature, String text) {
        return new ChatLine(feature, "", text, "", "", "");
    }

    @Test
    void theNameInFrontSaysWhoAndLeadsToTheSetting() {
        var line = OwnChat.component(of("garden.no_such_feature", "Pests can spawn"));
        assertEquals("[SBU] Pests can spawn", line.getString());
        var name = style(line, "[SBU]");
        assertTrue(hover(name).endsWith("\nClick for its settings"), hover(name));
        assertEquals(new ClickEvent.RunCommand("/sbu settings garden.no_such_feature"), name.getClickEvent());
        assertNull(style(line, "Pests").getClickEvent());
        assertNull(style(line, "Pests").getHoverEvent());
    }

    @Test
    void theModItselfHasNothingToOpen() {
        var line = OwnChat.component(ChatLine.mod("Copied"));
        assertEquals("[SBU] Copied", line.getString());
        assertNull(style(line, "[SBU]").getHoverEvent());
        assertNull(style(line, "[SBU]").getClickEvent());
    }

    @Test
    void aRuleOfThePlayerLeadsToTheRules() {
        var name = style(OwnChat.component(new ChatLine("", "My drops", "Nice", "", "", "")), "[SBU]");
        assertEquals("My drops\nYour own rule. Click to edit", hover(name));
        assertEquals(new ClickEvent.RunCommand("/sbu rule edit"), name.getClickEvent());
    }

    @Test
    void theHoverAndButtonOfTheFeatureStayTheirOwn() {
        var line = OwnChat.component(new ChatLine("garden.pests", "", "3 Coal missing", "From your list", "Fetch 3", "/sbu do 7"));
        assertEquals("[SBU] 3 Coal missing [Fetch 3]", line.getString());
        assertEquals("From your list", hover(style(line, "3 Coal")));
        assertEquals(new ClickEvent.RunCommand("/sbu do 7"), style(line, "[Fetch 3]").getClickEvent());
        assertTrue(OwnChat.named(style(line, "[SBU]")));
        assertFalse(OwnChat.named(style(line, "[Fetch 3]")));
        // A copy with the hover text is about the message.
        assertEquals(List.of("From your list", "Click to do it"), GameTexts.hovers(line));
    }

    @Test
    void theTooltipIsNotToldTwice() {
        var name = style(OwnChat.component(of("garden.pests", "x")), "[SBU]");
        assertSame(name, ClickTarget.with(name));
    }

    @Test
    void theNameSurvivesMarksInTheTextAndASavedChat() {
        var line = OwnChat.component(of("garden.pests", "Pests are **near** you"));
        var name = style(line, "[SBU]");
        var bold = ChatFilterHook.arriving(line, line.getString(), Decision.inline(List.of(new Inline(16, 24, 2, Effect.BOLD))));
        assertEquals("[SBU] Pests are near you", bold.getString());
        assertEquals(name.getClickEvent(), style(bold, "[SBU]").getClickEvent());
        assertEquals(name.getHoverEvent(), style(bold, "[SBU]").getHoverEvent());
        var json = ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE, line).getOrThrow().toString();
        var again = ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
        assertEquals(name.getClickEvent(), style(again, "[SBU]").getClickEvent());
        assertTrue(OwnChat.named(style(again, "[SBU]")));
    }

    /**
     * A new line in the player's chat has to say whose it is: a feature writes through its Alerts or Links, anything
     * else through {@link OwnChat}.
     */
    @Test
    void nothingElseWritesIntoTheChat() throws IOException {
        var careless = new TreeSet<String>();
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (var file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String text = Files.readString(file), name = file.getFileName().toString();
                if (name.equals("OwnChat.java")) continue;
                if (text.contains(".sendSystemMessage(") || text.contains("addClientSystemMessage(") || text.contains("displayClientMessage(")) {
                    careless.add(name + " writes by itself: use OwnChat");
                }
                if (text.contains("alerts().chat(") || text.contains("alerts.chat(") || text.contains("alerts().ruleChat(")) {
                    careless.add(name + " writes as nobody: use alerts().forFeature(id) or OwnChat.mod");
                }
            }
        }
        assertEquals(Set.of(), careless);
    }
}
