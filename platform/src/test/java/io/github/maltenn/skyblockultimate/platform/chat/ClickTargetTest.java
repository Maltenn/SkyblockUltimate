package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.platform.chat.ClickTarget.Line;
import java.net.URI;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.Test;

class ClickTargetTest {
    private static Optional<Line> run(String command, String tooltip) {
        return ClickTarget.line(new ClickEvent.RunCommand(command), tooltip);
    }

    @Test
    void saysWhatAClickDoes() {
        assertEquals(Optional.of(new Line("Runs /warp hub", false)), run("/warp hub", "Click to warp!"));
        assertEquals(Optional.of(new Line("Runs /warp hub", false)), run("warp hub", ""));
        assertEquals(Optional.of(new Line("Types /visit Lumen", false)),
                ClickTarget.line(new ClickEvent.SuggestCommand("/visit Lumen"), ""));
        assertEquals(Optional.of(new Line("Opens hypixel.net/threads/1", false)),
                ClickTarget.line(new ClickEvent.OpenUrl(URI.create("https://hypixel.net/threads/1")), "Click!"));
        assertEquals(Optional.of(new Line("Opens http://hypixel.net", false)),
                ClickTarget.line(new ClickEvent.OpenUrl(URI.create("http://hypixel.net")), ""));
        assertEquals(Optional.of(new Line("Copies 12 70 -4", false)),
                ClickTarget.line(new ClickEvent.CopyToClipboard("12 70\n-4"), ""));
        assertEquals(Optional.empty(), run("  ", ""));
    }

    @Test
    void staysQuietWhenTheTooltipSaysItUnlessTheClickIsRisky() {
        assertEquals(Optional.empty(), run("/warp hub", "Click to run /warp hub"));
        assertEquals(Optional.of(new Line("Runs /coopadd Lumen: invites someone to your co-op", true)),
                run("/coopadd Lumen", "Click to run /coopadd Lumen"));
        assertTrue(run("trade Lumen", "").orElseThrow().risky());
        assertEquals(Optional.of(new Line("Types trade me", false)),
                ClickTarget.line(new ClickEvent.SuggestCommand("trade me"), ""));
    }

    @Test
    void cutsLongTextButNeverTheSite() {
        assertEquals("Runs /" + "a".repeat(59) + "…", run("/" + "a".repeat(90), "").orElseThrow().text());
        String site = "a".repeat(40) + "." + "b".repeat(40) + ".example";
        assertEquals("Opens " + site + "/…",
                ClickTarget.line(new ClickEvent.OpenUrl(URI.create("https://" + site + "/x")), "").orElseThrow().text());
        assertEquals("Opens " + site,
                ClickTarget.line(new ClickEvent.OpenUrl(URI.create("https://" + site)), "").orElseThrow().text());
        // What stands before the @ is a name to sign in with. The site comes after it.
        String fake = "hypixel.net" + "-".repeat(60) + "@evil.example";
        assertEquals("Opens " + fake + "/…",
                ClickTarget.line(new ClickEvent.OpenUrl(URI.create("https://" + fake + "?a=1")), "").orElseThrow().text());
    }

    @Test
    void addsOneLineUnderTheTooltipAndLeavesTheClickAlone() {
        var click = new ClickEvent.RunCommand("/warp hub");
        var style = Style.EMPTY.withClickEvent(click)
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to warp!")));
        var after = ClickTarget.with(style);
        assertSame(click, after.getClickEvent());
        assertEquals("Click to warp!\nRuns /warp hub", ((HoverEvent.ShowText) after.getHoverEvent()).value().getString());
        var bare = ClickTarget.with(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/coopadd Lumen")));
        var text = ((HoverEvent.ShowText) bare.getHoverEvent()).value();
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GOLD), text.getStyle().getColor());
    }
}
