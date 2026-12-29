package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Range;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.domain.chat.ChatChannel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatFold;
import io.github.maltenn.skyblockultimate.domain.chat.ChatPatterns;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.features.everyday.ChatFilters;
import io.github.maltenn.skyblockultimate.platform.capture.ChatFilterHook;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle.Tab;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChatStyleTest {
    private final List<GuiMessage> messages = new ArrayList<>();
    private final ChatStyle.View view = new ChatStyle.View() {
        @Override public List<GuiMessage> sbu$messages() { return messages; }
        @Override public void sbu$refresh() { }
        @Override public void sbu$show(GuiMessage message) { }
        @Override public int sbu$visibleLines() { return 0; }
        @Override public List<GuiMessage.Line> sbu$lines() { return List.of(); }
    };

    @BeforeEach
    void patterns() {
        var catalog = new PatternCatalog();
        ChatPatterns.register(catalog);
        ChatStyle.setCatalog(catalog);
        ChatStyle.reset();
    }

    /** Chat filter lists the switches, the chat's look reads them: the same ids and defaults on both sides. */
    @Test
    void theSystemTabSwitchesAreThoseOfChatFilter() {
        var listed = java.util.Map.of(ChatFold.SEPARATORS, ChatFilters.TAB_SEPARATORS, ChatFold.LOBBY, ChatFilters.TAB_LOBBY,
                ChatFold.ABILITY, ChatFilters.TAB_ABILITY, ChatFold.ADS, ChatFilters.TAB_ADS,
                ChatFold.SKY_MALL, ChatFilters.TAB_SKY_MALL, ChatFold.SACKS, ChatFilters.TAB_SACKS,
                ChatFold.TRAVEL, ChatFilters.TAB_TRAVEL, ChatFold.PRESENCE, ChatFilters.TAB_PRESENCE);
        for (ChatFold fold : ChatFold.values()) {
            assertEquals(listed.get(fold).id(), ChatStyle.foldSetting(fold).id());
            assertEquals(listed.get(fold).defaultValue(), ChatStyle.foldSetting(fold).defaultValue());
        }
    }

    @AfterEach
    void forget() {
        ChatStyle.setCatalog(null);
        ChatStyle.reset();
    }

    /** Profile icons are on by default, and most Ironman players have a guild rank behind the name. */
    @Test
    void aProfileIconLeavesTheLineInItsTab() {
        for (String line : List.of("Guild > [MVP+] Name [Em]: hi", "Officer > Name [Em]: hi", "Co-op > [VIP] Name: hi",
                "From [MVP+] Name: hi", "To Name: hi", "Party > Name: hi", "[264] [MVP+] Name: hi")) {
            var icon = new Insert(line.indexOf("Name") + 4, List.of(new Span(" ♲", 0xAAAAAA, false)), Optional.of("Ironman"));
            sameTabs(line, Decision.insert(List.of(icon)));
        }
    }

    @Test
    void theChosenOrderOfNameAndLevelLeavesTheLineInItsTab() {
        String line = "[264] [MVP+] Name: hi";
        sameTabs(line, Decision.layout(List.of(Range.keep(13, 17), Range.keep(0, 5, " "), Range.keep(17, line.length()))));
    }

    /** The short style of the Discord bridge drops the guild prefix. */
    @Test
    void aBridgedLineStaysGuildChat() {
        String line = "Guild > [MVP+] Bot: Name: hi";
        var shown = ChatFilterHook.replaced(Component.literal(line), line,
                Decision.styled(List.of(new Span("Discord > Name: hi", 0xFFFFFF, false)), line));
        assertEquals("Discord > Name: hi", shown.getString());
        assertEquals(ChatChannel.GUILD, ChatStyle.classify(shown).channel());
    }

    private static void sameTabs(String line, Decision change) {
        var server = Component.literal(line);
        var shown = ChatFilterHook.arriving(server, line, change);
        var expected = ChatStyle.classify(server);
        assertTrue(expected.channel() != ChatChannel.SYSTEM, line);
        for (var content : List.of(shown, Component.empty().append(shown).append("  ×2"))) {
            var kind = ChatStyle.classify(content);
            assertEquals(expected, kind, content.getString());
            for (Tab tab : Tab.values()) assertEquals(ChatStyle.in(tab, expected), ChatStyle.in(tab, kind));
        }
    }

    @Test
    void twoSalesInTheSameWordsKeepBothClicks() {
        add(sale("/viewauction a"));
        add(sale("/viewauction b"));
        assertEquals(2, messages.size());
        add(sale("/viewauction b"));
        assertEquals(2, messages.size());
        assertTrue(messages.getFirst().content().getString().endsWith("CLICK  ×2"));
    }

    private void add(Component content) {
        messages.addFirst(new GuiMessage(1, ChatStyle.merged(content, view, 1, true), null, null, null));
    }

    private static Component sale(String command) {
        return Component.literal("[Auction] Name bought Enchanted Book for 100,000 coins ").append(
                Component.literal("CLICK").withStyle(style -> style.withClickEvent(new ClickEvent.RunCommand(command))));
    }
}
