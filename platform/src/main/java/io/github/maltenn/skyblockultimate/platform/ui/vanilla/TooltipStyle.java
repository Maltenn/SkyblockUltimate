package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.platform.mixin.ClientTextTooltipAccessor;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Vector2ic;

/**
 * Tooltips in our style (design-language.md 9.6): one lit {@code tooltip_background} box with the
 * 9 % highlight, glass edge, 32 % shadow and grain; for items a 2 gp top edge and a static header
 * band in the rarity colour (read from the tier word in the lore, never guessed from the name), the
 * name in Space Grotesk SemiBold 10 and the lore in Space Grotesk 9 on an 11 gp line with server colours through
 * the table; our own lines (prices) in a footer tray. Item tooltips attach to the hovered slot so
 * they never jitter. Tooltips with a custom style (another mod's or a data pack's) are left alone.
 */
public final class TooltipStyle {
    /** Our tooltip lines carry this insertion, so the tooltip can put them in the footer tray. */
    public static final String TRAY = "skyblockultimate:tray";

    private static final Pattern RARITY_LINE = Pattern.compile(
            "^(?:\\S )?(VERY SPECIAL|COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|ADMIN)\\b");
    private static final int MAX_TRAY_ROWS = 3;
    private static final int MAX_WIDTH_ITEM = 200;
    private static final int MAX_WIDTH_OTHER = 220;
    private static final int SCREEN_MARGIN = 4;

    private TooltipStyle() {
    }

    /** One line of the tooltip as we lay it out. */
    private record Row(Kind kind, FormattedCharSequence text, FormattedCharSequence value, ClientTooltipComponent image,
            int width, int height) {
    }

    /**
     * A screen that shows an item tooltip outside a container (the first-launch tour's preview):
     * its tooltips are read as item tooltips (rarity edge, tray), as over a filled slot.
     */
    public interface ItemPreview {
    }

    private enum Kind {
        NAME, LORE, GAP, IMAGE, TRAY, MORE
    }

