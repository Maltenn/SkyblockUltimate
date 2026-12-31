package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.core.text.Glossary;
import io.github.maltenn.skyblockultimate.core.ui.CardEffect;
import io.github.maltenn.skyblockultimate.core.ui.Colors;
import io.github.maltenn.skyblockultimate.core.ui.PixelArt;
import io.github.maltenn.skyblockultimate.core.ui.ServerColors;
import io.github.maltenn.skyblockultimate.core.ui.Surfaces;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;
import io.github.maltenn.skyblockultimate.core.ui.Theme;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.domain.item.LoreLayout;
import io.github.maltenn.skyblockultimate.domain.item.LorePatterns;
import io.github.maltenn.skyblockultimate.platform.capture.GlossaryHook;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.UiFonts;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

/**
 * An item's tooltip as a card (design-language.md 9.6, round 8): a header with the item, its name,
 * kind and stars; the lore as sections (statistics, gem slots, enchantments, abilities, text in the
 * game's order). Round 11 (Marc): the price is at the top right, short, and Shift names it and shows
 * what it is made of; Lite and Overhaul show the best enchantments and how many more there are (Ctrl
 * lists them), Classic all of them. Laid out once per content, then only drawn. Every line of
 * the lore is on the card; lines we do not recognise are drawn as text where the game put them.
 */
final class ItemCard {
    static final int PAD = 7;
    private static final int MAX_SMOOTH = 192;
    private static final int MAX_PIXEL = 226;
    private static final int MAX_DENSE = 246;
    private static final int MIN_WIDTH = 112;
    private static final int MIN_ESTIMATE = 178;
    /** The game wraps lore at about this many characters; a shorter line ended on purpose. */
    private static final int WRAPPED_CHARS = 24;
    private static final int MAX_CONTEXT_ROWS = 2;
    private static final int GOLD = 0xFFAA00;

    /**
     * What the card is made from.
     *
     * @param compare whether {@code context} is a comparison: it then stands above what is left of the lore
     */
    record Input(ItemStack stack, SkyblockItem item, PriceCard price, FormattedCharSequence name,
                 List<FormattedCharSequence> lore, List<FormattedCharSequence> context, boolean shift, boolean ctrl,
                 boolean compare) {
    }

    /** What every draw needs. */
    record Brush(GuiGraphicsExtractor graphics, Font font, MinecraftPainter painter, Theme theme, float timeMs) {
    }

    @FunctionalInterface
    private interface Op {
        void draw(Brush brush, int x, int y);
    }

    private record Placed(int y, int height, Op op) {
    }

    /** A part of the body: how wide it would like to be, and how it lies in a given width. */
    private interface Block {
        int natural();

        /** Adds what is drawn from {@code y} on and returns the height used. */
        int place(int y, int width, List<Placed> out);
    }

    private final Theme theme;
    private final Font font;
    private final boolean smooth;
    private final boolean pixel;
    /** The Classic look: the game's box, font and colours, no panels or band. */
    private final boolean classic;
    private final int maxInner;
    private final Input input;
    private final Function<TextPattern, Pattern> patterns;
    private final boolean compact;
    private final int line;
    /** Whether the lore is drawn in the player's language; it is laid out by the English words. */
    private final boolean translate;
    private final int rarity;
    /** The rarity's place among all rarities, 0 for common or none. */
    private final int tier;

    private final List<Placed> header = new ArrayList<>();
    private final List<Placed> body = new ArrayList<>();
    private final List<Placed> footer = new ArrayList<>();
    private int inner;
    int headerHeight;
    int bodyHeight;
    int footerHeight;

    private ItemCard(Theme theme, Font font, Input input, Function<TextPattern, Pattern> patterns, boolean compact) {
        this.theme = theme;
        this.font = font;
        this.input = input;
        this.patterns = patterns;
        this.compact = compact;
        translate = !input.compare() && GlossaryHook.tooltips();
        smooth = UiFonts.smooth();
        classic = TooltipStyle.game();
        pixel = classic || Surfaces.pixel(theme);
        maxInner = smooth ? MAX_SMOOTH : MAX_PIXEL;
        line = smooth && !compact ? 11 : 10;
        List<String> plain = input.lore().stream().map(StyledText::plain).toList();
        LoreLayout layout = LoreLayout.of(plain, i -> TextEffects.marked(input.lore().get(i)), patterns);
        rarity = rarityColor(layout);
        tier = tier(layout);
        build(layout, plain);
    }

    /** The card for this item, tightened when it would be taller than {@code room}; {@code null} if it is no item. */
    static ItemCard of(Theme theme, Font font, Input input, Function<TextPattern, Pattern> patterns, int room) {
        ItemCard card = new ItemCard(theme, font, input, patterns, false);
        if (card.rarity == 0 && input.price() == null) {
            return null;
        }
        return card.height() <= room ? card : new ItemCard(theme, font, input, patterns, true);
    }

    int width() {
        return inner + 2 * PAD;
    }

    int height() {
        return headerHeight + bodyHeight + footerHeight;
    }

    int rarityColor() {
        return rarity;
    }

    private int tier(LoreLayout layout) {
        return layout.rarity().or(() -> input.item() == null ? java.util.Optional.empty()
                : input.item().pet().map(pet -> pet.tier())).map(Enum::ordinal).orElse(0);
    }

    private int rarityColor(LoreLayout layout) {
        var found = layout.rarity();
        if (found.isEmpty() && input.item() != null) {
            found = input.item().pet().map(pet -> pet.tier());
        }
        return found.map(tier -> Id.of("rarity_" + tier.name().toLowerCase(Locale.ROOT)))
                .filter(theme::defines).map(theme::color).orElse(0);
    }

    // ---- layout ----

    private void build(LoreLayout layout, List<String> plain) {
        boolean breakdown = input.shift() && input.price() != null && input.price().estimate();
        List<Block> blocks = new ArrayList<>();
        if (breakdown) {
            breakdown(blocks, input.price());
        } else {
            for (int i = 0; i < layout.sections().size(); i++) {
                section(blocks, layout.sections().get(i), plain, i == 0);
            }
            while (!blocks.isEmpty() && blocks.getLast() instanceof Gap) {
                blocks.removeLast();
            }
        }
        // Round 9 (Marc): the value list is names and amounts; the other features' lines wait for Ctrl.
        List<Block> context = breakdown && !input.ctrl() && !input.context().isEmpty()
                ? List.of(new Text(List.of(text(input.context().size() + " more with Ctrl", TextStyle.CAPTION,
                        theme.color(ThemeTokens.TEXT_MUTED))), false))
                : context();
        if (input.compare()) {
            List<Block> rest = blocks;
            blocks = new ArrayList<>(context);
            context = rest;
        }
        if (!context.isEmpty()) {
            if (!blocks.isEmpty()) {
                blocks.add(new Gap(compact ? 2 : 3));
                // What a menu adds to an item begins with a rule of its own.
                if (!(context.getFirst() instanceof Rule)) {
                    blocks.add(new Rule());
                    blocks.add(new Gap(compact ? 2 : 3));
                }
            }
            blocks.addAll(context);
        }

        Header head = new Header(layout, plain);
        Foot foot = input.price() == null || !input.shift() ? null : new Foot(input.price());
        int natural = Math.max(head.natural(), foot == null ? 0 : foot.natural());
        for (Block block : blocks) {
            natural = Math.max(natural, block.natural());
        }
        int least = breakdown ? MIN_ESTIMATE : MIN_WIDTH;
        inner = Math.clamp(natural, least, MAX_DENSE);

        headerHeight = head.place(0, inner, header);
        int y = blocks.isEmpty() ? 0 : compact ? 4 : 6;
        for (Block block : blocks) {
            y += block.place(y, inner, body);
        }
        bodyHeight = blocks.isEmpty() ? 0 : y + (compact ? 4 : 6);
        footerHeight = foot == null ? 0 : foot.place(0, inner, footer);
    }

