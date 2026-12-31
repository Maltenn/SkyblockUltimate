package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.text.Glossary;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.platform.capture.GlossaryHook;
import io.github.maltenn.skyblockultimate.platform.item.PanelSpot;
import io.github.maltenn.skyblockultimate.platform.mixin.AbstractContainerScreenInvoker;
import io.github.maltenn.skyblockultimate.platform.mixin.ClientTextTooltipAccessor;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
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
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2ic;

/**
 * Tooltips in our style (design-language.md 9.6): square, bevelled and outlined like every other
 * surface of the look. A SkyBlock item becomes an {@link ItemCard}; menu icons, widget help and
 * vanilla items stay a list of lines in the same box. Item tooltips attach to the hovered slot so
 * they never jitter; one taller than the screen keeps its header and price and scrolls between them.
 * Tooltips with a custom style (another mod's or a data pack's) are left alone, except Hypixel's own
 * rarity frames, which its resource pack puts on every SkyBlock item.
 */
public final class TooltipStyle {
    private static final Id COST = Id.of("drawing.tooltip");
    /** Lines of our features carry this insertion, so the card can group them. */
    public static final String TRAY = "skyblockultimate:tray";
    /** A name the player gave the item: it keeps the colours they chose. */
    public static final String OWN_NAME = "skyblockultimate:own_name";
    /** The line that says the price in words: the card draws the {@link PriceCard} in its place. */
    public static final String PRICE = "skyblockultimate:price";

    /**
     * The namespace of Hypixel's rarity frames ({@code hypixel_skyblock:legendary}), seen live on
     * 2026-12-21: every SkyBlock item carries one as its {@code tooltip_style}, and our card stands in
     * for it.
     */
    private static final String HYPIXEL = "hypixel_skyblock";
    /** Detexturify swaps Hypixel's frame, and a missing one, for its own style that looks like the game's: nobody's design. */
    private static final String DETEXTURIFY = "detexturify";
    /** How far the game's tooltip frame reaches past its text. */
    private static final int GAME_FRAME = 4;

    private static final int MAX_WIDTH = 220;
    private static final int SCREEN_MARGIN = 5;
    private static final float SETTLE_MS = 190;
    private static final int SCROLL_STEP = 24;

    /** What the item hooks read about the item whose lines were just collected. */
    private record Details(String name, ItemStack stack, SkyblockItem item, PriceCard price, boolean shift,
            boolean compare, Function<TextPattern, Pattern> patterns) {
    }

    private record Key(long content, boolean shift, boolean compare, PriceCard price, int theme, boolean all, int scale, int room, boolean smooth) {
    }

    private static Details details;
    private static Key cardKey;
    private static ItemCard card;
    private static Key sampleKey;
    private static ItemCard sample;

    private static ItemStack remembered;
    private static double rememberedAt = -1e9;
    private static Rect rememberedOn = Rect.EMPTY;

    private static String shownName = "";
    private static boolean shownShift;
    private static double shownAt;
    private static double lastDraw = -1e9;
    private static int[] shown = new int[4];
    private static int overflow;
    private static float scroll;
    private static float scrollTarget;

    private TooltipStyle() {
    }

    /** One line of a plain tooltip as we lay it out. */
    private record Row(FormattedCharSequence text, ClientTooltipComponent image, int width, int height) {
    }

    /** Called by the item hooks after they added their lines: what the card needs beyond the text. */
    public static void describe(ItemStack stack, SkyblockItem item, PriceCard price, boolean shift,
            Function<TextPattern, Pattern> patterns) {
        details = new Details(stack.getHoverName().getString(), stack, item, price, shift, false, patterns);
    }

    /** The same for a comparison: our lines stand first and all of them show, without a price of the item. */
    public static void compare(ItemStack stack, SkyblockItem item, Function<TextPattern, Pattern> patterns) {
        details = new Details(stack.getHoverName().getString(), stack, item, null, false, true, patterns);
    }