    /**
     * Draws the tooltip in our style and returns {@code true}, or returns {@code false} for the game
     * to draw it (our look off, a custom tooltip style, or something we cannot measure).
     */
    public static boolean draw(GuiGraphicsExtractor graphics, Font font, List<ClientTooltipComponent> lines, int mouseX,
            int mouseY, ClientTooltipPositioner positioner, Identifier style) {
        if (style != null || lines.isEmpty() || !VanillaStyle.on(VanillaStyle.Area.TOOLTIPS)) {
            return false;
        }
        try {
            return layoutAndDraw(graphics, font, lines, mouseX, mouseY, positioner);
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.TOOLTIPS, e);
            return false;
        }
    }

    private static boolean layoutAndDraw(GuiGraphicsExtractor graphics, Font font, List<ClientTooltipComponent> lines,
            int mouseX, int mouseY, ClientTooltipPositioner positioner) {
        Theme theme = VanillaStyle.theme();
        boolean smooth = UiFonts.smooth();
        // Only a pointer tooltip over a filled slot is an item tooltip; a keyboard-focus or other
        // positioned tooltip keeps its positioner.
        boolean pointer = positioner == null || positioner instanceof DefaultTooltipPositioner;
        SlotWidget slot = pointer ? hoveredItemSlot() : null;
        boolean item = slot != null || Minecraft.getInstance().gui.screen() instanceof ItemPreview;

        // The tier word, from the last lines up (Hypixel's rarity line is the last lore line).
        String rarity = null;
        List<FormattedCharSequence> texts = new ArrayList<>();
        for (ClientTooltipComponent line : lines) {
            texts.add(line instanceof ClientTextTooltip text ? ((ClientTextTooltipAccessor) text).sbu$text() : null);
        }
        if (item) {
            // Hypixel's rarity line is the last lore line; vanilla attribute and F3+H lines can follow it.
            for (int i = texts.size() - 1, seen = 0; i >= 1 && seen < 10 && rarity == null; i--) {
                if (texts.get(i) == null || isTray(texts.get(i))) {
                    continue;
                }
                String plain = StyledText.plain(texts.get(i)).strip();
                if (plain.isEmpty()) {
                    continue;
                }
                seen++;
                Matcher matcher = RARITY_LINE.matcher(plain);
                if (matcher.find()) {
                    rarity = matcher.group(1).replace(' ', '_').toLowerCase(Locale.ROOT);
                }
            }
        }
        io.github.maltenn.skyblockultimate.api.Id rarityToken = rarity == null ? null
                : io.github.maltenn.skyblockultimate.api.Id.of("rarity_" + rarity);
        int rarityColor = rarityToken == null || !theme.defines(rarityToken) ? 0 : theme.color(rarityToken);

        int lineHeight = smooth ? 11 : 10;
        int nameHeight = smooth ? 12 : 10;
        TextStyle body = TextStyle.BODY;
        StyledText.Look lore = new StyledText.Look(ServerColors.Where.TOOLTIP, smooth ? body : null,
                item ? -1 : theme.color(ThemeTokens.TEXT_SECONDARY) & 0xFFFFFF);
        StyledText.Look name = new StyledText.Look(ServerColors.Where.TOOLTIP, smooth ? TextStyle.CARD_TITLE : null,
                -1);

        List<Row> rows = new ArrayList<>();
        List<Row> tray = new ArrayList<>();
        int contentWidth = 0;
        int maxWidth = item ? MAX_WIDTH_ITEM : MAX_WIDTH_OTHER;
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence text = texts.get(i);
            if (text == null) {
                ClientTooltipComponent image = lines.get(i);
                rows.add(new Row(Kind.IMAGE, null, null, image, image.getWidth(font), image.getHeight(font)));
                contentWidth = Math.max(contentWidth, image.getWidth(font));
                continue;
            }
            if (isTray(text)) {
                String plain = StyledText.plain(text);
                int colon = plain.indexOf(": ");
                FormattedCharSequence label;
                FormattedCharSequence value;
                StyledText.Look labelLook = new StyledText.Look(ServerColors.Where.TOOLTIP, smooth ? body : null,
                        theme.color(ThemeTokens.TEXT_SECONDARY) & 0xFFFFFF);
                if (colon > 0) {
                    int at = plain.codePointCount(0, colon);
                    label = plainRun(StyledText.slice(text, 0, at), labelLook, theme.color(ThemeTokens.TEXT_SECONDARY));
                    value = plainRun(StyledText.slice(text, at + 2, Integer.MAX_VALUE),
                            new StyledText.Look(ServerColors.Where.TOOLTIP, smooth ? TextStyle.MEDIUM : null, -1),
                            theme.color(ThemeTokens.TEXT));
                } else {
                    label = plainRun(text, labelLook, theme.color(ThemeTokens.TEXT_SECONDARY));
                    value = null;
                }
                int width = font.width(label) + (value == null ? 0 : 8 + font.width(value));
                tray.add(new Row(Kind.TRAY, label, value, null, width, lineHeight));
                continue;
            }
            if (i == 0) {
                FormattedCharSequence styled = StyledText.restyle(text, name);
                if (rarityColor != 0 && VanillaStyle.remapColors() && !VanillaStyle.lite()) {
                    styled = recolor(styled, rarityColor);
                }
                rows.add(new Row(Kind.NAME, styled, null, null, font.width(styled), nameHeight));
                contentWidth = Math.max(contentWidth, font.width(styled));
                continue;
            }
            if (StyledText.plain(text).isBlank()) {
                rows.add(new Row(Kind.GAP, null, null, null, 0, 4));
                continue;
            }
            FormattedCharSequence styled = StyledText.restyle(text, lore);
            int width = font.width(styled);
            if (width > maxWidth) {
                // Wrapped at word boundaries in the font it is drawn in (9.6: max width, then wrap).
                for (FormattedCharSequence part : balancedSplit(font, StyledText.component(styled), maxWidth)) {
                    int partWidth = font.width(part);
                    rows.add(new Row(Kind.LORE, part, null, null, partWidth, lineHeight));
                    contentWidth = Math.max(contentWidth, partWidth);
                }
                continue;
            }
            rows.add(new Row(Kind.LORE, styled, null, null, width, lineHeight));
            contentWidth = Math.max(contentWidth, width);
        }
        // Trailing empty lines are trimmed; a gap right after the name is replaced by the name gap.
        while (!rows.isEmpty() && rows.getLast().kind() == Kind.GAP) {
            rows.removeLast();
        }

        // At most three of our rows, the rest behind Shift.
        int hidden = 0;
        if (tray.size() > MAX_TRAY_ROWS && !Minecraft.getInstance().hasShiftDown()) {
            hidden = tray.size() - (MAX_TRAY_ROWS - 1);
            tray = new ArrayList<>(tray.subList(0, MAX_TRAY_ROWS - 1));
        }
        String moreText = hidden + " more";
        int keycapWidth = 0;
        if (hidden > 0) {
            keycapWidth = Math.round(textWidth("Shift", TextStyle.CHIP)) + 8;
            int moreWidth = keycapWidth + 4 + Math.round(textWidth(moreText, TextStyle.BODY));
            tray.add(new Row(Kind.MORE, null, null, null, moreWidth, lineHeight));
        }
        for (Row row : tray) {
            contentWidth = Math.max(contentWidth, row.width());
        }

        int padX = 7;
        int padTop = 7;
        int nameGap = 3;
        int screenW = graphics.guiWidth();
        int screenH = graphics.guiHeight();
        int room = screenH - 2 * SCREEN_MARGIN;
        // Very tall lore (9.6): our additions drop first, then lines close up to the game font's 10 gp.
        if (boxHeight(rows, tray, padTop, nameGap, lineHeight) > room && !tray.isEmpty()) {
            tray.clear();
            hidden = 0;
        }
        if (boxHeight(rows, tray, padTop, nameGap, lineHeight) > room && lineHeight > 10) {
            lineHeight = 10;
            rows.replaceAll(row -> row.kind() == Kind.LORE
                    ? new Row(row.kind(), row.text(), row.value(), row.image(), row.width(), 10) : row);
        }
        int trayHeight = tray.isEmpty() ? 0 : 4 + tray.size() * lineHeight + 5;
        int boxHeight = boxHeight(rows, tray, padTop, nameGap, lineHeight);
        int boxWidth = contentWidth + 2 * padX;

        // Where: attached to the slot, or beside the pointer, clamped inside the screen.
        int x;
        int y;
        if (slot != null) {
            x = slot.getX() + slot.getWidth() + 12;
            if (x + boxWidth > screenW - SCREEN_MARGIN) {
                x = slot.getX() - 12 - boxWidth;
            }
            y = slot.getY();
        } else if (!pointer) {
            Vector2ic at = positioner.positionTooltip(screenW, screenH, mouseX, mouseY, boxWidth, boxHeight);
            x = at.x();
            y = at.y();
        } else {
            x = mouseX + 8;
            if (x + boxWidth > screenW - SCREEN_MARGIN && mouseX - 8 - boxWidth >= SCREEN_MARGIN) {
                x = mouseX - 8 - boxWidth;
            }
            y = mouseY - 12;
        }
        x = Math.clamp(x, SCREEN_MARGIN, Math.max(SCREEN_MARGIN, screenW - SCREEN_MARGIN - boxWidth));
        y = Math.clamp(y, SCREEN_MARGIN, Math.max(SCREEN_MARGIN, screenH - SCREEN_MARGIN - boxHeight));

        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        graphics.pose().pushMatrix();
        try {
            float radius = theme.number(ThemeTokens.RADIUS, 3);
            if (Surfaces.pixel(theme)) {
                pixelFrame(painter, theme, x, y, boxWidth, boxHeight, rarityColor, trayHeight);
            } else {
                litBox(painter, theme, x, y, boxWidth, boxHeight, radius, rarityColor, trayHeight, padTop + nameHeight
                        + nameGap);
            }


            int cy = y + padTop;
            int textX = x + padX;
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                switch (row.kind()) {
                    case NAME, LORE -> {
                        UiFonts.edge(graphics, font, row.text(), textX, cy + (smooth ? 1 : 0));
                        // The game font keeps the game's shadow on every line, as vanilla's tooltip does.
                        graphics.text(font, row.text(), textX, cy + (smooth ? 1 : 0), -1,
                                !smooth && (row.kind() == Kind.NAME || Surfaces.pixel(theme)));
                    }
                    case IMAGE -> {
                        row.image().extractText(graphics, font, textX, cy);
                        row.image().extractImage(font, textX, cy, contentWidth, boxHeight, graphics);
                    }
                    default -> {
                    }
                }
                cy += row.height();
                if (row.kind() == Kind.NAME && rows.size() > 1) {
                    cy += nameGap;
                    if (rows.get(i + 1).kind() == Kind.GAP) {
                        cy -= rows.get(i + 1).height();
                    }
                }
            }
            if (trayHeight > 0) {
                int ty = y + boxHeight - trayHeight + 4;
                for (Row row : tray) {
                    if (row.kind() == Kind.MORE) {
                        Surfaces.fill(painter, theme, Surfaces.Kind.RAISED, textX, ty, keycapWidth, 10,
                                theme.number(ThemeTokens.RADIUS_SMALL, 2), theme.color(ThemeTokens.SURFACE_RAISED));
                        painter.text("Shift", textX + 4, ty + 1, TextStyle.CHIP, theme.color(ThemeTokens.TEXT_SECONDARY),
                                TextShadow.NONE);
                        painter.text(moreText, textX + keycapWidth + 4, ty + 1, TextStyle.BODY,
                                theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
                    } else {
                        UiFonts.edge(graphics, font, row.text(), textX, ty + (smooth ? 1 : 0));
                        boolean gameShadow = !smooth && Surfaces.pixel(theme);
                        graphics.text(font, row.text(), textX, ty + (smooth ? 1 : 0), -1, gameShadow);
                        if (row.value() != null) {
                            int vw = font.width(row.value());
                            UiFonts.edge(graphics, font, row.value(), x + boxWidth - padX - vw, ty + (smooth ? 1 : 0));
                            graphics.text(font, row.value(), x + boxWidth - padX - vw, ty + (smooth ? 1 : 0), -1,
                                    gameShadow);
                        }
                    }
                    ty += lineHeight;
                }
            }
        } finally {
            graphics.pose().popMatrix();
            painter.end();
        }
        VanillaStyle.drawn(VanillaStyle.Area.TOOLTIPS);
        return true;
    }

    /** Overhaul's lit box: shadow, lit fill, the rarity header band and top edge, the footer tray, glass edge. */
    private static void litBox(MinecraftPainter painter, Theme theme, int x, int y, int boxWidth, int boxHeight,
            float radius, int rarityColor, int trayHeight, int bandHeight) {
        Surfaces.floatShadow(painter, theme, x, y, boxWidth, boxHeight, radius);
        Surfaces.fill(painter, theme, Surfaces.Kind.TOOLTIP, x, y, boxWidth, boxHeight, radius,
                theme.color(ThemeTokens.TOOLTIP_BACKGROUND));
        if (rarityColor != 0) {
            headerBand(painter, x, y, boxWidth, bandHeight, rarityColor);
        }
        if (trayHeight > 0) {
            int trayY = y + boxHeight - trayHeight;
            painter.pushClip(x, trayY, boxWidth, trayHeight);
            painter.fillGradient(x, trayY - radius, boxWidth, trayHeight + radius, radius, 0x38000000, 0x24000000,
                    0.5f, 0x12000000);
            painter.popClip();
        }
        Surfaces.glassEdge(painter, theme, x, y, boxWidth, boxHeight, radius);
        if (rarityColor != 0) {
            painter.pushClip(x, y, boxWidth, 2);
            painter.fillRect(x, y, boxWidth, boxHeight, radius, rarityColor);
            painter.popClip();
        }
    }

    /**
     * Lite's tooltip (round 7, Marc: "the frame looks really ugly with that bar on top"): the way
     * Hypixel's own pack frames a tooltip, drawn in whole GUI pixels. A deep navy box with its corner
     * pixels cut like the game's, one 1 px frame inset by a pixel in the rarity colour (indigo when
     * there is none), a shade darker toward the foot, small stepped brackets in each corner, and no
     * bar or band. Our footer rows sit under a 1 px rule in the frame's colour.
     */
    private static void pixelFrame(MinecraftPainter painter, Theme theme, int x, int y, int w, int h, int rarityColor,
            int trayHeight) {
        // Nearly opaque, so the items under the box do not ghost through the lore.
        int fill = Colors.withAlpha(theme.color(ThemeTokens.TOOLTIP_BACKGROUND), 0xFA);
        painter.fillRect(x + 1, y, w - 2, h, 0, fill);
        painter.fillRect(x, y + 1, 1, h - 2, 0, fill);
        painter.fillRect(x + w - 1, y + 1, 1, h - 2, 0, fill);
        int top = rarityColor != 0 ? 0xFF000000 | rarityColor : theme.color(ThemeTokens.ACCENT);
        int foot = Colors.mix(top, 0xFF000000, 0.35f);
        float fx = x + 1;
        float fy = y + 1;
        float fw = w - 2;
        float fh = h - 2;
        painter.fillRect(fx, fy, fw, 1, 0, top);
        painter.fillRect(fx, fy + fh - 1, fw, 1, 0, foot);
        painter.fillGradient(fx, fy + 1, 1, fh - 2, 0, top, Colors.mix(top, foot, 0.5f), 0.5f, foot);
        painter.fillGradient(fx + fw - 1, fy + 1, 1, fh - 2, 0, top, Colors.mix(top, foot, 0.5f), 0.5f, foot);
        // Corner brackets: two pixels along each edge from a corner dot, one pixel inside the frame.
        int mark = Colors.scaleAlpha(top, 0.75f);
        int markFoot = Colors.scaleAlpha(foot, 0.75f);
        float l = fx + 2;
        float r = fx + fw - 3;
        float t = fy + 2;
        float b = fy + fh - 3;
        painter.fillRect(l, t, 3, 1, 0, mark);
        painter.fillRect(l, t + 1, 1, 2, 0, mark);
        painter.fillRect(r - 2, t, 3, 1, 0, mark);
        painter.fillRect(r, t + 1, 1, 2, 0, mark);
        painter.fillRect(l, b, 3, 1, 0, markFoot);
        painter.fillRect(l, b - 2, 1, 2, 0, markFoot);
        painter.fillRect(r - 2, b, 3, 1, 0, markFoot);
        painter.fillRect(r, b - 2, 1, 2, 0, markFoot);
        if (trayHeight > 0) {
            int trayY = y + h - trayHeight;
            painter.fillRect(fx + 4, trayY, fw - 8, 1, 0, Colors.scaleAlpha(foot, 0.6f));
        }
    }

    /**
     * The header band behind the name row (Destiny 2's item cards): the rarity colour at 16 % under
     * the top edge, fading to nothing just below the name row and toward the right. Static.
     */
    private static void headerBand(MinecraftPainter painter, float x, float y, float w, int bandHeight, int rarity) {
        int rgb = rarity & 0xFFFFFF;
        for (int row = 0; row < bandHeight; row++) {
            float t = (float) row / bandHeight;
            float strength = 0.16f * (1 - t) * (1 - t * 0.35f);
            int alpha = Math.round(255 * strength);
            if (alpha <= 0) {
                continue;
            }
            int left = alpha << 24 | rgb;
            int right = Math.round(alpha * 0.25f) << 24 | rgb;
            painter.fillHorizontalGradient(x + 1, y + row, w - 2, 1, 0, left, Colors.mix(left, right, 0.4f), 0.5f, right);
        }
    }

    /**
     * The game-font width item tooltips are split at, or 0 for the game's own 170: Space Grotesk 9 runs
     * about a fifth narrower than the game font, so 240 game-font gp come to our 200 gp maximum.
     */
    public static int splitWidth() {
        return VanillaStyle.on(VanillaStyle.Area.TOOLTIPS) && UiFonts.smooth() ? 240 : 0;
    }

    /**
     * {@code text} wrapped at {@code maxWidth}, balanced (9.6): when the last line would hold a
     * single word, a narrower width that keeps the same number of lines moves a word down.
     */
    private static List<FormattedCharSequence> balancedSplit(Font font, net.minecraft.network.chat.Component text,
            int maxWidth) {
        List<FormattedCharSequence> lines = font.split(text, maxWidth);
        if (lines.size() < 2 || StyledText.plain(lines.getLast()).strip().contains(" ")) {
            return lines;
        }
        for (int width = maxWidth - 4; width >= maxWidth * 2 / 3; width -= 4) {
            List<FormattedCharSequence> narrower = font.split(text, width);
            if (narrower.size() != lines.size()) {
                break;
            }
            if (StyledText.plain(narrower.getLast()).strip().contains(" ")) {
                return narrower;
            }
        }
        return lines;
    }

    /** The box height for these rows: padding, the name gap, the lore, and the tray or the bottom padding. */
    private static int boxHeight(List<Row> rows, List<Row> tray, int padTop, int nameGap, int lineHeight) {
        int height = padTop;
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            height += row.height();
            if (row.kind() == Kind.NAME && rows.size() > 1) {
                height += nameGap;
                if (rows.get(i + 1).kind() == Kind.GAP) {
                    height -= rows.get(i + 1).height(); // the name gap stands in for Hypixel's empty line
                }
            }
        }
        return tray.isEmpty() ? height + 6 : height + 4 + 4 + tray.size() * lineHeight + 5;
    }

    private static boolean isTray(FormattedCharSequence text) {
        return TRAY.equals(StyledText.firstStyle(text).getInsertion());
    }

    /** A run in one fixed colour (our tray labels and values ignore the colours they were added with). */
    private static FormattedCharSequence plainRun(FormattedCharSequence text, StyledText.Look look, int argb) {
        return recolor(StyledText.restyle(text, look), argb);
    }

    private static FormattedCharSequence recolor(FormattedCharSequence text, int argb) {
        int rgb = argb & 0xFFFFFF;
        return sink -> text.accept((index, style, codepoint) -> sink.accept(index, style.withColor(rgb), codepoint));
    }

    private static float textWidth(String text, TextStyle style) {
        return new io.github.maltenn.skyblockultimate.platform.ui.MinecraftTextMeasurer().width(text, style);
    }

    /** The hovered slot of the open container screen when it holds an item, else {@code null}. */
    private static SlotWidget hoveredItemSlot() {
        if (!(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen)) {
            return null;
        }
        SlotWidget slot = Optional.ofNullable(((AbstractContainerScreenInvoker) screen).sbu$hoveredSlot()).orElse(null);
        return slot != null && slot.slot().hasItem() ? slot : null;
    }
}
