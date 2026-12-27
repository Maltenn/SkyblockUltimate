package io.github.maltenn.skyblockultimate.platform.chat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.core.health.HookWatch;
import io.github.maltenn.skyblockultimate.core.keys.KeyShare;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** One line under the tooltip of clickable chat: what a click there does. Only the drawn tooltip changes. */
public final class ClickTarget {
    /** @param risky the click gives something away or speaks for the player */
    record Line(String text, boolean risky) {}

    public static final HookWatch HOOK = new HookWatch("chat click target");
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final int LONGEST = 60;
    private static boolean active;
    private static boolean failed;
    private static Style last;
    private static Style shown;

    private ClickTarget() {}

    static FeatureDescriptor feature() {
        Feature feature = context -> {
            active = true;
            context.own(() -> {
                active = false;
                last = null;
                shown = null;
            });
        };
        return new FeatureDescriptor(Id.of("chat.click_target"), Scope.always(), RulesRating.SAFE, true,
                () -> feature, List::of);
    }

    /** Runs every frame the mouse is over styled text, so the answer for the same text is kept. */
    public static Style hovered(Style style) {
        HOOK.fired();
        if (!active || failed || style == null || style.getClickEvent() == null) return style;
        try {
            if (!(Minecraft.getInstance().gui.screen() instanceof ChatScreen)) return style;
            if (style != last) {
                shown = with(style);
                last = style;
            }
            return shown;
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LOG.warn("Cannot show what a chat click does", e);
            return style;
        }
    }

    static Style with(Style style) {
        HoverEvent hover = style.getHoverEvent();
        // An item or player tooltip has no room for a line of ours.
        if (hover != null && !(hover instanceof HoverEvent.ShowText) || OwnChat.named(style)) return style;
        Component there = hover instanceof HoverEvent.ShowText text ? text.value() : null;
        return line(style.getClickEvent(), there == null ? "" : there.getString()).map(line -> {
            var ours = Component.literal(line.text())
                    .withStyle(line.risky() ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY);
            return style.withHoverEvent(new HoverEvent.ShowText(there == null || there.getString().isBlank() ? ours
                    : Component.empty().append(there).append("\n").append(ours)));
        }).orElse(style);
    }

    /** Empty when the tooltip says it already, unless the click is a risky one. */
    static Optional<Line> line(ClickEvent click, String tooltip) {
        return switch (click) {
            case ClickEvent.RunCommand run -> command("Runs ", run.command(), tooltip);
            case ClickEvent.SuggestCommand suggest -> command("Types ", suggest.command(), tooltip);
            case ClickEvent.OpenUrl open -> said(tooltip, open.uri().toString()) ? Optional.empty()
                    : Optional.of(new Line("Opens " + address(open.uri().toString()), false));
            case ClickEvent.CopyToClipboard copy -> said(tooltip, copy.value()) ? Optional.empty()
                    : Optional.of(new Line("Copies " + cut(copy.value()), false));
            default -> Optional.empty();
        };
    }

    private static Optional<Line> command(String verb, String value, String tooltip) {
        String text = value.strip();
        if (text.isEmpty()) return Optional.empty();
        // A run command may come without its slash. Typed text without one is a message.
        boolean isCommand = verb.equals("Runs ") || text.startsWith("/");
        if (isCommand && !text.startsWith("/")) text = "/" + text;
        Optional<String> risk = isCommand ? KeyShare.risk(text) : Optional.empty();
        if (risk.isEmpty() && said(tooltip, text)) return Optional.empty();
        return Optional.of(new Line(verb + cut(text) + risk.map(why -> ": " + why).orElse(""), risk.isPresent()));
    }

    private static boolean said(String tooltip, String target) {
        return tooltip.toLowerCase(Locale.ROOT).contains(target.strip().toLowerCase(Locale.ROOT));
    }

    /** The site is never cut: it is the part that tells a false link from a real one. */
    private static String address(String uri) {
        String text = uri.startsWith("https://") ? uri.substring(8) : uri;
        int scheme = text.indexOf("://");
        int end = scheme < 0 ? 0 : scheme + 3;
        while (end < text.length() && "/?#".indexOf(text.charAt(end)) < 0) end++;
        if (end <= LONGEST) return cut(text);
        return end == text.length() ? text : text.substring(0, end) + "/…";
    }

    private static String cut(String text) {
        String line = text.strip().replaceAll("§.", "").replaceAll("[\\p{Cntrl}\\s]+", " ");
        return line.codePointCount(0, line.length()) <= LONGEST ? line
                : line.substring(0, line.offsetByCodePoints(0, LONGEST)) + "…";
    }
}
