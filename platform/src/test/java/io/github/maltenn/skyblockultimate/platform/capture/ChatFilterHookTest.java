package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.ChatFilter.*;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

class ChatFilterHookTest {
    @Test void compactOnlyExactConsecutiveLinesAndKeepOriginalsOnHover() {
        var decision = Decision.compact(List.of("first", "last"), "summary");
        var messages = new java.util.ArrayList<net.minecraft.client.multiplayer.chat.GuiMessage>();
        for (String line : List.of("last", "unexpected", "first", "older"))
            messages.add(new net.minecraft.client.multiplayer.chat.GuiMessage(1, Component.literal(line), null, null, null));
        assertFalse(ChatFilterHook.compact(messages, decision));
        assertEquals(4, messages.size());
        messages.remove(1);
        assertTrue(ChatFilterHook.compact(messages, decision));
        assertEquals(2, messages.size());
        var summary = messages.getFirst().content();
        assertEquals("summary", summary.getString());
        assertEquals("first\nlast", ((HoverEvent.ShowText) summary.getStyle().getHoverEvent()).value().getString());
    }

    /** "Blank and separator lines" hides them before they reach the chat. The rest of the block still folds. */
    @Test
    void aBlockFoldsWithoutTheSeparatorsAnotherFilterHid() {
        String border = "▬".repeat(64);
        var decision = Decision.compact(List.of(border, "  LOOT", "", "    Opal", border), "summary", () -> {});
        var messages = new java.util.ArrayList<net.minecraft.client.multiplayer.chat.GuiMessage>();
        for (String line : List.of(border, "    Opal", "  LOOT", "older"))
            messages.add(new net.minecraft.client.multiplayer.chat.GuiMessage(1, Component.literal(line), null, null, null));
        messages.add(2, new net.minecraft.client.multiplayer.chat.GuiMessage(1, Component.literal("From Name: hi"), null, null, null));
        assertFalse(ChatFilterHook.compact(messages, decision));
        assertEquals(5, messages.size());
        messages.remove(2);
        assertTrue(ChatFilterHook.compact(messages, decision));
        assertEquals(List.of("summary", "older"), messages.stream().map(m -> m.content().getString()).toList());
        assertEquals("  LOOT\n    Opal\n" + border,
                ((HoverEvent.ShowText) messages.getFirst().content().getStyle().getHoverEvent()).value().getString());
    }

    @Test
    void theStashFoldsWithoutTheBlankLineAnotherFilterHid() {
        var lines = List.of("", "You have 3 items stashed away!", "(This totals 1 type of item stashed!)", ">>> CLICK HERE");
        var recent = new Component[4];
        var history = new java.util.ArrayList<net.minecraft.client.multiplayer.chat.GuiMessage>();
        for (int i = 0; i < 4; i++) {
            recent[i] = Component.literal(lines.get(3 - i));
            history.add(new net.minecraft.client.multiplayer.chat.GuiMessage(1, recent[i], null, null, null));
        }
        assertEquals(4, ChatFolds.rows(history, recent, lines));
        history.set(3, new net.minecraft.client.multiplayer.chat.GuiMessage(1, Component.literal("older"), null, null, null));
        assertEquals(3, ChatFolds.rows(history, recent, lines));
        history.remove(1);
        assertEquals(0, ChatFolds.rows(history, recent, lines));
    }

    @Test
    void aShortenedLineKeepsWhatItsClickDid() {
        var click = new ClickEvent.RunCommand("/viewauction 1");
        var message = Component.literal("§6[Auction] §aName §ebought Hat for §62,650,000 coins ")
                .append(Component.literal("§lCLICK").withStyle(style -> style.withClickEvent(click)));
        var result = ChatFilterHook.styled(message, Decision.styled(List.of(
                new Span("[Auction] Name bought Hat for ", 0xFFFFFF, false), new Span("2.65M", 0xFFAA00, false),
                new Span(" coins CLICK", 0xFFFFFF, false)), "original"));
        assertEquals("[Auction] Name bought Hat for 2.65M coins CLICK", result.getString());
        for (var part : result.getSiblings())
            assertEquals(part.getString().equals("CLICK") ? click : null, part.getStyle().getClickEvent());
        assertEquals("CLICK", result.getSiblings().getLast().getString());
    }