    /**
     * Scrolls the open tooltip when it is taller than the screen.
     *
     * @return whether the wheel was used, so the screen must not react to it as well
     */
    public static boolean wheel(double amount) {
        if (overflow <= 0 || amount == 0 || VanillaStyle.host() == null
                || VanillaStyle.host().clock().now() - lastDraw > 200) {
            return false;
        }
        scrollTarget = Math.clamp(scrollTarget - (float) amount * SCROLL_STEP, 0, overflow);
        return true;
    }

    /** Left, top, width and height of the last tooltip, or {@code null} when it went longer ago than this. */
    public static int[] lastShown(double withinMs) {
        return VanillaStyle.host() == null || VanillaStyle.host().clock().now() - lastDraw > withinMs ? null : shown.clone();
    }

    /**
     * The next tooltip shows this stack although no slot holds it, such as a remembered piece of equipment.
     *
     * @param card the card that lists it, in the tooltip's pixels; the tooltip leaves it readable
     */
    public static void remembered(ItemStack stack, Rect card) {
        remembered = stack;
        rememberedOn = card;
        rememberedAt = VanillaStyle.host() == null ? -1e9 : VanillaStyle.host().clock().now();
    }

    /** A new screen opened: the tooltip of the last one is gone. */
    public static void forget() {
        lastDraw = -1e9;
    }

    private static ItemStack rememberedNow() {
        return VanillaStyle.host() != null && VanillaStyle.host().clock().now() == rememberedAt ? remembered : null;
    }

    /** Whether this frame's tooltip lies over that part of the screen, so nothing may be drawn there after it. */
    public static boolean covers(int x, int y, int width, int height) {
        return VanillaStyle.host() != null && VanillaStyle.host().clock().now() == lastDraw
                && x < shown[0] + shown[2] && x + width > shown[0] && y < shown[1] + shown[3] && y + height > shown[1];
    }

    /**
     * Draws the tooltip in our style and returns {@code true}, or returns {@code false} for the game
     * to draw it (our look off, a custom tooltip style, or something we cannot measure). Either way
     * {@link #covers} knows where it is.
     */
    public static boolean draw(GuiGraphicsExtractor graphics, Font font, List<ClientTooltipComponent> lines, int mouseX,
            int mouseY, ClientTooltipPositioner positioner, Identifier style) {
        Id before = CostMeter.enter(COST);
        try {
            return drawMeasured(graphics, font, lines, mouseX, mouseY, positioner, style);
        } finally {
            CostMeter.leave(before);
        }
    }

    private static boolean drawMeasured(GuiGraphicsExtractor graphics, Font font, List<ClientTooltipComponent> lines, int mouseX,
            int mouseY, ClientTooltipPositioner positioner, Identifier style) {
        if (ours(graphics, font, lines, mouseX, mouseY, positioner, style)) {
            return true;
        }
        if (!lines.isEmpty() && VanillaStyle.host() != null) {
            try {
                gameTooltip(graphics, font, lines, mouseX, mouseY, positioner);
            } catch (RuntimeException | LinkageError e) {
                shown = new int[4]; // no place known: overlays draw as they did before
            }
        }
        return false;
    }

    /** Remembers where the game is about to draw this tooltip itself; it never scrolls. */
    private static void gameTooltip(GuiGraphicsExtractor graphics, Font font, List<ClientTooltipComponent> lines,
            int mouseX, int mouseY, ClientTooltipPositioner positioner) {
        int width = 0;
        int height = lines.size() == 1 ? -2 : 0;
        for (ClientTooltipComponent line : lines) {
            width = Math.max(width, line.getWidth(font));
            height += line.getHeight(font);
        }
        Vector2ic at = (positioner == null ? DefaultTooltipPositioner.INSTANCE : positioner)
                .positionTooltip(graphics.guiWidth(), graphics.guiHeight(), mouseX, mouseY, width, height);
        lastDraw = VanillaStyle.host().clock().now();
        shownName = "";
        overflow = 0;
        shown = new int[] {at.x() - GAME_FRAME, at.y() - GAME_FRAME, width + 2 * GAME_FRAME, height + 2 * GAME_FRAME};
    }

