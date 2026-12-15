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
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/**
 * Tooltips in our style (design-language.md 9.6): one lit {@code tooltip_background} box with the
 * 9 % highlight, glass edge, 32 % shadow and grain; for items a 2 gp top edge and a static header
 * band in the rarity colour (read from the tier word in the lore, never guessed from the name), the
 * name in Inter SemiBold 10 and the lore in Inter 9 on an 11 gp line with server colours through
 * the table; our own lines (prices) in a footer tray. Item tooltips attach to the hovered slot so
 * they never jitter. Tooltips with a custom style (another mod's or a data pack's) are left alone.
 */
public final class TooltipStyle {
    /** Our tooltip lines carry this insertion, so the tooltip can put them in the footer tray. */
    public static final String TRAY = "skyblockultimate:tray";

    private static final Pattern RARITY_LINE = Pattern.compile(
            "^(?:\\S )?(VERY SPECIAL|COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|ULTIMATE|ADMIN)\\b");
    private static final int MAX_TRAY_ROWS = 3;
    private static final int SCREEN_MARGIN = 4;

    private TooltipStyle() {
    }

    /** One line of the tooltip as we lay it out. */
    private record Row(Kind kind, FormattedCharSequence text, FormattedCharSequence value, ClientTooltipComponent image,
            int width, int height) {
    }

    private enum Kind {
        NAME, LORE, GAP, IMAGE, TRAY, MORE
    }

    /**
     * Draws the tooltip in our style and returns {@code true}, or returns {@code false} for the game
     * to draw it (our look off, a custom tooltip style, or something we cannot measure).
     */
    public static boolean draw(GuiGraphicsExtractor graphics, Font font, List<ClientTooltipComponent> lines, int mouseX,
            int mouseY, Identifier style) {
        if (style != null || lines.isEmpty() || !VanillaStyle.on(VanillaStyle.Area.TOOLTIPS)) {
            return false;
        }
        try {
            return layoutAndDraw(graphics, font, lines, mouseX, mouseY);
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.TOOLTIPS, e);
            return false;
        }
    }

    private static boolean layoutAndDraw(GuiGraphicsExtractor graphics, Font font, List<ClientTooltipComponent> lines,
            int mouseX, int mouseY) {
        Theme theme = VanillaStyle.theme();
        boolean smooth = UiFonts.smooth();
        SlotWidget slot = hoveredItemSlot();
        boolean item = slot != null;

        // The tier word, from the last lines up (Hypixel's rarity line is the last lore line).
        String rarity = null;
        List<FormattedCharSequence> texts = new ArrayList<>();
        for (ClientTooltipComponent line : lines) {
            texts.add(line instanceof ClientTextTooltip text ? ((ClientTextTooltipAccessor) text).sbu$text() : null);
        }
        if (item) {
            for (int i = texts.size() - 1, seen = 0; i >= 1 && seen < 4 && rarity == null; i--) {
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
        int rarityColor = rarity == null ? 0 : theme.color(io.github.maltenn.skyblockultimate.api.Id.of("rarity_" + rarity));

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
                if (rarityColor != 0) {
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
            keycapWidth = Math.round(textWidth("Shift", TextStyle.CHIP)) + 6;
            int moreWidth = keycapWidth + 4 + Math.round(textWidth(moreText, TextStyle.BODY));
            tray.add(new Row(Kind.MORE, null, null, null, moreWidth, lineHeight));
        }
        for (Row row : tray) {
            contentWidth = Math.max(contentWidth, row.width());
        }

        int padX = 7;
        int padTop = 7;
        int nameGap = 3;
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
        int trayHeight = 0;
        if (!tray.isEmpty()) {
            trayHeight = 4 + tray.size() * lineHeight + 5;
            height += 4;
        } else {
            height += 6;
        }
        int boxHeight = height + trayHeight;
        int boxWidth = contentWidth + 2 * padX;

        // Where: attached to the slot, or beside the pointer, clamped inside the screen.
        int screenW = graphics.guiWidth();
        int screenH = graphics.guiHeight();
        int x;
        int y;
        if (item) {
            x = slot.getX() + slot.getWidth() + 12;
            if (x + boxWidth > screenW - SCREEN_MARGIN) {
                x = slot.getX() - 12 - boxWidth;
            }
            y = slot.getY();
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
            Surfaces.floatShadow(painter, theme, x, y, boxWidth, boxHeight, radius);
            Surfaces.fill(painter, theme, Surfaces.Kind.TOOLTIP, x, y, boxWidth, boxHeight, radius,
                    theme.color(ThemeTokens.TOOLTIP_BACKGROUND));
            if (rarityColor != 0) {
                headerBand(painter, x, y, boxWidth, padTop + nameHeight + nameGap, rarityColor);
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

            int cy = y + padTop;
            int textX = x + padX;
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get(i);
                switch (row.kind()) {
                    case NAME -> graphics.text(font, row.text(), textX, cy + (smooth ? 1 : 0), -1, !smooth);
                    case LORE -> graphics.text(font, row.text(), textX, cy + (smooth ? 1 : 0), -1, false);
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
                        painter.text("Shift", textX + 3, ty + 1, TextStyle.CHIP, theme.color(ThemeTokens.TEXT_SECONDARY),
                                TextShadow.NONE);
                        painter.text(moreText, textX + keycapWidth + 4, ty + 1, TextStyle.BODY,
                                theme.color(ThemeTokens.TEXT_MUTED), TextShadow.NONE);
                    } else {
                        graphics.text(font, row.text(), textX, ty + (smooth ? 1 : 0), -1, false);
                        if (row.value() != null) {
                            int vw = font.width(row.value());
                            graphics.text(font, row.value(), x + boxWidth - padX - vw, ty + (smooth ? 1 : 0), -1, false);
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
     * The game-font width item tooltips are split at, or 0 for the game's own 170: Inter 9 runs
     * about a fifth narrower than the game font, so 240 game-font gp come to our 200 gp maximum.
     */
    public static int splitWidth() {
        return VanillaStyle.on(VanillaStyle.Area.TOOLTIPS) && UiFonts.smooth() ? 240 : 0;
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