    private void section(List<Block> blocks, LoreLayout.Section section, List<String> plain, boolean first) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (int i = section.from(); i < section.to(); i++) {
            lines.add(StyledText.stripIndent(input.lore().get(i)));
        }
        switch (section.kind()) {
            case GAP -> {
                if (!first && !(blocks.isEmpty() || blocks.getLast() instanceof Gap)) {
                    blocks.add(new Gap(compact ? 3 : 5));
                }
            }
            case RULE -> {
                gap(blocks);
                blocks.add(new Rule());
                blocks.add(new Gap(compact ? 3 : 4));
            }
            case STATS -> blocks.add(new Stats(lines));
            case GEMS -> {
                gap(blocks);
                blocks.add(new Sockets(lines.getFirst()));
            }
            case ENCHANTS -> blocks.add(classic ? new Panel(null, null, -1, lines.stream().map(this::lore).map(ItemCard::light).toList())
                    : new Enchants(lines));
            case ABILITY -> {
                gap(blocks);
                List<FormattedCharSequence> text = new ArrayList<>();
                for (int i = 1; i < lines.size(); i++) {
                    if (!section.costs().contains(section.from() + i)) {
                        text.add(lines.get(i));
                    }
                }
                Style titleStyle = StyledText.firstStyle(lines.getFirst());
                int color = titleStyle.getColor() == null ? GOLD : titleStyle.getColor().getValue();
                int slash = section.side().indexOf('/');
                float worn = slash == 1 && section.side().endsWith("worn")
                        ? (section.side().charAt(0) - '0') / (float) Math.max(1, section.side().charAt(2) - '0') : -1;
                blocks.add(new Panel(text(section.title(), TextStyle.MEDIUM, server(color)),
                        translate ? GlossaryHook.word("button", section.side()) : section.side(), worn, prose(text)));
            }
            case PROGRESS -> {
                gap(blocks);
                blocks.add(new Progress(section, lines));
            }
            default -> blocks.add(new Text(prose(lines), true));
        }
    }

    /** Lore as paragraphs in our font. */
    private List<FormattedCharSequence> prose(List<FormattedCharSequence> lines) {
        return translate ? paragraphs(lines).stream().map(text -> lore(StyledText.translated(text, Glossary.Place.LINES))).toList()
                : paragraphs(lines.stream().map(this::lore).toList());
    }

    private void gap(List<Block> blocks) {
        if (!blocks.isEmpty() && !(blocks.getLast() instanceof Gap)) {
            blocks.add(new Gap(compact ? 2 : 3));
        }
    }

    /** Lines other features added to the item: a few at once, the rest and the upgrade detail with Shift. */
    private List<Block> context() {
        List<Block> rows = new ArrayList<>();
        int shown = input.shift() || input.compare() || input.context().size() <= MAX_CONTEXT_ROWS + 1 ? input.context().size() : MAX_CONTEXT_ROWS;
        for (FormattedCharSequence text : input.context().subList(0, shown)) {
            String plain = StyledText.plain(text);
            int colon = plain.indexOf(": ");
            if (colon > 0 && colon < 28) {
                int at = plain.codePointCount(0, colon);
                rows.add(new Pair(flat(StyledText.slice(text, 0, at), TextStyle.BODY, theme.color(ThemeTokens.TEXT_MUTED)),
                        own(StyledText.slice(text, at + 2, Integer.MAX_VALUE))));
            } else {
                rows.add(new Text(List.of(own(text)), true));
            }
        }
        if (shown < input.context().size()) {
            rows.add(new Text(List.of(text(input.context().size() - shown + " more with Shift", TextStyle.CAPTION,
                    theme.color(ThemeTokens.TEXT_MUTED))), false));
        }
        return rows;
    }

    private void breakdown(List<Block> blocks, PriceCard price) {
        for (int i = 0; i < price.rows().size(); i++) {
            if (i > 0) {
                blocks.add(new Gap(compact ? 1 : 2));
                blocks.add(new Rule());
                blocks.add(new Gap(compact ? 1 : 2));
            }
            blocks.add(new Amount(price.rows().get(i), true));
        }
    }

    private void notes(List<Block> blocks, PriceCard price) {
        if (!price.notes().isEmpty()) {
            blocks.add(new Gap(3));
            for (String note : price.notes()) {
                blocks.add(new Text(List.of(text(note, TextStyle.CAPTION,
                        theme.color(note.startsWith("No price") ? ThemeTokens.WARNING : ThemeTokens.TEXT_MUTED))), true));
            }
        }
    }

    // ---- blocks ----

    private record Gap(int height) implements Block {
        @Override
        public int natural() {
            return 0;
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            return height;
        }
    }

    private final class Rule implements Block {
        @Override
        public int natural() {
            return 0;
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            int argb = Colors.scaleAlpha(theme.color(ThemeTokens.DIVIDER), 0.8f);
            out.add(new Placed(y, 1, (brush, x, top) -> brush.painter().fillRect(x, top, width, 1, 0, argb)));
            return 1;
        }
    }

    /** Lines of lore in their own colours, wrapped where they are too long. */
    private final class Text implements Block {
        private final List<FormattedCharSequence> lines;
        private final boolean wrap;

        Text(List<FormattedCharSequence> lines, boolean wrap) {
            this.lines = lines;
            this.wrap = wrap;
        }

        @Override
        public int natural() {
            int bars = widest(lines.stream().filter(StyledText::startsWithBar).toList());
            return Math.max(Math.min(maxInner, widest(lines)), bars);
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            int used = 0;
            int characters = 0;
            for (FormattedCharSequence text : wrapped(lines, width)) {
                int offset = characters;
                characters += 7;
                out.add(new Placed(y + used, line, (brush, x, top) -> print(brush, text, x, top, offset)));
                used += line;
            }
            return used;
        }
    }

    /**
     * {@code +325 Damage}, two beside each other: the value in its statistic's colour, bonuses quiet at
     * the right. Lite and Classic list them in rows, the name at the left and the value at the right.
     */
    private final class Stats implements Block {
        private record Cell(FormattedCharSequence value, FormattedCharSequence name, FormattedCharSequence bonus,
                            int width, int bonusWidth) {
        }

        private final List<Cell> cells = new ArrayList<>();
        private static final int COLUMN_GAP = 10;

        Stats(List<FormattedCharSequence> lines) {
            for (FormattedCharSequence text : lines) {
                String plain = StyledText.plain(text);
                Matcher stat = patterns.apply(LorePatterns.STAT).matcher(plain.stripTrailing());
                Matcher score = patterns.apply(LorePatterns.GEAR_SCORE).matcher(plain.stripTrailing());
                String name;
                int valueFrom;
                int valueTo;
                if (stat.matches()) {
                    name = stat.group("name");
                    valueFrom = plain.codePointCount(0, stat.start("value"));
                    valueTo = plain.codePointCount(0, stat.end("value"));
                } else if (score.matches()) {
                    name = "Gear Score";
                    valueFrom = plain.codePointCount(0, score.start("value"));
                    valueTo = plain.codePointCount(0, score.end("value"));
                } else {
                    cells.add(new Cell(lore(text), null, null, font.width(lore(text)), 0));
                    continue;
                }
                TextStyle large = TextStyle.CARD_TITLE.withWeight(TextStyle.Weight.MEDIUM);
                FormattedCharSequence value = look(StyledText.slice(text, valueFrom, valueTo), large);
                int code = StatColors.code(name);
                if (code >= 0) {
                    value = flat(value, null, server(ServerColors.vanilla(code)));
                }
                FormattedCharSequence label = text(translate ? GlossaryHook.word("stat", name) : name, TextStyle.BODY,
                        theme.color(ThemeTokens.TEXT_SECONDARY));
                // The bonuses (reforge, potato books, gems) wait for Ctrl, so the totals stand in two columns.
                FormattedCharSequence bonus = !classic && !input.ctrl() || valueTo >= plain.codePointCount(0, plain.length()) ? null
                        : look(StyledText.stripLeading(StyledText.slice(text, valueTo, Integer.MAX_VALUE)), TextStyle.CAPTION);
                bonus = bonus == null ? null : quiet(bonus);
                cells.add(new Cell(value, label, bonus, font.width(value) + 4 + font.width(label),
                        bonus == null ? 0 : font.width(bonus)));
            }
        }

        @Override
        public int natural() {
            int most = 0;
            for (int i = 0; i < cells.size(); i++) {
                Cell cell = cells.get(i);
                most = Math.max(most, cell.width() + (cell.bonus() == null ? 0 : COLUMN_GAP + cell.bonusWidth())
                        + (pixel ? COLUMN_GAP : 0));
                if (!pixel && cell.bonus() == null && i + 1 < cells.size() && cells.get(i + 1).bonus() == null) {
                    most = Math.max(most, 2 * Math.max(cell.width(), cells.get(i + 1).width()) + COLUMN_GAP);
                }
            }
            return Math.min(maxInner, most);
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            int row = compact ? line : 12;
            if (pixel) {
                for (int i = 0; i < cells.size(); i++) {
                    Cell cell = cells.get(i);
                    out.add(new Placed(y + i * line, line, (brush, x, top) -> row(brush, cell, x, top, width)));
                }
                return cells.size() * line;
            }
            int half = (width + COLUMN_GAP) / 2;
            int used = 0;
            for (int i = 0; i < cells.size(); i++) {
                Cell cell = cells.get(i);
                Cell beside = i + 1 < cells.size() && cell.bonus() == null && cells.get(i + 1).bonus() == null
                        && cell.width() <= half - COLUMN_GAP && cells.get(i + 1).width() <= width - half
                        ? cells.get(i + 1) : null;
                out.add(new Placed(y + used, row, (brush, x, top) -> {
                    cell(brush, cell, x, top);
                    if (beside != null) {
                        cell(brush, beside, x + half, top);
                    }
                }));
                used += row;
                if (beside != null) {
                    i++;
                } else if (cell.bonus() != null) {
                    boolean fits = cell.width() + 6 + cell.bonusWidth() <= width;
                    int at = y + used - (fits ? row : 0);
                    out.add(new Placed(at, line, (brush, x, top) ->
                            print(brush, cell.bonus(), x + width - cell.bonusWidth(), top, 0)));
                    used += fits ? 0 : line;
                }
            }
            return used;
        }

        private void row(Brush brush, Cell cell, int x, int y, int width) {
            if (cell.name() == null) {
                print(brush, cell.value(), x, y, 0);
                return;
            }
            int right = x + width - font.width(cell.value());
            print(brush, cell.name(), x, y, 0);
            print(brush, cell.value(), right, y, 0);
            if (cell.bonus() != null && right - 4 - cell.bonusWidth() >= x + font.width(cell.name()) + 4) {
                print(brush, cell.bonus(), right - 4 - cell.bonusWidth(), y, 0);
            }
        }

        private void cell(Brush brush, Cell cell, int x, int y) {
            print(brush, cell.value(), x, y, 0);
            if (cell.name() != null) {
                print(brush, cell.name(), x + font.width(cell.value()) + 4, y, 0);
            }
        }
    }

    /** The gem slots as sockets, with what is set in them. */
    private final class Sockets implements Block {
        private static final int SIZE = 13;
        private final List<FormattedCharSequence> gems = new ArrayList<>();
        private final List<Integer> edges = new ArrayList<>();
        private final FormattedCharSequence label;

        Sockets(FormattedCharSequence text) {
            boolean[] inside = {false};
            int[] at = {0};
            text.accept((index, style, codepoint) -> {
                int i = at[0]++;
                if (codepoint == '[') {
                    inside[0] = true;
                    edges.add(style.getColor() == null ? 0x555555 : style.getColor().getValue());
                } else if (codepoint == ']') {
                    inside[0] = false;
                } else if (inside[0] && gems.size() < edges.size()) {
                    gems.add(look(StyledText.slice(text, i, i + 1), null));
                }
                return true;
            });
            label = text(gemNames(), TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED));
        }

        private String gemNames() {
            if (input.item() == null || input.item().gems().isEmpty()) {
                return "";
            }
            Map<?, ?> types = input.item().attribute(ItemReader.GEM_TYPES).filter(Map.class::isInstance)
                    .map(Map.class::cast).orElse(Map.of());
            Map<String, Integer> counted = new LinkedHashMap<>();
            input.item().gems().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(gem -> {
                String slot = gem.getKey();
                int cut = slot.lastIndexOf('_');
                String type = types.get(slot) instanceof String t ? t : cut > 0 ? slot.substring(0, cut) : slot;
                counted.merge(title(gem.getValue()) + " " + title(type), 1, Integer::sum);
            });
            List<String> names = new ArrayList<>();
            counted.forEach((name, count) -> names.add(count > 1 ? count + " " + name : name));
            return String.join(", ", names);
        }

        @Override
        public int natural() {
            return Math.min(maxInner, gems.size() * (SIZE + 3) + 3 + font.width(label));
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            int iconsWidth = gems.size() * (SIZE + 3) + 3;
            List<FormattedCharSequence> names = wrapped(List.of(label), Math.max(60, width - iconsWidth));
            boolean below = iconsWidth + widest(names) > width;
            out.add(new Placed(y, SIZE, (brush, x, top) -> {
                for (int i = 0; i < gems.size(); i++) {
                    int left = x + i * (SIZE + 3);
                    int edge = 0xFF000000 | server(edges.get(i));
                    brush.painter().fillRect(left, top, SIZE, SIZE, 0, Colors.mix(edge, 0xFF05060F, 0.35f));
                    brush.painter().fillRect(left + 1, top + 1, SIZE - 2, SIZE - 2, 0,
                            theme.color(ThemeTokens.SURFACE_SUNKEN));
                    FormattedCharSequence gem = gems.get(i);
                    brush.graphics().text(font, gem, left + (SIZE + 1 - font.width(gem)) / 2, top + 3, -1, true);
                }
            }));
            int textY = below ? y + SIZE + 2 : y + Math.max(0, (SIZE - names.size() * 9) / 2) + 1;
            for (FormattedCharSequence name : names) {
                int left = below ? 0 : iconsWidth;
                out.add(new Placed(textY, 9, (brush, x, top) -> print(brush, name, x + left, top, 0)));
                textY += 9;
            }
            return Math.max(SIZE, textY - y) + 2;
        }
    }

    /** The ultimate as a foil heading, the others in two or three columns, maxed ones in the rainbow. */
    private final class Enchants implements Block {
        private record Entry(FormattedCharSequence text, FormattedCharSequence count, int width, boolean best) {
            int level() {
                String plain = StyledText.plain(text).strip();
                int total = 0;
                int last = 0;
                for (int i = plain.length() - 1; i > plain.lastIndexOf(' '); i--) {
                    int value = "IVXLC".indexOf(plain.charAt(i)) < 0 ? 0
                            : new int[] {1, 5, 10, 50, 100}["IVXLC".indexOf(plain.charAt(i))];
                    total += value < last ? -value : value;
                    last = Math.max(last, value);
                }
                return total;
            }
        }

        private static final int COLUMN_GAP = 8;
        private final List<Entry> ultimates = new ArrayList<>();
        private final List<Entry> grid = new ArrayList<>();
        private final List<Entry> counted = new ArrayList<>();
        private static final int FEW = 7;
        private final FormattedCharSequence more;
        private final int columns;
        private final int column;

        Enchants(List<FormattedCharSequence> lines) {
            int single = 0;
            for (FormattedCharSequence text : lines) {
                int before = ultimates.size() + grid.size() + counted.size();
                read(text);
                single += ultimates.size() + grid.size() + counted.size() - before <= 1 ? 1 : 0;
            }
            int hidden = input.ctrl() || TooltipStyle.allEnchants() ? 0 : keepBest();
            more = hidden == 0 ? null : text("+" + hidden + " more with Ctrl", TextStyle.CAPTION,
                    theme.color(ThemeTokens.TEXT_MUTED));
            int widest = grid.stream().mapToInt(Entry::width).max().orElse(0);
            boolean list = lines.size() > 2 && single == lines.size();
            int fit = list ? 1 : grid.size() > 9 && 3 * widest + 2 * COLUMN_GAP <= MAX_DENSE ? 3
                    : 2 * widest + COLUMN_GAP <= maxInner ? 2 : 1;
            columns = Math.clamp(grid.size(), 1, fit);
            column = widest;
        }

        /** Leaves the best few: maxed before others, then the higher level; returns how many it took out. */
        private int keepBest() {
            List<Entry> rest = new ArrayList<>(grid);
            rest.addAll(counted);
            rest.sort(java.util.Comparator.comparing(Entry::best).thenComparing(Entry::level).reversed());
            int keep = Math.max(0, FEW - ultimates.size());
            if (rest.size() <= keep + 1) {
                return 0;
            }
            List<Entry> gone = rest.subList(keep, rest.size());
            grid.removeAll(gone);
            counted.removeAll(gone);
            return gone.size();
        }

        private void read(FormattedCharSequence text) {
            List<int[]> runs = new ArrayList<>();
            List<LoreSpan.Role> roles = new ArrayList<>();
            int[] at = {0};
            text.accept((index, style, codepoint) -> {
                int i = at[0]++;
                LoreSpan.Role role = TextEffects.role(style);
                if (role == LoreSpan.Role.TEXT) {
                    return true;
                }
                if (!roles.isEmpty() && roles.getLast() == role && runs.getLast()[1] == i) {
                    runs.getLast()[1] = i + 1;
                } else {
                    roles.add(role);
                    runs.add(new int[] {i, i + 1});
                }
                return true;
            });
            if (roles.stream().allMatch(role -> role == LoreSpan.Role.ENCHANT_COUNT) && !counted.isEmpty()) {
                // "4.5k / 5k to V": how far the enchantment above is, in place of its bare count.
                counted.add(new Entry(counted.getLast().text(), flat(StyledText.stripLeading(text), TextStyle.CAPTION,
                        theme.color(ThemeTokens.TEXT_MUTED)), counted.getLast().width(), counted.removeLast().best()));
                return;
            }
            for (int i = 0; i < runs.size(); i++) {
                if (roles.get(i) == LoreSpan.Role.ENCHANT_COUNT) {
                    continue;
                }
                FormattedCharSequence count = i + 1 < runs.size() && roles.get(i + 1) == LoreSpan.Role.ENCHANT_COUNT
                        ? flat(StyledText.stripLeading(slice(text, runs.get(i + 1))), TextStyle.CAPTION,
                                theme.color(ThemeTokens.TEXT_MUTED)) : null;
                boolean ultimate = roles.get(i) == LoreSpan.Role.ENCHANT_ULTIMATE;
                FormattedCharSequence label = label(slice(text, runs.get(i)), ultimate
                        ? TextStyle.CARD_TITLE.withWeight(TextStyle.Weight.MEDIUM) : TextStyle.BODY);
                Entry entry = new Entry(label, count, font.width(label),
                        roles.get(i) == LoreSpan.Role.ENCHANT_MAX);
                (ultimate ? ultimates : count != null ? counted : grid).add(entry);
            }
        }

        /** The name in the quiet text colour and its level a step darker; marked colours move over both. */
        private FormattedCharSequence label(FormattedCharSequence text, TextStyle style) {
            String plain = StyledText.plain(text);
            int level = plain.codePointCount(0, Math.max(0, plain.lastIndexOf(' ')));
            int name = theme.color(ThemeTokens.TEXT_SECONDARY) & 0xFFFFFF;
            int numeral = theme.color(ThemeTokens.TEXT_MUTED) & 0xFFFFFF;
            FormattedCharSequence styled = StyledText.restyle(text,
                    new StyledText.Look(ServerColors.Where.TOOLTIP, smooth ? style : null, -1));
            return sink -> {
                int[] at = {0};
                return styled.accept((index, s, codepoint) -> sink.accept(index,
                        s.withColor(at[0]++ < level ? name : numeral).withBold(false), codepoint));
            };
        }

        private FormattedCharSequence slice(FormattedCharSequence text, int[] run) {
            return StyledText.slice(text, run[0], run[1]);
        }

        @Override
        public int natural() {
            int most = columns * column + (columns - 1) * COLUMN_GAP;
            for (Entry entry : ultimates) {
                most = Math.max(most, entry.width());
            }
            for (Entry entry : counted) {
                most = Math.max(most, entry.width() + 12 + font.width(entry.count()));
            }
            return most;
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            int used = 0;
            for (Entry entry : ultimates) {
                out.add(new Placed(y + used, 15, (brush, x, top) -> {
                    print(brush, entry.text(), x, top, 0);
                    int pink = theme.color(Id.of("rarity_mythic"));
                    brush.painter().fillHorizontalGradient(x, top + 12, width, 1, 0, Colors.withAlpha(pink, 0xB0),
                            Colors.withAlpha(pink, 0x50), 0.5f, Colors.withAlpha(pink, 0));
                }));
                used += compact ? 15 : 16;
            }
            int step = columns == 1 ? width : Math.min((width + COLUMN_GAP) / columns, column + 26);
            for (int i = 0; i < grid.size(); i += columns) {
                List<Entry> row = grid.subList(i, Math.min(grid.size(), i + columns));
                int first = i * 5;
                out.add(new Placed(y + used, line, (brush, x, top) -> {
                    for (int c = 0; c < row.size(); c++) {
                        print(brush, row.get(c).text(), x + c * step, top, first + c * 9);
                    }
                }));
                used += line;
            }
            for (int i = 0; i < counted.size(); i++) {
                Entry entry = counted.get(i);
                int offset = i * 6 + 4;
                out.add(new Placed(y + used, line, (brush, x, top) -> {
                    print(brush, entry.text(), x, top, offset);
                    print(brush, entry.count(), x + width - font.width(entry.count()), top, 0);
                }));
                used += line;
            }
            if (more != null) {
                out.add(new Placed(y + used, line, (brush, x, top) -> print(brush, more, x, top, 0)));
                used += line;
            }
            return used;
        }
    }

    /** An ability or a set bonus on a raised block: name, what it costs, then what it does. */
    private final class Panel implements Block {
        private final int inset = classic ? 0 : 5;
        private final FormattedCharSequence title;
        private final FormattedCharSequence side;
        private final float worn;
        private final List<FormattedCharSequence> lines;

        Panel(FormattedCharSequence title, String side, float worn, List<FormattedCharSequence> lines) {
            this.title = title;
            this.side = side == null || side.isEmpty() ? null : text(side, TextStyle.CHIP, theme.color(ThemeTokens.TEXT));
            this.worn = worn;
            this.lines = lines;
        }

        private int sideWidth() {
            return side == null ? 0 : font.width(side) + 8;
        }

        @Override
        public int natural() {
            int top = title == null ? 0 : font.width(title) + (side == null ? 0 : 8 + sideWidth());
            return Math.min(maxInner, Math.max(top, Math.min(widest(lines), maxInner - 24)) + 2 * inset);
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            int room = width - 2 * inset;
            List<FormattedCharSequence> text = wrapped(lines, room);
            boolean sideBelow = title != null && side != null && font.width(title) + 6 + sideWidth() > room;
            int head = title == null ? 0 : (line + 1) * (sideBelow ? 2 : 1) + (text.isEmpty() ? 0 : 1);
            int meter = worn >= 0 ? 5 : 0;
            int height = 4 + head + meter + text.size() * line + 3;
            out.add(new Placed(y, height, (brush, x, top) -> {
                if (classic) {
                    // The game's tooltip has no panels.
                } else if (pixel) {
                    brush.painter().fillRect(x, top, width, height, 0, 0x52000000);
                    Surfaces.bevel(brush.painter(), x, top, width, height, true, 0x24C4C0FF, 0x66000000);
                } else {
                    Surfaces.fill(brush.painter(), theme, Surfaces.Kind.RAISED, x, top, width, height, 0,
                            theme.color(ThemeTokens.SURFACE_RAISED));
                }
                int ty = top + 4;
                if (title != null) {
                    print(brush, title, x + inset, ty, 0);
                    if (side != null) {
                        int sx = x + width - inset - sideWidth() + 2;
                        int sy = ty + (sideBelow ? line + 1 : 0);
                        if (worn < 0) {
                            keycap(brush, sx, sy - 2, sideWidth(), 12, false);
                        }
                        print(brush, side, sx + 4 + (worn < 0 ? 0 : 2), sy, 0);
                    }
                }
            }));
            int ty = y + 4 + head;
            if (worn >= 0) {
                int at = ty - 1;
                out.add(new Placed(at, 4, (brush, x, top) -> meter(brush, x + inset, top, room, 3, worn, false)));
                ty += meter;
            }
            for (int i = 0; i < text.size(); i++) {
                FormattedCharSequence row = text.get(i);
                int offset = i * 7;
                out.add(new Placed(ty, line, (brush, x, top) -> print(brush, row, x + inset, top, offset)));
                ty += line;
            }
            return height + (compact ? 1 : 2);
        }
    }

    /** Fuel or pet level: what it is, how much, and a meter. */
    private final class Progress implements Block {
        private final FormattedCharSequence left;
        private final FormattedCharSequence right;
        private final float fraction;
        private final boolean fuel;

        Progress(LoreLayout.Section section, List<FormattedCharSequence> lines) {
            FormattedCharSequence first = lines.getFirst();
            String plain = StyledText.plain(first);
            int colon = plain.indexOf(": ");
            fuel = lines.size() == 1 && patterns.apply(LorePatterns.FUEL).matcher(plain.strip()).matches();
            fraction = (float) section.fraction();
            if (lines.size() > 1) {
                left = lore(translate ? StyledText.translated(first, Glossary.Place.LINES) : first);
                // Our meter stands in for the game's bar.
                right = lore(StyledText.stripLeading(lines.get(1)));
            } else if (colon > 0) {
                int at = plain.codePointCount(0, colon);
                left = lore(StyledText.slice(first, 0, at));
                right = lore(StyledText.slice(first, at + 2, Integer.MAX_VALUE));
            } else {
                left = lore(first);
                right = FormattedCharSequence.EMPTY;
            }
        }

        @Override
        public int natural() {
            return Math.min(maxInner, font.width(left) + 12 + font.width(right));
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            boolean stacked = font.width(left) + 6 + font.width(right) > width;
            int text = stacked ? 2 * line : line;
            out.add(new Placed(y, text + 6, (brush, x, top) -> {
                print(brush, left, x, top, 0);
                print(brush, right, stacked ? x : x + width - font.width(right), top + (stacked ? line : 0), 0);
                meter(brush, x, top + text, width, 4, fraction, fuel);
            }));
            return text + 6;
        }
    }

    /** A label at the left and its value at the right. */
    private final class Pair implements Block {
        private final FormattedCharSequence label;
        private final FormattedCharSequence value;

        Pair(FormattedCharSequence label, FormattedCharSequence value) {
            this.label = label;
            this.value = value;
        }

        @Override
        public int natural() {
            return Math.min(maxInner, font.width(label) + 10 + font.width(value));
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            int room = width - font.width(label) - 8;
            List<FormattedCharSequence> rows = font.width(value) <= room ? List.of(value)
                    : wrapped(List.of(value), Math.max(width / 2, room));
            boolean below = widest(rows) > room;
            int first = below ? line : 0;
            out.add(new Placed(y, line, (brush, x, top) -> print(brush, label, x, top, 0)));
            for (int i = 0; i < rows.size(); i++) {
                FormattedCharSequence row = rows.get(i);
                out.add(new Placed(y + first + i * line, line, (brush, x, top) ->
                        print(brush, row, x + width - font.width(row), top, 0)));
            }
            return first + rows.size() * line;
        }
    }

    /** One amount of the value breakdown: what it is and what it adds, nothing else (round 9, Marc). */
    private final class Amount implements Block {
        private final FormattedCharSequence label;
        private final FormattedCharSequence amount;

        Amount(PriceCard.Row row, boolean strong) {
            label = text(row.label(), strong ? TextStyle.BODY : TextStyle.CAPTION,
                    theme.color(strong ? ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED));
            amount = text((row.added() ? "+" : "") + coins(row.coins()), strong ? TextStyle.MEDIUM : TextStyle.CAPTION,
                    theme.color(strong ? row.added() ? ThemeTokens.TEXT_SECONDARY : ThemeTokens.TEXT : ThemeTokens.TEXT_MUTED));
        }

        @Override
        public int natural() {
            return Math.min(smooth ? 214 : MAX_DENSE, font.width(label) + 10 + font.width(amount));
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            int amountWidth = font.width(amount);
            out.add(new Placed(y, line, (brush, x, top) -> {
                print(brush, label, x, top, 0);
                print(brush, amount, x + width - amountWidth, top, 0);
            }));
            return line;
        }
    }

    /** The item in its well, its name, what kind of item it is, and its stars. */
    private final class Header implements Block {
        private static final int PRICE_GAP = 10;
        private final int well;
        private final FormattedCharSequence name;
        private final FormattedCharSequence kind;
        private final int stars;
        private final int masterStars;
        private final boolean raised;
        private final FormattedCharSequence price;

        Header(LoreLayout layout, List<String> plain) {
            well = input.stack() == null || input.stack().isEmpty() ? 0 : compact ? 20 : 36;
            String full = StyledText.plain(input.name());
            LoreLayout.Name read = LoreLayout.name(full, patterns);
            int from = 0;
            String level = "";
            Matcher pet = patterns.apply(ItemReader.PET_LEVEL).matcher(full.strip());
            if (pet.matches()) {
                level = "LEVEL " + pet.group("level");
                int close = full.indexOf(']') + 1;
                from = full.codePointCount(0, close);
            }
            int to = read.stars() == 0 ? Integer.MAX_VALUE : full.codePointCount(0, full.indexOf(read.text()))
                    + read.text().codePointCount(0, read.text().length());
            FormattedCharSequence cut = StyledText.stripLeading(StyledText.slice(input.name(), from, to));
            if (translate && input.item() == null) {
                cut = StyledText.translated(cut, Glossary.Place.NAMES);
            }
            FormattedCharSequence large = named(cut, TextStyle.TITLE);
            int room = maxInner - (well == 0 ? 0 : well + 6);
            name = !compact && font.width(large) <= room ? large : named(cut, TextStyle.CARD_TITLE);
            stars = read.stars();
            masterStars = read.masterStars();
            String words = "";
            if (layout.rarityLine().isPresent()) {
                String text = plain.get(layout.rarityLine().getAsInt()).strip();
                String tier = layout.rarity().orElseThrow().name().replace('_', ' ');
                words = (text.contains("SHINY ") ? "SHINY " : "") + tier + (layout.type().isEmpty() ? "" : " " + layout.type());
            } else if (input.item() != null && input.item().pet().isPresent()) {
                words = input.item().pet().get().tier().name();
            }
            if (!level.isEmpty() && !words.isEmpty()) {
                words += " PET";
            }
            if (translate) {
                words = GlossaryHook.plain(Glossary.Place.LINES, words);
            }
            if (!level.isEmpty()) {
                words = words.isEmpty() ? level : words + " · " + level;
            }
            int color = rarity == 0 ? theme.color(ThemeTokens.TEXT_MUTED) : rarity;
            kind = words.isEmpty() ? null : text(words, TextStyle.CHIP,
                    Colors.mix(0xFF000000 | color, 0xFF000000 | theme.color(ThemeTokens.TEXT), pixel ? 0 : 0.18f));
            raised = input.item() != null && input.item().recombobulated();
            price = input.price() == null ? null : text(shortCoins(input.price().coins()),
                    TextStyle.CARD_TITLE.withWeight(TextStyle.Weight.MEDIUM), classic ? GOLD : 0xFFD27A);
        }

        /** The name in the game's colours, or in the rarity colour of our table; the player's own name in theirs. */
        private FormattedCharSequence named(FormattedCharSequence text, TextStyle style) {
            FormattedCharSequence styled = look(text, style);
            if (TooltipStyle.OWN_NAME.equals(StyledText.firstStyle(text).getInsertion())) return styled;
            if (rarity != 0 && pixel && !classic) {
                // Lighter than the band it stands on: the game's dark purple would sink into it.
                return flat(styled, null, Colors.mix(0xFF000000 | rarity, 0xFFFFFFFF, 0.3f));
            }
            return rarity != 0 && VanillaStyle.remapColors() && !pixel ? flat(styled, null, rarity) : styled;
        }

        private int textWidth() {
            int kindWidth = kind == null ? 0 : font.width(kind) + (raised ? 9 : 0);
            int starsWidth = stars == 0 ? 0 : stars * (PixelArt.STAR + 1) + (masterStars == 0 ? 0 : 3 + masterStars * (PixelArt.STAR + 1));
            int priced = price == null ? 0 : PRICE_GAP + font.width(price);
            // Beside the name; a name too long for that has it beside the kind.
            return Math.max(font.width(name) + (beside(maxInner) ? priced : 0),
                    Math.max(kindWidth + (beside(maxInner) ? 0 : priced), starsWidth));
        }

        private boolean beside(int width) {
            return price == null || (well == 0 ? 0 : well + 6) + font.width(name) + PRICE_GAP + font.width(price) <= width;
        }

        @Override
        public int natural() {
            return (well == 0 ? 0 : well + 6) + textWidth();
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            int nameLine = compact ? 11 : 13;
            int rows = nameLine + (kind == null ? 0 : 9) + (stars == 0 ? 0 : PixelArt.STAR + 2);
            int pad = compact ? 4 : 6;
            int height = Math.max(well, rows) + 2 * pad + 1;
            int left = well == 0 ? 0 : well + 6;
            out.add(new Placed(y, height, (brush, x, top) -> {
                if (well > 0) {
                    well(brush, x, top + (height - 1 - well) / 2);
                }
                int ty = top + (height - 1 - rows) / 2 + 1;
                print(brush, name, x + left, ty, 0);
                if (price != null) {
                    print(brush, price, x + width - font.width(price), ty + (beside(width) ? 0 : nameLine - 1), 0);
                }
                ty += nameLine;
                if (kind != null) {
                    print(brush, kind, x + left, ty, 0);
                    if (raised) {
                        chevron(brush, x + left + font.width(kind) + 3, ty + (smooth ? 1 : 2));
                    }
                    ty += 10;
                }
                for (int i = 0; i < stars + masterStars; i++) {
                    boolean master = i >= stars;
                    PixelArt.star(brush.painter(), x + left + i * (PixelArt.STAR + 1) + (master ? 3 : 0), ty,
                            master ? 0xFF5C6E : 0xFFC247);
                }
            }));
            return height;
        }

        private void well(Brush brush, int x, int y) {
            MinecraftPainter out = brush.painter();
            int glow = rarity == 0 ? theme.color(ThemeTokens.ACCENT) : 0xFF000000 | rarity;
            out.fillRect(x, y, well, well, 0, Colors.mix(Themes.night(theme, 0xFF05060F), glow, 0.5f));
            int night = Themes.night(theme, 0xFF0B0C1D);
            out.fillGradient(x + 1, y + 1, well - 2, well - 2, 0, Colors.mix(night, glow, 0.10f),
                    Colors.mix(night, glow, 0.16f), 0.5f, Colors.mix(night, glow, 0.30f));
            Surfaces.bevel(out, x + 1, y + 1, well - 2, well - 2, true, Colors.withAlpha(glow, 0x40), 0x80000000);
            int scale = well >= 36 ? 2 : 1;
            brush.graphics().pose().pushMatrix();
            brush.graphics().pose().translate(x + (well - 16 * scale) / 2f, y + (well - 16 * scale) / 2f);
            brush.graphics().pose().scale(scale);
            brush.graphics().item(input.stack(), 0, 0);
            brush.graphics().pose().popMatrix();
        }

        /** Two small arrows up after the kind: the item's rarity was raised with a Recombobulator. */
        private void chevron(Brush brush, int x, int y) {
            int color = 0xFF000000 | rarity;
            for (int i = 0; i < 2; i++) {
                int top = y + i * 3;
                brush.painter().fillRect(x + 2, top, 1, 1, 0, color);
                brush.painter().fillRect(x + 1, top + 1, 1, 1, 0, color);
                brush.painter().fillRect(x + 3, top + 1, 1, 1, 0, color);
                brush.painter().fillRect(x, top + 2, 1, 1, 0, color);
                brush.painter().fillRect(x + 4, top + 2, 1, 1, 0, color);
            }
        }
    }

    /** Shift: what the price is, the whole amount, and what it is made of. */
    private final class Foot implements Block {
        private final PriceCard price;
        private final FormattedCharSequence label;
        private final FormattedCharSequence amount;
        private final FormattedCharSequence tag;
        private final List<Block> rows = new ArrayList<>();

        Foot(PriceCard price) {
            this.price = price;
            label = text(pixel ? price.label() : price.label().toUpperCase(Locale.ROOT), TextStyle.CHIP,
                    theme.color(ThemeTokens.TEXT_MUTED));
            amount = text(coins(price.coins()), TextStyle.CARD_TITLE.withWeight(TextStyle.Weight.MEDIUM),
                    pixel ? server(GOLD) : theme.color(ThemeTokens.TEXT));
            tag = price.tag().isEmpty() ? null : text(price.tag(), TextStyle.CAPTION, theme.color(ThemeTokens.TEXT_MUTED));
            if (!price.estimate()) {
                for (PriceCard.Row row : price.rows()) {
                    rows.add(new Amount(row, true));
                }
                price.quiet().forEach(row -> rows.add(new Amount(row, false)));
                notes(rows, price);
            }
        }

        @Override
        public int natural() {
            int most = font.width(label) + 7 + PixelArt.COIN + 3 + font.width(amount)
                    + (tag == null ? 0 : 5 + font.width(tag));
            for (Block row : rows) {
                most = Math.max(most, row.natural());
            }
            return most;
        }

        @Override
        public int place(int y, int width, List<Placed> out) {
            List<Placed> inside = new ArrayList<>();
            int used = rows.isEmpty() ? 0 : 4;
            for (Block row : rows) {
                used += row.place(used, width, inside);
            }
            used += rows.isEmpty() ? 0 : 2;
            int main = compact ? 17 : 20;
            int height = used + main;
            int rowsHeight = used;
            out.add(new Placed(y, height, (brush, x, top) -> {
                MinecraftPainter paint = brush.painter();
                paint.fillRect(x - PAD + 1, top, width + 2 * PAD - 2, height - 1, 0, pixel ? 0x4D000000 : 0x57000000);
                paint.fillRect(x - PAD + 1, top, width + 2 * PAD - 2, 1, 0, pixel ? 0x66000000 : 0x40000000);
                if (rowsHeight > 0) {
                    paint.fillRect(x, top + rowsHeight, width, 1, 0, Colors.scaleAlpha(theme.color(ThemeTokens.DIVIDER), 0.8f));
                }
                int ty = top + rowsHeight + (main - 9) / 2;
                print(brush, label, x, ty, 0);
                int at = x + font.width(label) + 7;
                PixelArt.coin(paint, at, ty);
                at += PixelArt.COIN + 3;
                print(brush, amount, at, ty, 0);
                at += font.width(amount) + 5;
                if (tag != null) {
                    print(brush, tag, at, ty, 0);
                }
            }));
            out.addAll(inside);
            return height;
        }
    }

    // ---- drawing ----

    private static CardEffect effect() {
        return CardEffect.of(VanillaStyle.choice(VanillaStyle.TOOLTIP_EFFECT));
    }

    /** What an effect draws around the card, before its box. */
    void drawAround(Brush brush, int x, int y, int height) {
        if (!pixel && rarity != 0) {
            effect().around(brush.painter(), x, y, width(), height, rarity, tier, brush.timeMs());
        }
    }

    void drawHeader(Brush brush, int x, int y) {
        if (pixel && !classic && rarity != 0) {
            steps(brush.painter(), x + 2, y + 2, width() - 4, headerHeight - 3);
        } else if (!pixel && rarity != 0) {
            band(brush.painter(), x + 1, y + 1, width() - 2, headerHeight - 2);
        }
        if (!pixel && rarity != 0) {
            effect().header(brush.painter(), x + 1, y + 1, width() - 2, headerHeight - 2, compact ? 20 : 36, rarity, tier,
                    brush.timeMs());
        }
        draw(brush, header, x + PAD, y, 1);
        if (pixel || bodyHeight == 0) {
            return;
        }
        int color = rarity == 0 ? theme.color(ThemeTokens.ACCENT) : 0xFF000000 | rarity;
        int at = y + headerHeight - 1;
        int half = (width() - 2) / 2;
        int clear = color & 0xFFFFFF;
        int soft = Colors.withAlpha(color, 0x90);
        brush.painter().fillHorizontalGradient(x + 1, at, half, 1, 0, clear, Colors.mix(clear, soft, 0.5f), 0.5f, soft);
        brush.painter().fillHorizontalGradient(x + 1 + half, at, width() - 2 - half, 1, 0, soft, Colors.mix(soft, clear, 0.5f),
                0.5f, clear);
        PixelArt.gem(brush.painter(), x + 1 + half + 0.5f, at + 0.5f, color);
    }

    void drawBody(Brush brush, int x, int y, float progress) {
        draw(brush, body, x + PAD, y, progress);
    }

    void drawFooter(Brush brush, int x, int y, float progress) {
        draw(brush, footer, x + PAD, y, progress);
    }

    /**
     * @param progress 0 to 1 over the time the rows take to settle: each starts a little to the right
     *     and a moment after the one above it
     */
    private static void draw(Brush brush, List<Placed> parts, int x, int y, float progress) {
        for (int i = 0; i < parts.size(); i++) {
            Placed part = parts.get(i);
            if (progress >= 1) {
                part.op().draw(brush, x, y + part.y());
                continue;
            }
            float own = Math.clamp(progress * 1.9f - 0.9f * i / parts.size(), 0, 1);
            float left = 1 - own;
            brush.graphics().pose().pushMatrix();
            brush.graphics().pose().translate(10 * left * left * left, 0);
            part.op().draw(brush, x, y + part.y());
            brush.graphics().pose().popMatrix();
        }
    }

    private void band(MinecraftPainter painter, int x, int y, int w, int h) {
        int rgb = rarity & 0xFFFFFF;
        float share = VanillaStyle.choice(VanillaStyle.TOOLTIP_HEADER) / 100f;
        painter.fillHorizontalGradient(x, y, w, h, 0, Math.round(255 * share) << 24 | rgb,
                Math.round(255 * share * 0.38f) << 24 | rgb, 0.42f, rgb);
        painter.fillGradient(x, y, w, h, 0, 0x0CFFFFFF, 0x04FFFFFF, 0.4f, 0x2E000000);
    }

    /** Lite's band: the rarity's colour in whole steps, as pixel art fades, and a line under it. */
    private void steps(MinecraftPainter painter, int x, int y, int w, int h) {
        int rgb = rarity & 0xFFFFFF;
        int count = 8;
        for (int i = 0; i < count; i++) {
            int from = w * i / count;
            int alpha = 0x4E - i * 9;
            painter.fillRect(x + from, y, w * (i + 1) / count - from, h, 0, alpha << 24 | rgb);
        }
        painter.fillRect(x, y + h - 1, w, 1, 0, 0x8C000000 | rgb);
    }

    private void keycap(Brush brush, int x, int y, int w, int h, boolean pressed) {
        MinecraftPainter out = brush.painter();
        if (pressed) {
            out.fillRect(x, y, w, h, 0, theme.color(ThemeTokens.ACCENT_PRESSED));
            Surfaces.bevel(out, x, y, w, h, true, 0x38FFFFFF, 0x66000000);
            return;
        }
        Surfaces.fill(out, theme, Surfaces.Kind.HOVER, x, y, w, h, 0, theme.color(ThemeTokens.SURFACE_HOVER));
        // The key stands a pixel above the card.
        out.fillRect(x, y + h, w, 1, 0, 0x8C000000);
    }

    private void meter(Brush brush, int x, int y, int w, int h, float fraction, boolean fuel) {
        MinecraftPainter out = brush.painter();
        out.fillRect(x, y, w, h, 0, 0xB305060F);
        int filled = Math.round(w * Math.clamp(fraction, 0, 1));
        if (fraction > 0) {
            filled = Math.max(1, filled);
        }
        if (filled == 0) {
            return;
        }
        if (fuel) {
            out.fillRect(x, y, filled, h, 0, 0xFFE0912B);
        } else {
            Surfaces.signatureFill(out, theme, x, y, filled, h, 0);
        }
        out.fillRect(x, y, filled, 1, 0, 0x4DFFFFFF);
        out.fillRect(x, y + h - 1, filled, 1, 0, 0x33000000);
    }

    private void print(Brush brush, FormattedCharSequence text, int x, int y, float offset) {
        FormattedCharSequence shown = TextEffects.animate(text, offset, brush.timeMs());
        int top = y + (smooth ? 1 : 0);
        UiFonts.edge(brush.graphics(), font, shown, x, top);
        brush.graphics().text(font, shown, x, top, -1, !smooth);
    }

    // ---- text ----

    private FormattedCharSequence lore(FormattedCharSequence text) {
        return look(text, TextStyle.BODY);
    }

    private FormattedCharSequence look(FormattedCharSequence text, TextStyle style) {
        return StyledText.restyle(text, new StyledText.Look(ServerColors.Where.TOOLTIP, smooth ? style : null, -1));
    }

    private FormattedCharSequence flat(FormattedCharSequence text, TextStyle style, int argb) {
        FormattedCharSequence styled = style == null ? text : look(text, style);
        int rgb = argb & 0xFFFFFF;
        return sink -> styled.accept((index, s, codepoint) -> sink.accept(index, s.withColor(rgb), codepoint));
    }

    /** The colours that say where a bonus comes from, kept but stepped back behind the value. */
    private FormattedCharSequence quiet(FormattedCharSequence text) {
        int muted = theme.color(ThemeTokens.TEXT_MUTED) | 0xFF000000;
        return sink -> text.accept((index, s, codepoint) -> sink.accept(index, s.getColor() == null ? s
                : s.withColor(Colors.mix(0xFF000000 | s.getColor().getValue(), muted, 0.5f) & 0xFFFFFF), codepoint));
    }

    private FormattedCharSequence text(String text, TextStyle style, int argb) {
        Style s = Style.EMPTY.withColor(argb & 0xFFFFFF);
        return (smooth ? UiFonts.styled(text, s, UiFonts.font(style, UiFonts.guiScale()))
                : Component.literal(text).withStyle(s)).getVisualOrderText();
    }

    /** A line of one of our features: its colours through the same table as the lore. */
    private FormattedCharSequence own(FormattedCharSequence text) {
        var color = StyledText.firstStyle(text).getColor();
        return color == null || !text.accept((index, style, codepoint) -> Character.isWhitespace(codepoint)
                || color.equals(style.getColor())) ? lore(text) : flat(text, TextStyle.BODY, server(color.getValue()));
    }

    private static int server(int rgb) {
        // Lite keeps the game's own colours, as its lore does.
        return Surfaces.pixel(VanillaStyle.tooltipTheme()) ? rgb : VanillaStyle.color(rgb, ServerColors.Where.TOOLTIP);
    }

    private int widest(List<FormattedCharSequence> lines) {
        int most = 0;
        for (FormattedCharSequence text : lines) {
            most = Math.max(most, font.width(text));
        }
        return most;
    }

    private List<FormattedCharSequence> wrapped(List<FormattedCharSequence> lines, int width) {
        List<FormattedCharSequence> out = new ArrayList<>();
        for (FormattedCharSequence text : lines) {
            if (font.width(text) <= width || StyledText.startsWithBar(text)) {
                out.add(text);
            } else {
                out.addAll(TooltipStyle.balancedSplit(font, StyledText.component(text), width));
            }
        }
        return out;
    }

    /**
     * Hypixel wraps sentences itself, at a width made for the game font. Lines that were clearly
     * wrapped (long, and not ended by punctuation) are joined, so they wrap again at ours.
     */
    private static List<FormattedCharSequence> paragraphs(List<FormattedCharSequence> lines) {
        List<FormattedCharSequence> out = new ArrayList<>();
        MutableComponent joined = null;
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence text = lines.get(i);
            if (joined == null) {
                joined = Component.empty();
            } else {
                joined.append(Component.literal(enchants(lines.get(i - 1)) && enchants(text) ? ", " : " ").setStyle(StyledText.firstStyle(text)));
            }
            joined.append(StyledText.component(text));
            if (i + 1 == lines.size() || ends(text, lines.get(i + 1))) {
                out.add(joined.getVisualOrderText());
                joined = null;
            }
        }
        return out;
    }

    private static final java.util.regex.Pattern ENCHANT_LIST =
            java.util.regex.Pattern.compile("(?:[A-Z][\\w' -]+ [IVXLC]+(?:, |$))+");

    /** A line of enchantments: Hypixel writes no comma where such a list goes on in the next line. */
    private static boolean enchants(FormattedCharSequence text) {
        return ENCHANT_LIST.matcher(StyledText.plain(text).strip()).matches();
    }

    /** Whether {@code text} was ended on purpose: short, a full stop, a heading or a "name: value" line. */
    private static boolean ends(FormattedCharSequence text, FormattedCharSequence next) {
        String plain = StyledText.plain(text).strip();
        String after = StyledText.plain(next).strip();
        if (after.isEmpty() || StyledText.startsWithBar(text) || StyledText.startsWithBar(next)) {
            return true;
        }
        // "take 12,000 damage. Hit" is short, but the next line goes on in lower case: still one sentence.
        boolean goesOn = Character.isLowerCase(after.codePointAt(0));
        if (plain.length() < WRAPPED_CHARS && !goesOn || plain.isEmpty() || ".!?:)".indexOf(plain.charAt(plain.length() - 1)) >= 0) {
            return true;
        }
        var color = StyledText.firstStyle(text).getColor();
        boolean[] plainColor = {true};
        text.accept((index, style, codepoint) -> {
            plainColor[0] = Character.isWhitespace(codepoint) || java.util.Objects.equals(style.getColor(), color);
            return plainColor[0];
        });
        boolean heading = plainColor[0] && !java.util.Objects.equals(color, StyledText.firstStyle(next).getColor());
        return Character.isUpperCase(after.codePointAt(0)) && (heading || plain.contains(": "));
    }

    /** Without bold: the rainbow already marks a maxed enchantment, and bold would cost it a line. */
    private static FormattedCharSequence light(FormattedCharSequence text) {
        return sink -> text.accept((index, style, codepoint) -> sink.accept(index, style.withBold(false), codepoint));
    }

    private static String title(String id) {
        return id.isEmpty() ? id : id.charAt(0) + id.substring(1).toLowerCase(Locale.ROOT).replace('_', ' ');
    }

    /** {@code 975}, {@code 62.4k}, {@code 742.5M}, {@code 1.3B}: three digits are enough at a glance. */
    static String shortCoins(double value) {
        double size = Math.abs(value);
        int unit = size < 1e3 ? 0 : size < 999_950 ? 1 : size < 999_950_000 ? 2 : 3;
        double part = value / Math.pow(1000, unit);
        return new DecimalFormat(unit == 3 ? "#,##0.##" : "#,##0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(part)
                + " kMB".substring(unit, unit + 1).strip();
    }

    private static String coins(double value) {
        return new DecimalFormat(Math.abs(value) < 100 ? "#,##0.#" : "#,##0", DecimalFormatSymbols.getInstance(Locale.ROOT))
                .format(value);
    }
}