    private static boolean ours(GuiGraphicsExtractor graphics, Font font, List<ClientTooltipComponent> lines, int mouseX,
            int mouseY, ClientTooltipPositioner positioner, Identifier style) {
        if (foreign(style) || lines.isEmpty() || !VanillaStyle.on(VanillaStyle.Area.TOOLTIPS)) {
            return false;
        }
        try {
            List<FormattedCharSequence> texts = new ArrayList<>();
            for (ClientTooltipComponent line : lines) {
                texts.add(line instanceof ClientTextTooltip text ? ((ClientTextTooltipAccessor) text).sbu$text() : null);
            }
            // Only a pointer tooltip over a filled slot is an item tooltip; a keyboard-focus or other
            // positioned tooltip keeps its positioner.
            boolean pointer = positioner == null || positioner instanceof DefaultTooltipPositioner;
            SlotWidget slot = pointer ? hoveredItemSlot() : null;
            ItemStack kept = pointer && slot == null ? rememberedNow() : null;
            boolean item = slot != null || kept != null;
            boolean game = game();
            Theme theme = Themes.blocky(VanillaStyle.tooltipTheme());
            ItemCard found = item && !texts.contains(null) ? card(theme, font, texts, slot, kept, graphics.guiHeight()) : null;
            if (found == null && game) {
                translate(lines, texts, item);
                return false;
            }
            if (found != null) {
                drawCard(graphics, font, theme, found, StyledText.plain(texts.getFirst()), slot, mouseX, mouseY);
            } else {
                drawLines(graphics, font, theme, lines, texts, item, pointer, slot, mouseX, mouseY, positioner);
            }
            VanillaStyle.drawn(VanillaStyle.Area.TOOLTIPS);
            return true;
        } catch (RuntimeException | LinkageError e) {
            VanillaStyle.fail(VanillaStyle.Area.TOOLTIPS, e);
            return false;
        }
    }

    /** A frame somebody designed, which stays as it is. */
    static boolean foreign(Identifier style) {
        return style != null && !style.getNamespace().equals(HYPIXEL) && !style.getNamespace().equals(DETEXTURIFY);
    }

    // ---- SkyBlock items ----

    /** The card for these lines, laid out only when they, the price, the theme or the screen changed. */
    private static ItemCard card(Theme theme, Font font, List<FormattedCharSequence> texts, SlotWidget slot,
            ItemStack kept, int screenH) {
        String name = StyledText.plain(texts.getFirst());
        Details known = details != null && details.name().equals(name) ? details : null;
        boolean shift = known == null ? Minecraft.getInstance().hasShiftDown() : known.shift();
        boolean compare = known != null && known.compare();
        boolean ctrl = Minecraft.getInstance().hasControlDown();
        PriceCard price = known == null ? null : known.price();
        ItemStack stack = slot != null ? slot.slot().getItem() : kept != null ? kept : known != null ? known.stack() : ItemStack.EMPTY;
        int room = screenH - 2 * SCREEN_MARGIN;
        Key key = new Key((fingerprint(texts, stack) * 31 + GlossaryHook.revision()) * 2 + (ctrl ? 1 : 0), shift, compare, price, theme.revision(), allEnchants(), UiFonts.guiScale(), room, UiFonts.smooth());
        if (key.equals(cardKey)) {
            return card;
        }
        List<FormattedCharSequence> lore = new ArrayList<>();
        List<FormattedCharSequence> context = new ArrayList<>();
        for (FormattedCharSequence text : texts.subList(1, texts.size())) {
            if (is(text, TRAY)) {
                context.add(text);
            } else if (!is(text, PRICE)) {
                lore.add(text);
            }
        }
        card = ItemCard.of(theme, font, new ItemCard.Input(stack, known == null ? null : known.item(), price, texts.getFirst(),
                lore, context, shift, ctrl, compare), known == null ? TextPattern::compiled : known.patterns(), room);
        cardKey = key;
        return card;
    }