    @Test
    void foldingRequiresOneOriginalActionAcrossTheWholeLink() {
        var click = new ClickEvent.SuggestCommand("/example");
        var style = Style.EMPTY.withClickEvent(click).withHoverEvent(new HoverEvent.ShowText(Component.literal("hint")));
        for (String colour : List.of("3", "6", "3")) {
            var message = Component.literal("§f                §" + colour + "§l>>> ")
                    .append(Component.literal("§" + colour + "§lCLICK ").setStyle(style))
                    .append(Component.literal("HERE").setStyle(style)).append("§b to pick them up! §3§l<<<");
            var summary = ChatFolds.summary(message, "CLICK HERE", "Stash");
            assertSame(click, summary.getStyle().getClickEvent());
            assertSame(style.getHoverEvent(), summary.getStyle().getHoverEvent());
        }
        assertNull(ChatFolds.summary(Component.literal("CLICK HERE"), "CLICK HERE", "Stash"));
        var partial = Component.empty().append(Component.literal("CLICK").setStyle(style)).append(" HERE");
        assertNull(ChatFolds.summary(partial, "CLICK HERE", "Stash"));
    }

    @Test
    void boldUsesTheCurrentChatFontWithoutChangingNeighboursOrEvents() {
        var source = Style.EMPTY.withColor(0x123456)
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("details")));
        var action = source.withClickEvent(new ClickEvent.SuggestCommand("/party "));
        var message = Component.literal("x **").setStyle(source)
                .append(Component.literal("x界x").setStyle(action)).append("**");
        var decision = Decision.inline(List.of(new Inline(2, 9, 2, Effect.BOLD)));
        var medium = UiFonts.font(TextStyle.MEDIUM, UiFonts.guiScale());
        for (boolean smooth : List.of(true, false, true)) {
            var drawn = ChatFilterHook.decorate(message, message.getString(), decision, smooth);
            var parts = drawn.getSiblings();
            var plain = parts.getFirst().getStyle();
            var bold = parts.getLast().getStyle();
            String detail = "smooth=" + smooth + " " + drawn.getString() + " plain=" + plain + " bold=" + bold;
            assertEquals("x x界x", drawn.getString(), detail);
            assertEquals(source, plain, detail);
            assertEquals(smooth ? action.withBold(true).withFont(medium) : action.withBold(true), bold, detail);
            if (smooth) {
                assertEquals(bold, parts.get(1).getStyle(), detail);
                var fallback = parts.get(2);
                assertEquals("界", fallback.getString(), detail);
                assertTrue(fallback.getStyle().isBold(), detail);
                assertNotEquals(medium, fallback.getStyle().getFont(), detail);
                assertNotEquals(FontDescription.DEFAULT, fallback.getStyle().getFont(), detail);
            }
        }
        var custom = action.withFont(UiFonts.font(TextStyle.BODY, 2));
        var other = Component.literal("x **").append(Component.literal("x界x").setStyle(custom)).append("**");
        var drawn = ChatFilterHook.decorate(other, other.getString(), decision, true);
        assertEquals(custom.withBold(true), drawn.getSiblings().getLast().getStyle());
    }

    @Test
    void boldKeepsServerIconsInTheServersFont() {
        // Hypixel's private-use icons exist only in the default font, through its resource pack.
        var decision = Decision.inline(List.of(new Inline(0, 7, 2, Effect.BOLD)));
        var parts = ChatFilterHook.decorate(Component.literal("**x\uE010界**"), "**x\uE010界**", decision, true).getSiblings();
        assertEquals(List.of("x", "\uE010", "界"), parts.stream().map(Component::getString).toList());
        assertEquals(FontDescription.DEFAULT, parts.get(1).getStyle().getFont());
        assertNotEquals(FontDescription.DEFAULT, parts.get(2).getStyle().getFont());
    }

    @Test
    void inlineCombinesWithLegacyColourAndEventsButSkipsClickableDelimiters() {
        var action = Style.EMPTY.withClickEvent(new ClickEvent.SuggestCommand("/party "))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("details")));
        var message = Component.literal("**a ").append(Component.literal("*"))
                .append(Component.literal("§bx").setStyle(action)).append("***");
        var decision = Decision.inline(List.of(new Inline(4, 7, 1, Effect.ITALIC), new Inline(0, 9, 2, Effect.BOLD)));
        var drawn = ChatFilterHook.decorate(message, "**a *x***", decision);
        assertEquals("a x", drawn.getString());
        var x = drawn.getSiblings().getLast().getStyle();
        assertTrue(x.isBold() && x.isItalic());
        assertEquals(0x55FFFF, x.getColor().getValue());
        assertEquals(action.getHoverEvent(), x.getHoverEvent());
        assertEquals(action.getClickEvent(), x.getClickEvent());
        var bold = Decision.inline(List.of(new Inline(0, 5, 2, Effect.BOLD)));
        var clickable = Component.literal("**x**").setStyle(action);
        assertEquals("**x**", ChatFilterHook.decorate(clickable, "**x**", bold).getString());
        var url = new ClickEvent.OpenUrl(java.net.URI.create("https://example.org"));
        var link = Component.literal("**").append(Component.literal("x").withStyle(s -> s.withClickEvent(url))).append("**");
        var unchanged = ChatFilterHook.decorate(link, "**x**", bold);
        assertEquals("**x**", unchanged.getString());
        assertEquals(url, unchanged.getSiblings().get(1).getStyle().getClickEvent());
    }

    @Test
    void aColouredWordKeepsItsEventsAndLeavesTheRestAndLinksAlone() {
        var action = Style.EMPTY.withClickEvent(new ClickEvent.SuggestCommand("/party "));
        var message = Component.literal("§ahi carry now").setStyle(action);
        var parts = ChatFilterHook.decorate(message, "hi carry now",
                Decision.inline(List.of(Inline.color(3, 8, 0x12AB34))), false).getSiblings();
        assertEquals(List.of("hi ", "carry", " now"), parts.stream().map(Component::getString).toList());
        assertEquals(List.of(0x55FF55, 0x12AB34, 0x55FF55),
                parts.stream().map(part -> part.getStyle().getColor().getValue()).toList());
        assertEquals(action.getClickEvent(), parts.get(1).getStyle().getClickEvent());
        var url = new ClickEvent.OpenUrl(java.net.URI.create("https://example.org/carry"));
        var link = Component.literal("carry").withStyle(style -> style.withClickEvent(url));
        assertNull(ChatFilterHook.decorate(link, "carry", Decision.inline(List.of(Inline.color(0, 5, 0x12AB34))), false)
                .getSiblings().getFirst().getStyle().getColor());
    }

    @Test
    void sourceTravelsWithChangedSenderAndRepeatChip() {
        String original = "[58] nea89o: **hi**";
        var stored = ChatFilterHook.arriving(Component.literal(original), original,
                Decision.layout(List.of(Range.keep(5, original.length()))));
        assertEquals("nea89o: **hi**", stored.getString());
        assertEquals(original, ChatFilterHook.beforeLayout(stored, stored.getString()));
        var repeated = Component.empty().append(stored).append("  ×2");
        assertEquals(original + "  ×2", ChatFilterHook.beforeLayout(repeated, repeated.getString()));
        var unrelated = Component.literal(stored.getString());
        assertEquals(stored.getString(), ChatFilterHook.beforeLayout(unrelated, unrelated.getString()));
    }

    @Test
    void movesProfileEventsAndBorrowsOnlyColour() {
        var name = Style.EMPTY.withColor(123).withClickEvent(new ClickEvent.RunCommand("/profile"))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("player")));
        var body = Style.EMPTY.withColor(789).withItalic(true);
        var line = Component.empty().append(Component.literal("[12] ").setStyle(Style.EMPTY.withColor(456)))
                .append(Component.literal("Name").setStyle(name)).append(Component.literal(": hi").setStyle(body));
        var layout = Decision.layout(List.of(new Range(5, 9, "", 1, 1), Range.keep(1, 3, " "), Range.keep(9, 13)));
        var result = ChatFilterHook.decorate(line, line.getString(), layout);
        assertEquals("Name 12: hi", result.getString());
        assertEquals(name.withColor(456), result.getSiblings().getFirst().getStyle());
        assertEquals(body, result.getSiblings().getLast().getStyle());
        assertSame(line, ChatFilterHook.decorate(line, "wrong", layout));

        var legacy = Component.literal("[§a12§r] §bName§f: hi").setStyle(name);
        var moved = ChatFilterHook.decorate(legacy, GameTexts.of(legacy).plain(), layout);
        assertEquals("Name 12: hi", moved.getString());
        var style = moved.getSiblings().getFirst().getStyle();
        assertEquals(0x55FF55, style.getColor().getValue());
        assertEquals(name.getClickEvent(), style.getClickEvent());
        assertEquals(name.getHoverEvent(), style.getHoverEvent());
        assertFalse(style.isBold());
    }

    @Test
    void preservesBothHalvesAndIsolatesTheIcon() {
        var name = Style.EMPTY.withColor(123).withClickEvent(new ClickEvent.RunCommand("/profile"))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("player")));
        var rank = Style.EMPTY.withColor(456);
        var message = Component.literal("[VIP] ").setStyle(rank)
                .append(Component.literal("Name: hi").setStyle(name));
        var decision = Decision.insert(List.of(new Insert(10, List.of(new Span(" ♲", 0xAAAAAA, false)),
                Optional.of("Ironman"))));
        var result = ChatFilterHook.decorate(message, message.getString(), decision);
        assertEquals("[VIP] Name ♲: hi", result.getString());
        var parts = result.getSiblings();
        assertEquals(rank, parts.get(0).getStyle());
        for (int i : List.of(1, 3)) {
            assertEquals(name, parts.get(i).getStyle());
            assertEquals(name.getClickEvent(), parts.get(i).getStyle().getClickEvent());
        }
        var icon = parts.get(2).getStyle();
        assertEquals(0xAAAAAA, icon.getColor().getValue());
        assertEquals(new HoverEvent.ShowText(Component.literal("Ironman")), icon.getHoverEvent());
        assertNull(icon.getClickEvent());
        assertSame(message, ChatFilterHook.decorate(message, "wrong", decision));
    }

    /** Hypixel sends codes inside literal text, as in the live recordings: they become styles. */
    @Test
    void decoratesLegacyCodedLines() {
        var click = Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/profile"));
        var legacy = Component.literal("§b[MVP§c+§b] Name§f: §lhi§r ok").setStyle(click);
        String plain = GameTexts.of(legacy).plain();
        assertEquals("[MVP+] Name: hi ok", plain);
        var decision = Decision.insert(List.of(new Insert(11, List.of(new Span(" ♲", 0xAAAAAA, false)),
                Optional.empty())));
        var result = ChatFilterHook.decorate(legacy, plain, decision);
        assertNotSame(legacy, result);
        assertEquals("[MVP+] Name ♲: hi ok", result.getString());
        var parts = result.getSiblings();
        assertEquals("[MVP", parts.get(0).getString());
        assertEquals(0x55FFFF, parts.get(0).getStyle().getColor().getValue());
        assertEquals(click.getClickEvent(), parts.get(0).getStyle().getClickEvent());
        assertEquals("+", parts.get(1).getString());
        assertEquals(0xFF5555, parts.get(1).getStyle().getColor().getValue());
        assertEquals("] Name", parts.get(2).getString());
        assertEquals(" ♲", parts.get(3).getString());
        var hi = parts.stream().filter(p -> p.getString().equals("hi")).findFirst().orElseThrow();
        assertTrue(hi.getStyle().isBold());
        var ok = parts.getLast();
        assertEquals(" ok", ok.getString());
        assertFalse(ok.getStyle().isBold());
        assertNull(ok.getStyle().getColor());
        assertEquals(click.getClickEvent(), ok.getStyle().getClickEvent());
    }

    @Test
    void splitsAtCodesAndKeepsALoneTrailingSign() {
        var texts = new java.util.ArrayList<String>();
        var styles = new java.util.ArrayList<Style>();
        ChatFilterHook.splitLegacy(Style.EMPTY, "§aA§zB§", texts, styles);
        assertEquals(List.of("AB§"), texts);
        assertEquals(0x55FF55, styles.getFirst().getColor().getValue());
    }

    @Test
    void aStyledLineKeepsOnlyTheServersOwnLinks() {
        var url = new ClickEvent.OpenUrl(java.net.URI.create("https://a.b/c"));
        var message = Component.literal("Guild > Bot: Alex: ").append(Component.literal("§nhttps://a.b/c ")
                .withStyle(style -> style.withClickEvent(url)));
        var result = ChatFilterHook.styled(message, Decision.styled(List.of(new Span("Alex: ", 0x55FFFF, false),
                new Span("https://a.b/c", 0xFFFFFF, false), new Span("https://evil.example", 0xFFFFFF, false)), "original"));
        assertEquals("Alex: https://a.b/chttps://evil.example", result.getString());
        var parts = result.getSiblings();
        assertEquals(0x55FFFF, parts.get(0).getStyle().getColor().getValue());
        assertNull(parts.get(0).getStyle().getClickEvent());
        assertEquals(url, parts.get(1).getStyle().getClickEvent());
        assertNull(parts.get(2).getStyle().getClickEvent());
        assertEquals(new HoverEvent.ShowText(Component.literal("original")), result.getStyle().getHoverEvent());
    }
}
