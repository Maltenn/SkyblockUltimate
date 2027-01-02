package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The design system's HUD components (docs/design-system.md, design-language.md section 9.11).
 * Build widgets from these rather than from raw boxes and colours: every widget then shares one
 * anatomy (a card of label and value rows, an optional plain title row, a meter), one rhythm and
 * one set of meanings, and a theme restyles them all.
 *
 * <pre>{@code
 * Ui.card(Ui.header("Farming 42", Ui.value("61%")),
 *         Ui.row("XP/h", "412k"),
 *         Ui.meter(0.61f))
 * }</pre>
 *
 * Writing rule: labels are one or two words ("Pests", not "Pests alive:"), no colons, units after
 * the number ("1.2k/h"), and every number has a word that says what it is (docs/design-system.md,
 * "Words on cards"; HudCardsTest checks every card). Density first (design-language.md): on the HUD a card shows its first
 * {@link #DEFAULT_ROWS} lines (meters do not count; a {@code warning} line is kept ahead of a
 * quiet one); while the HUD details key is held it shows up to {@link #MAX_ROWS} and folds the
 * rest into one "+2 more" line; the HUD editor shows every line. So put the one or two rows that
 * matter most first, and give a card no title.
 */
@Experimental
public final class Ui {
    /** Space between rows inside a card ({@code hud_row_gap}). */
    public static final float ROW_GAP = 3;
    /** Space between the title row and the first row: the same as between rows (no header bar). */
    public static final float HEADER_GAP = ROW_GAP;
    /** Smallest space between a label and its value ({@code hud_label_gap}). */
    public static final float LABEL_GAP = 8;
    /** Characters before {@link #rowLines} starts the next line. */
    private static final int LIST_LINE = 36;
    /** Between a title, its icon and its number. */
    private static final float HEADER_PARTS_GAP = 4;
    public static final float METER_HEIGHT = 3;
    /** Space between the last row and the meter ({@code hud_meter_gap}). */
    public static final float METER_GAP = 4;
    public static final float ICON_SIZE = 12;
    private static final Insets CHIP_PADDING = new Insets(3, 1, 3, 1);
    /** A row's symbol: one text line tall, so a symbol row is as tall as a label row. */
    public static final float SYMBOL_SIZE = 9;

    /**
     * How many of {@code all} rows a list shows that has room for {@code most} and then says "+3 more". One hidden row
     * needs as much room as saying so, so nothing ever ends with "+1 more".
     */
    public static int shown(int all, int most) {
        return all <= most + 1 ? all : most;
    }

    /** The item id of a coin: draws our own coin wherever an item icon goes. Use it for anything counted in coins. */
    public static final String COIN = "sbu:coin";
    /** Sowdust's own sign, the dark green flower Hypixel writes before its name; for {@link Element.ItemIcon} too. */
    public static final String SOWDUST = "sbu:sowdust";
    /** A worn set's well ({@link #worn}): narrow enough for a name and a price beside it in a 146 pixel card. */
    public static final float WORN_WIDTH = 40;
    public static final float WORN_HEIGHT = 72;
    public static final float WORN_SMALL_WIDTH = 34;
    public static final float WORN_SMALL_HEIGHT = 50;
    /** Most lines a card shows while the HUD details key is held; more fold into one "+n more" line. */
    public static final int MAX_ROWS = 4;
    /** Lines a card shows on the HUD by default (density first); the rest wait for the details key or the editor. */
    public static final int DEFAULT_ROWS = 2;

    private Ui() {
    }

    /** A HUD card without a title: the theme's panel with its rows stacked and stretched to one width. */
    public static Element card(Element... rows) {
        return card(Element.EMPTY, Arrays.asList(rows));
    }

    /** A card with a plain title. */
    public static Element card(String title, Element... rows) {
        return card(header(title), Arrays.asList(rows));
    }

    /**
     * A card with a header (from {@link #header}) and rows. Empty rows are skipped; a card with no
     * rows and no header is {@link Element#EMPTY}, so the widget hides itself.
     */
    public static Element card(Element header, List<Element> rows) {
        List<Element> body = new ArrayList<>(rows.size() + 2);
        if (!(header instanceof Element.Empty)) {
            body.add(keyed(header, rows, 0));
        } else if (!rows.isEmpty()) {
            Element first = keyed(rows.getFirst(), rows, 1);
            if (first != rows.getFirst()) {
                rows = new ArrayList<>(rows);
                rows.set(0, first);
            }
        }
        for (Element row : rows) {
            if (row instanceof Element.Empty) {
                continue;
            }
            if (row instanceof Element.Bar bar && !body.isEmpty()) {
                // The meter sits 4 below the last row (one more than the row gap).
                body.add(new Element.Box(bar, BoxStyle.NONE.withPadding(new Insets(0, METER_GAP - ROW_GAP, 0, 0))));
            } else {
                body.add(row);
            }
        }
        // The HUD shows at most MAX_ROWS lines and folds the rest into "+n more"; the editor shows
        // them all. That happens when the card is laid out, so the full tree stays here.
        if (body.isEmpty()) {
            return Element.EMPTY;
        }
        return new Element.Box(new Element.Flow(false, body, ROW_GAP, Align.STRETCH), BoxStyle.HUD_PANEL);
    }

    /**
     * The title with its number in the key colour: the number beside a card's title is the one the player came for. Not
     * when it has a state's colour, when it is only a word, or when a row carries the {@link #key} already.
     */
    private static Element keyed(Element header, List<Element> rows, int from) {
        if (!(header instanceof Element.Flow flow) || !flow.horizontal() || flow.gap() != HEADER_PARTS_GAP
                || flow.children().size() < 3 || !(flow.children().getLast() instanceof Element.Text text)
                || text.spans().size() != 1 || !(flow.children().get(flow.children().size() - 2) instanceof Element.Flex)) {
            return header;
        }
        Span number = text.spans().getFirst();
        if (!number.bold() || !ThemeTokens.TEXT.equals(number.color())
                || !hasDigit(number.text())) {
            return header;
        }
        for (int i = from; i < rows.size(); i++) {
            if (hasKey(rows.get(i))) {
                return header;
            }
        }
        Element[] parts = flow.children().toArray(Element[]::new);
        parts[parts.length - 1] = key(number.text());
        return new Element.Flow(true, List.of(parts), flow.gap(), flow.cross());
    }

    // Plain loops: cards are built all the time.
    private static boolean hasDigit(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) >= '0' && text.charAt(i) <= '9') return true;
        }
        return false;
    }

    private static boolean hasKey(Element element) {
        return switch (element) {
            case Element.Text text -> {
                for (int i = 0; i < text.spans().size(); i++) {
                    if (ThemeTokens.KEY_VALUE.equals(text.spans().get(i).color())) yield true;
                }
                yield false;
            }
            case Element.Flow flow -> hasKey(flow.children());
            case Element.Flex flex -> hasKey(flex.child());
            case Element.Columns row -> hasKey(row.cells());
            default -> false;
        };
    }

    private static boolean hasKey(List<? extends Element> elements) {
        for (int i = 0; i < elements.size(); i++) {
            if (hasKey(elements.get(i))) return true;
        }
        return false;
    }

    /**
     * The one number of a card the player came for, in the key colour; every other value is plain or has the colour of
     * its state. At most one on a card. A number beside the card's title gets it by itself, so mark one only where it
     * stands in a row: {@link #keyRow}, or this in {@link #columns}.
     */
    public static Element key(String value) {
        return flat(valueSpan(value, ThemeTokens.KEY_VALUE));
    }

    /** {@link #key(String)} that shows its state: good, soon or bad win over the key colour. */
    public static Element key(String value, Tone state) {
        return flat(valueSpan(value, keyColor(state)));
    }

    /** {@link #key(String)} as a part of a value of several spans. */
    public static Span keySpan(String value) {
        return valueSpan(value, ThemeTokens.KEY_VALUE);
    }

    /** A label and the card's {@link #key} number. */
    public static Element keyRow(String label, String value) {
        return row(label, valueSpan(value, ThemeTokens.KEY_VALUE));
    }

    /** {@link #keyRow(String, String)} that shows its state. */
    public static Element keyRow(String label, String value, Tone state) {
        return row(label, valueSpan(value, keyColor(state)));
    }

    /** {@link #keyRow(String, String)} led by an item icon. */
    public static Element keyItemRow(String itemId, String label, String value, Tone state) {
        return itemRow(itemId, label, valueSpan(value, keyColor(state)));
    }

    private static ColorRef keyColor(Tone state) {
        return state(state) ? state.color() : ThemeTokens.KEY_VALUE;
    }

    private static boolean state(Tone tone) {
        return tone == Tone.SUCCESS || tone == Tone.WARNING || tone == Tone.DANGER;
    }

    /** A value's colour: only good, soon and bad have one ("One number", round 17). */
    private static ColorRef valueColor(Tone tone) {
        return state(tone) ? tone.color() : ThemeTokens.TEXT;
    }

    /**
     * Facts about one of several things, each in its column: {@code columns("Boss entry", Ui.value("7.2s"),
     * Ui.value("−3.10s", Tone.SUCCESS))}. The columns line up over all such rows of the card.
     *
     * @param facts one to five of {@link #value} or {@link #key}; a row with fewer fills the last columns
     */
    public static Element columns(String label, Element... facts) {
        return columns(flat(Span.of(label, ThemeTokens.HUD_LABEL)), Arrays.asList(facts));
    }

    /** {@link #columns(String, Element...)} led by an item icon, as in {@link #itemRow}. */
    public static Element itemColumns(String itemId, String label, Element... facts) {
        return columns(new Element.Flow(true, List.of(new Element.ItemIcon(itemId, SYMBOL_SIZE), new Element.Spacer(3, 0),
                flat(Span.of(label, ThemeTokens.HUD_LABEL))), 0, Align.CENTER), Arrays.asList(facts));
    }

    /** {@link #columns(String, Element...)} with any label, such as a badge and a name. */
    public static Element columns(Element label, List<Element> facts) {
        Element.Text[] cells = new Element.Text[facts.size()];
        for (int i = 0; i < cells.length; i++) cells[i] = (Element.Text) facts.get(i);
        return new Element.Columns(label, List.of(cells), false);
    }

    /** What the columns below mean, in quiet words above the first row that has them; "" leaves one without a name. */
    public static Element columnNames(String... names) {
        return new Element.Columns(Element.EMPTY, Arrays.stream(names)
                .map(name -> flat(Span.of(name, ThemeTokens.HUD_LABEL))).toList(), true);
    }

    /**
     * A card's optional title row, in the quiet label colour like every label (the accent is kept
     * for one highlighted value or the meter, section 5). A title row should carry a value: use
     * {@link #header(String, Element)} with {@link #value}.
     */
    public static Element header(String title) {
        return header(null, title, Element.EMPTY);
    }

    /** A card's title with something on the right: its most useful live {@link #value}, or a {@link #chip}. */
    public static Element header(String title, Element trailing) {
        return header(null, title, trailing);
    }

    /**
     * A card's title with an item icon before it and something on the right.
     *
     * @param itemId an item id for the icon, or {@code null} for none
     */
    public static Element header(String itemId, String title, Element trailing) {
        List<Element> parts = new ArrayList<>(4);
        if (itemId != null) {
            parts.add(new Element.ItemIcon(itemId, ICON_SIZE));
        }
        parts.add(flat(Span.of(title, ThemeTokens.HUD_LABEL)));
        if (!(trailing instanceof Element.Empty)) {
            parts.add(new Element.Flex(new Element.Spacer(LABEL_GAP, 0), 1));
            parts.add(trailing);
        }
        return new Element.Flow(true, parts, HEADER_PARTS_GAP, Align.CENTER);
    }

    /** A value in the Numeric style (Medium, tabular, {@code text}), for a title row's right side. */
    public static Element value(String value) {
        return flat(valueSpan(value, ThemeTokens.TEXT));
    }

    /**
     * A value in the colour of its state, for a title row's right side. Only {@link Tone#SUCCESS}, {@link Tone#WARNING}
     * and {@link Tone#DANGER} have one, here and in every row: the others are plain, and {@link #key} marks the one
     * number that matters most.
     */
    public static Element value(String value, Tone tone) {
        return flat(valueSpan(value, valueColor(tone)));
    }

    /** A label on the left and its value on the right. */
    public static Element row(String label, String value) {
        return row(label, valueSpan(value, ThemeTokens.TEXT));
    }

    /** A label and a value in the colour of its state (for example a warning when something is low). */
    public static Element row(String label, String value, Tone tone) {
        return row(label, valueSpan(value, valueColor(tone)));
    }

    /**
     * A label with a list such as {@code "Squid 42 · Night Squid 12"} as its value. A long list goes on in the
     * next line, because a card is as wide as its widest row and nothing limits it to the screen.
     */
    @Experimental
    public static List<Element> rowLines(String label, String list, Tone tone) {
        var rows = new ArrayList<Element>();
        var line = new StringBuilder();
        for (String part : list.split(" · ")) {
            if (!line.isEmpty() && line.length() + 3 + part.length() > LIST_LINE) {
                rows.add(row(rows.isEmpty() ? label : "", line.toString(), tone));
                line.setLength(0);
            }
            if (!line.isEmpty()) line.append(" · ");
            line.append(part);
        }
        rows.add(row(rows.isEmpty() ? label : "", line.toString(), tone));
        return rows;
    }

    /**
     * A label and a value made of several spans (for example "1.2k" plus a quiet "/h"). The parts in
     * another colour than the label's get the value weight, so such a row looks like its neighbours.
     */
    public static Element row(String label, Span... value) {
        if (Symbols.wordless(label)) {
            return led("", label, weighted(value));
        }
        return new Element.Flow(true, List.of(
                flat(Span.of(label, ThemeTokens.HUD_LABEL)),
                new Element.Flex(new Element.Spacer(LABEL_GAP, 0), 1),
                flat(weighted(value))), 0, Align.CENTER);
    }

    /**
     * The hourly part of a row (" · 1.2k/h"), or nothing while there is no rate yet: a tracker says 0
     * until it has measured for a while, and "0/h" right after the first gain is wrong, not news.
     */
    public static String perHour(double rate, String shown) {
        return rate == 0 ? "" : " · " + shown + "/h";
    }

    private static Span[] weighted(Span... value) {
        Span[] out = value;
        for (int i = 0; i < value.length; i++) {
            Span s = value[i];
            if (ThemeTokens.ACCENT_TEXT.equals(s.color()) || ThemeTokens.INFO.equals(s.color())) {
                s = new Span(s.text(), ThemeTokens.TEXT, false); // only the key and a state have a colour
            }
            if (!s.bold() && s.color() != null && !ThemeTokens.HUD_LABEL.equals(s.color())) {
                if (out == value) {
                    out = value.clone(); // cards are built all the time: most rows need no copy
                }
                out[i] = new Span(s.text(), s.color(), true);
            }
        }
        return out;
    }

    /** A value run: Medium weight, so the value leads its label by colour and weight. */
    private static Span valueSpan(String value, ColorRef color) {
        return new Span(value, color, true);
    }

    /** A row led by a small item icon: an item and what it is worth, how many, and so on. */
    public static Element itemRow(String itemId, String label, String value) {
        return led(itemId, label, valueSpan(value, ThemeTokens.TEXT));
    }

    /** The word goes where the player wants symbols alone and the picture says the same ({@link Symbols#wordless}). */
    private static Element led(String itemId, String label, Span... value) {
        boolean wordless = Symbols.wordless(label);
        return new Element.Flow(true, List.of(
                new Element.ItemIcon(wordless ? Symbols.of(label).orElse(itemId) : itemId, SYMBOL_SIZE),
                new Element.Spacer(3, 0),
                wordless ? Element.EMPTY : flat(Span.of(label, ThemeTokens.HUD_LABEL)),
                new Element.Flex(new Element.Spacer(LABEL_GAP, 0), 1),
                flat(value)), 0, Align.CENTER);
    }

    /**
     * A row led by an item icon and a label, with a value of several spans ("Profit/h" with a coin
     * before it and "462k" on the right). The icon never replaces the word (round 8): every number on
     * a card says what it is.
     */
    public static Element itemRow(String itemId, String label, Span... value) {
        return led(itemId, label, weighted(value));
    }

    /** A currency and how much of it, led by its symbol where it has one ({@link Symbols#of}); a plain {@link #row} else. */
    public static Element symbolRow(String label, String value) {
        return Symbols.of(label).map(icon -> itemRow(icon, label, value)).orElseGet(() -> row(label, value));
    }

    /** {@link #symbolRow(String, String)} with a value in a tone's colour. */
    public static Element symbolRow(String label, String value, Tone tone) {
        return Symbols.of(label).map(icon -> itemRow(icon, label, value, tone)).orElseGet(() -> row(label, value, tone));
    }

    /** What something costs in {@code currency}: the amount and its word, or its symbol where the player wants no words. */
    public static Element costRow(String label, String amount, String currency, Tone tone) {
        if (!Symbols.wordless(currency)) {
            return row(label, amount + " " + currency, tone);
        }
        return new Element.Flow(true, List.of(
                flat(Span.of(label, ThemeTokens.HUD_LABEL)),
                new Element.Flex(new Element.Spacer(LABEL_GAP, 0), 1),
                flat(valueSpan(amount, valueColor(tone))),
                new Element.Spacer(2, 0),
                new Element.ItemIcon(Symbols.of(currency).orElseThrow(), SYMBOL_SIZE)), 0, Align.CENTER);
    }

    /** {@link #itemRow(String, String, Span...)} with one value in a tone's colour. */
    public static Element itemRow(String itemId, String label, String value, Tone tone) {
        return itemRow(itemId, label, valueSpan(value, valueColor(tone)));
    }

    /**
     * One slot of {@link #slots}.
     *
     * @param itemId the item in it, or empty for none
     * @param tint colour behind the item, such as its rarity's, or {@code null}
     */
    public record Slot(String itemId, int count, ColorRef tint) {
        public static final Slot EMPTY = new Slot("", 0, null);
    }

    /** An item in a slot: nine slots with their edges fit beside the hotbar at a full HD screen's own GUI scale. */
    public static final float SLOT_ITEM = 12;
    /** The digits of a stack: the game's own letters at half their size (Marc's pick, round 18). */
    private static final float COUNT_SCALE = 0.5f;
    /** A pixel free right of the item and under it, which its number reaches into. */
    private static final BoxStyle ITEM_PLACE = BoxStyle.NONE.withPadding(new Insets(0, 0, 1, 1));

    /**
     * Slots as in a chest, see-through as far as the player wants. {@code background} and {@code items} are
     * percentages, 0 for not drawn and 100 for solid; a stack's number fades with its item.
     *
     * @param across how many stand side by side
     */
    public static Element slots(List<Slot> slots, int across, int background, int items) {
        return slots(Element.EMPTY, slots, across, background, items);
    }

    /** {@link #slots(List, int, int, int)} with a {@link #row} above them. */
    public static Element slots(Element header, List<Slot> slots, int across, int background, int items) {
        BoxStyle well = new BoxStyle(ThemeTokens.SURFACE_SUNKEN.withOpacity(background), null, 0, 0, new Insets(1, 1, 0, 0),
                SLOT_ITEM + 2, SLOT_ITEM + 2, 0);
        Element empty = new Element.Box(Element.EMPTY, well);
        Element grid = grid(slots, across, 1, slot -> slot.itemId.isEmpty() ? empty : new Element.Box(slot(slot, items),
                slot.tint == null ? well : well.withBackground(slot.tint)));
        Element all = header instanceof Element.Empty ? grid : new Element.Flow(false, List.of(header, grid), 2, Align.STRETCH);
        return new Element.Box(all, new BoxStyle(ThemeTokens.HUD_BACKGROUND.withOpacity(background), null, 0, 0,
                Insets.all(2), 0, 0, 0));
    }

    /** Whether this is a {@link #slots} grid. */
    public static boolean isSlots(Element element) {
        return element instanceof Element.Box box && box.style().background() instanceof ColorRef.Clear clear
                && clear.of().equals(ThemeTokens.HUD_BACKGROUND);
    }

    /** The items of slots alone, for the inside of a {@link #card}: no wells and no gaps, item pictures carry their own. */
    public static Element items(List<Slot> slots, int across, int items) {
        return grid(slots, across, 0, slot -> slot.itemId.isEmpty() ? new Element.Spacer(SLOT_ITEM + 1, SLOT_ITEM + 1) : slot(slot, items));
    }

    private static Element grid(List<Slot> slots, int across, float gap, java.util.function.Function<Slot, Element> cell) {
        var rows = new ArrayList<Element>();
        for (int i = 0; i < slots.size(); i += across) {
            rows.add(new Element.Flow(true, slots.subList(i, Math.min(slots.size(), i + across)).stream().map(cell).toList(),
                    gap, Align.START));
        }
        return new Element.Flow(false, rows, 1, Align.START);
    }

    private static Element slot(Slot slot, int items) {
        // The item is what the player looks for: its number is small, grey, over the slot's lower right corner like the
        // game's own, and fades with it.
        var icon = new Element.Box(new Element.ItemIcon(slot.itemId, SLOT_ITEM, items / 100f), ITEM_PLACE);
        if (slot.count <= 1) return icon;
        ColorRef color = ThemeTokens.TEXT_SECONDARY.withOpacity(items);
        return new Element.Stack(List.of(icon, new Element.Text(List.of(Span.of(Integer.toString(slot.count), color)),
                color, TextShadow.QUIET, COUNT_SCALE)), Anchor.BOTTOM_RIGHT);
    }

    /** The player's own model in a set of armor (helmet to boots), in a sunken well. */
    public static Element worn(List<WornPiece> pieces) {
        return worn(pieces, WORN_WIDTH, WORN_HEIGHT);
    }

    /** A smaller {@link #worn(List)}, for up to nine sets side by side. */
    public static Element wornSmall(List<WornPiece> pieces) {
        return worn(pieces, WORN_SMALL_WIDTH, WORN_SMALL_HEIGHT);
    }

    private static Element worn(List<WornPiece> pieces, float width, float height) {
        return new Element.Box(new Element.WornSet(pieces, width, height),
                BoxStyle.NONE.withBackground(ThemeTokens.SURFACE_SUNKEN).withRadius(BoxStyle.RADIUS_THEME_SMALL));
    }

    /**
     * A small segmented strip of two to four short options with one chosen (round 5: the price a
     * profit counts at, shown while the pointer is over the card). The chosen one sits on the
     * accent's soft fill in the accent text colour, the others are quiet labels.
     */
    public static Element choices(List<String> options, int chosen) {
        List<Element> parts = new ArrayList<>(options.size() * 2);
        for (int i = 0; i < options.size(); i++) {
            boolean on = i == chosen;
            Element label = flat(on ? new Span(options.get(i), ThemeTokens.ACCENT_TEXT, true)
                    : Span.of(options.get(i), ThemeTokens.HUD_LABEL));
            parts.add(new Element.Box(label, new BoxStyle(on ? Tone.ACCENT.soft() : null, null, 0,
                    BoxStyle.RADIUS_THEME_SMALL, new Insets(3, 1, 3, 1), 0, 0, 0)));
        }
        return new Element.Flow(true, parts, 1, Align.CENTER);
    }

    /** One line of plain text inside a card, for a sentence that is not a label and value. */
    public static Element line(String text) {
        return flat(Span.of(text, ThemeTokens.TEXT));
    }

    /** One line of quiet text: a hint, a source, a "+3 more". In hud_label: text_muted never goes on the HUD. */
    public static Element hint(String text) {
        return flat(Span.of(text, ThemeTokens.HUD_LABEL));
    }

    /** A thin progress meter across the card's width. {@code progress} is clamped to 0..1. */
    public static Element meter(float progress) {
        return meter(progress, Tone.ACCENT);
    }

    /** {@link #meter(float)} in the colour of its state. A neutral one is the normal gradient: a bar is never white. */
    public static Element meter(float progress, Tone tone) {
        return new Element.Bar(progress, 0, METER_HEIGHT, (tone == Tone.NEUTRAL ? Tone.ACCENT : tone).color(), ThemeTokens.BAR_TRACK);
    }

    /**
     * A small badge with one or two words: a count, a state, a short tag. It starts with a capital
     * and is as wide as its words, also on a line of its own.
     */
    public static Element chip(String text, Tone tone) {
        String words = !text.isEmpty() && text.charAt(0) >= 'a' && text.charAt(0) <= 'z'
                ? Character.toUpperCase(text.charAt(0)) + text.substring(1) : text;
        return new Element.Box(flat(Span.of(words, tone.text())),
                new BoxStyle(tone.soft(), null, 0, BoxStyle.RADIUS_THEME_SMALL, CHIP_PADDING, 0, 0, 0));
    }

    /** Whether this is a {@link #chip}: the layout keeps it at its own width. */
    public static boolean isChip(Element element) {
        return element instanceof Element.Box box && box.style().padding() == CHIP_PADDING;
    }

    /**
     * Card text: flat on a filled card when the theme keeps surface text flat (modern), with the
     * game's shadow when the card has no fill (the "Text only" look) or the theme wants it (vanilla).
     */
    public static Element.Text flat(Span... spans) {
        return new Element.Text(Arrays.asList(spans), ThemeTokens.TEXT, TextShadow.SHADOW, 1f);
    }

}