    /** Whether every enchantment shows without Ctrl. */
    static boolean allEnchants() {
        return "all".equals(VanillaStyle.choice(VanillaStyle.TOOLTIP_ENCHANTS));
    }

    private static long fingerprint(List<FormattedCharSequence> texts, ItemStack stack) {
        long[] hash = {System.identityHashCode(stack)};
        for (FormattedCharSequence text : texts) {
            hash[0] = hash[0] * 31 + 7;
            text.accept((index, style, codepoint) -> {
                hash[0] = (hash[0] * 31 + codepoint) * 31 + (style.getColor() == null ? 0 : style.getColor().getValue())
                        + (style.getInsertion() == null ? 0 : style.getInsertion().hashCode());
                return true;
            });
        }
        return hash[0];
    }

    private static void drawCard(GuiGraphicsExtractor graphics, Font font, Theme theme, ItemCard item, String name,
            SlotWidget slot, int mouseX, int mouseY) {
        double now = VanillaStyle.host().clock().now();
        boolean shift = cardKey.shift();
        boolean fresh = now - lastDraw > 200 || !name.equals(shownName);
        if (fresh || shift != shownShift) {
            shownAt = now;
            scroll = 0;
            scrollTarget = 0;
        }
        shownName = name;
        shownShift = shift;
        float elapsed = (float) (now - lastDraw);
        lastDraw = now;
        float settle = VanillaStyle.host().clock().reducedMotion() ? 1 : Math.clamp((float) (now - shownAt) / SETTLE_MS, 0, 1);

        int width = item.width();
        int room = cardKey.room();
        int height = Math.min(item.height(), room);
        int bodyView = height - item.headerHeight - item.footerHeight;
        overflow = Math.max(0, item.bodyHeight - bodyView);
        scrollTarget = Math.min(scrollTarget, overflow);
        scroll += (scrollTarget - scroll) * Math.clamp(elapsed / 60f, 0.05f, 1);
        if (Math.abs(scrollTarget - scroll) < 0.5f || VanillaStyle.host().clock().reducedMotion()) {
            scroll = scrollTarget;
        }
        int[] at = place(graphics, slot, mouseX, mouseY, width, height);
        int x = at[0];
        int y = at[1];
        shown = new int[] {x, y, width, height};

        paint(graphics, font, theme, item, x, y, height, settle);
    }

    /** The card with its body moved up by {@link #scroll} where it does not fit. */
    private static void paint(GuiGraphicsExtractor graphics, Font font, Theme theme, ItemCard item, int x, int y, int height,
            float settle) {
        int width = item.width();
        int bodyView = height - item.headerHeight - item.footerHeight;
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        graphics.pose().pushMatrix();
        try {
            ItemCard.Brush brush = new ItemCard.Brush(graphics, font, painter, theme,
                    VanillaStyle.host().ambient().running() ? (float) VanillaStyle.host().ambient().time() : 0);
            item.drawAround(brush, x, y, height);
            frame(painter, theme, x, y, width, height, item.rarityColor());
            item.drawHeader(brush, x, y);
            int bodyY = y + item.headerHeight;
            if (item.bodyHeight > bodyView) {
                painter.pushClip(x + 1, bodyY, width - 2, bodyView);
            }
            item.drawBody(brush, x, bodyY - Math.round(scroll), settle);
            if (item.bodyHeight > bodyView) {
                painter.popClip();
                int track = bodyView - 6;
                int thumb = Math.max(10, track * bodyView / item.bodyHeight);
                int top = bodyY + 3 + Math.round((track - thumb) * scroll / (item.bodyHeight - bodyView));
                painter.fillRect(x + width - 4, bodyY + 3, 2, track, 0, 0x59000000);
                painter.fillRect(x + width - 4, top, 2, thumb, 0, theme.color(ThemeTokens.TEXT_MUTED));
            }
            item.drawFooter(brush, x, y + height - item.footerHeight, 1);
        } finally {
            graphics.pose().popMatrix();
            painter.end();
        }
    }

    /**
     * An item card for the setup tour, centred on a point.
     *
     * @return its place: left, top, width, height; {@code null} for lines that are no item
     */
    static int[] sample(GuiGraphicsExtractor graphics, ItemStack stack, List<FormattedCharSequence> lines, PriceCard price,
            int centerX, int centerY, int room) {
        Theme theme = Themes.blocky(VanillaStyle.tooltipTheme());
        Font font = Minecraft.getInstance().font;
        Key key = new Key(centerX, false, false, price, theme.revision(), allEnchants(), UiFonts.guiScale(), room, UiFonts.smooth());
        if (!key.equals(sampleKey)) {
            sampleKey = key;
            sample = ItemCard.of(theme, font, new ItemCard.Input(stack, null, price, lines.getFirst(),
                    lines.subList(1, lines.size()), List.of(), false, false, false), TextPattern::compiled, room);
        }
        if (sample == null) {
            return null;
        }
        int height = Math.min(sample.height(), room);
        int[] at = {centerX - sample.width() / 2, centerY - height / 2, sample.width(), height};
        scroll = 0;
        paint(graphics, font, theme, sample, at[0], at[1], height, 1);
        return at;
    }

    // ---- everything else ----

    /** The lines in the player's language, or {@code texts} itself. */
    private static List<FormattedCharSequence> translated(List<FormattedCharSequence> texts, boolean item) {
        if (!item || !GlossaryHook.tooltips()) return texts;
        boolean named = details != null && details.item() != null && details.name().equals(StyledText.plain(texts.getFirst()));
        List<FormattedCharSequence> shown = new ArrayList<>(texts);
        for (int i = named ? 1 : 0; i < shown.size(); i++) {
            FormattedCharSequence text = shown.get(i);
            if (text != null && !is(text, TRAY)) {
                shown.set(i, StyledText.translated(text, i == 0 ? Glossary.Place.NAMES : Glossary.Place.LINES));
            }
        }
        return shown;
    }

    /** The same for a tooltip that the game draws itself, in the list it draws from. */
    private static void translate(List<ClientTooltipComponent> lines, List<FormattedCharSequence> texts, boolean item) {
        List<FormattedCharSequence> shown = translated(texts, item);
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i) != texts.get(i)) lines.set(i, ClientTooltipComponent.create(shown.get(i)));
        }
    }

    private static void drawLines(GuiGraphicsExtractor graphics, Font font, Theme theme, List<ClientTooltipComponent> lines,
            List<FormattedCharSequence> texts, boolean item, boolean pointer, SlotWidget slot, int mouseX, int mouseY,
            ClientTooltipPositioner positioner) {
        boolean smooth = UiFonts.smooth();
        int lineHeight = smooth ? 11 : 10;
        StyledText.Look lore = new StyledText.Look(ServerColors.Where.TOOLTIP, smooth ? TextStyle.BODY : null,
                item ? -1 : theme.color(ThemeTokens.TEXT_SECONDARY) & 0xFFFFFF);
        StyledText.Look name = new StyledText.Look(ServerColors.Where.TOOLTIP, smooth ? TextStyle.CARD_TITLE : null, -1);
        List<Row> rows = new ArrayList<>();
        texts = translated(texts, item);
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence text = texts.get(i);
            if (text == null) {
                ClientTooltipComponent image = lines.get(i);
                rows.add(new Row(null, image, image.getWidth(font), image.getHeight(font)));
            } else if (i > 0 && StyledText.plain(text).isBlank()) {
                rows.add(new Row(null, null, 0, 4));
            } else {
                FormattedCharSequence styled = StyledText.restyle(text, i == 0 ? name : lore);
                int height = i == 0 && lines.size() > 1 ? lineHeight + 3 : lineHeight;
                for (FormattedCharSequence part : font.width(styled) <= MAX_WIDTH ? List.of(styled)
                        : balancedSplit(font, StyledText.component(styled), MAX_WIDTH)) {
                    rows.add(new Row(part, null, font.width(part), height));
                }
            }
        }
        while (rows.size() > 1 && rows.getLast().text() == null && rows.getLast().image() == null) {
            rows.removeLast();
        }
        int contentWidth = 0;
        int height = 12;
        for (Row row : rows) {
            contentWidth = Math.max(contentWidth, row.width());
            height += row.height();
        }
        int width = contentWidth + 14;
        int[] at;
        if (pointer) {
            at = place(graphics, slot, mouseX, mouseY, width, height);
        } else {
            Vector2ic there = positioner.positionTooltip(graphics.guiWidth(), graphics.guiHeight(), mouseX, mouseY, width, height);
            at = inside(graphics, there.x(), there.y(), width, height);
        }
        int x = at[0];
        int y = at[1];
        lastDraw = VanillaStyle.host().clock().now();
        shownName = "";
        overflow = 0;
        shown = new int[] {x, y, width, height};
        MinecraftPainter painter = VanillaStyle.painter().begin(graphics);
        graphics.pose().pushMatrix();
        try {
            frame(painter, theme, x, y, width, height, 0);
            int cy = y + 6;
            for (Row row : rows) {
                if (row.text() != null) {
                    int top = cy + (smooth ? 1 : 0);
                    UiFonts.edge(graphics, font, row.text(), x + 7, top);
                    // The game font keeps the game's shadow on every line, as vanilla's tooltip does.
                    graphics.text(font, row.text(), x + 7, top, -1, !smooth);
                } else if (row.image() != null) {
                    row.image().extractText(graphics, font, x + 7, cy);
                    row.image().extractImage(font, x + 7, cy, contentWidth, height, graphics);
                }
                cy += row.height();
            }
        } finally {
            graphics.pose().popMatrix();
            painter.end();
        }
    }

    // ---- shared ----

    /** Attached to the slot, or beside the pointer, inside the screen. */
    private static int[] place(GuiGraphicsExtractor graphics, SlotWidget slot, int mouseX, int mouseY, int width, int height) {
        int right = graphics.guiWidth() - SCREEN_MARGIN;
        int x;
        int y;
        if (slot != null) {
            x = slot.getX() + slot.getWidth() + 12;
            if (x + width > right) {
                x = slot.getX() - 12 - width;
            }
            y = slot.getY();
        } else if (rememberedNow() != null) {
            Rect at = PanelSpot.beside(rememberedOn, mouseY - 12, width, height, graphics.guiWidth(),
                    graphics.guiHeight(), SCREEN_MARGIN);
            x = (int) at.x();
            y = (int) at.y();
        } else {
            x = mouseX + 8;
            if (x + width > right && mouseX - 8 - width >= SCREEN_MARGIN) {
                x = mouseX - 8 - width;
            }
            y = mouseY - 12;
        }
        return inside(graphics, x, y, width, height);
    }

    private static int[] inside(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        return new int[] {
            Math.clamp(x, SCREEN_MARGIN, Math.max(SCREEN_MARGIN, graphics.guiWidth() - SCREEN_MARGIN - width)),
            Math.clamp(y, SCREEN_MARGIN, Math.max(SCREEN_MARGIN, graphics.guiHeight() - SCREEN_MARGIN - height))};
    }

    /** The blocky box: shadow, dark outline, lit fill with its bevel; Lite keeps its own pixel frame. */
    private static void frame(MinecraftPainter painter, Theme theme, int x, int y, int width, int height, int rarity) {
        if (game()) {
            gameFrame(painter, x, y, width, height);
            return;
        }
        if (Surfaces.pixel(theme)) {
            pixelFrame(painter, theme, x, y, width, height, rarity);
            return;
        }
        Surfaces.floatShadow(painter, theme, x, y, width, height, 0);
        Surfaces.pixelOutline(painter, theme, x, y, width, height);
        Surfaces.fill(painter, theme, Surfaces.Kind.TOOLTIP, x, y, width, height, 0, Colors.withAlpha(theme.color(ThemeTokens.TOOLTIP_BACKGROUND), 0xFF));
        if (rarity != 0) {
            // Round 11 (Marc): the frame is in the rarity's colour, brightest beside the item.
            int edge = Colors.mix(Themes.night(theme, 0xFF0C0D20), 0xFF000000 | rarity, 0.75f);
            int far = Colors.mix(Themes.night(theme, 0xFF0C0D20), 0xFF000000 | rarity, 0.35f);
            int mid = Colors.mix(edge, far, 0.5f);
            painter.fillHorizontalGradient(x, y, width, 1, 0, edge, mid, 0.5f, far);
            painter.fillHorizontalGradient(x, y + height - 1, width, 1, 0, far, far, 0.5f, far);
            painter.fillGradient(x, y + 1, 1, height - 2, 0, edge, mid, 0.5f, far);
            painter.fillGradient(x + width - 1, y + 1, 1, height - 2, 0, far, far, 0.5f, far);
        }
    }

    /** Classic: the game's own tooltip box, cut corners and the purple line inside the edge. */
    static void gameFrame(MinecraftPainter painter, int x, int y, int w, int h) {
        int fill = 0xFF100010; // solid: the text of a card under it would mix with ours
        painter.fillRect(x + 1, y, w - 2, h, 0, fill);
        painter.fillRect(x, y + 1, 1, h - 2, 0, fill);
        painter.fillRect(x + w - 1, y + 1, 1, h - 2, 0, fill);
        int top = 0x505000FF;
        int foot = 0x5028007F;
        painter.fillRect(x + 1, y + 1, w - 2, 1, 0, top);
        painter.fillRect(x + 1, y + h - 2, w - 2, 1, 0, foot);
        painter.fillGradient(x + 1, y + 2, 1, h - 4, 0, top, Colors.mix(top, foot, 0.5f), 0.5f, foot);
        painter.fillGradient(x + w - 2, y + 2, 1, h - 4, 0, top, Colors.mix(top, foot, 0.5f), 0.5f, foot);
    }

    /**
     * Lite's tooltip (round 7, Marc: "the frame looks really ugly with that bar on top"): the way
     * Hypixel's own pack frames a tooltip, drawn in whole GUI pixels. A deep navy box with its corner
     * pixels cut like the game's, one 1 px frame inset by a pixel in the rarity colour (indigo when
     * there is none), a shade darker toward the foot, small stepped brackets in each corner, and no
     * bar or band.
     */
    private static void pixelFrame(MinecraftPainter painter, Theme theme, int x, int y, int w, int h, int rarityColor) {
        int fill = Colors.withAlpha(theme.color(ThemeTokens.TOOLTIP_BACKGROUND), 0xFF);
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
    }

    /**
     * The width the game splits tooltip lines at before we see them, or 0 for its own 170: ours are
     * wrapped here, in the font they are drawn in, so a line of lore must arrive whole.
     */
    public static int splitWidth() {
        return VanillaStyle.on(VanillaStyle.Area.TOOLTIPS) && (!game() || hoveredItemSlot() != null)
                ? 2000 : 0;
    }

    /**
     * {@code text} wrapped at {@code maxWidth}, balanced (9.6): when the last line would hold a
     * single word, a narrower width that keeps the same number of lines moves a word down.
     */
    static List<FormattedCharSequence> balancedSplit(Font font, net.minecraft.network.chat.Component text,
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

    /** Whether tooltips are drawn in the game's own box. */
    static boolean game() {
        return VanillaStyle.tooltipTheme().id().value().contains("vanilla");
    }

    private static boolean is(FormattedCharSequence text, String mark) {
        return mark.equals(StyledText.firstStyle(text).getInsertion());
    }

    /** The hovered slot of the open container screen when it holds an item, else {@code null}. */
    private static SlotWidget hoveredItemSlot() {
        if (!(Minecraft.getInstance().gui.screen() instanceof AbstractContainerScreen<?> screen)) {
            return null;
        }
        if (!((Object) screen instanceof AbstractContainerScreenInvoker invoker)) {
            return null; // that hook is missing; asked outside a try (splitWidth), so it must not throw
        }
        SlotWidget slot = Optional.ofNullable(invoker.sbu$hoveredSlot()).orElse(null);
        return slot != null && slot.slot().hasItem() ? slot : null;
    }
}
