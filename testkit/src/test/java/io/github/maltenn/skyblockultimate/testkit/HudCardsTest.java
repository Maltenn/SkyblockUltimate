package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.ui.BoxStyle;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.core.ui.Constraints;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.LayoutNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The wording rules of docs/design-system.md ("Words on cards") over every card's preview: a number
 * always has a word that says what it is. Writes every card's text to {@code build/hud-cards.txt}.
 */
class HudCardsTest {
    /** A word of two or more letters that is not a size or time unit. */
    private static final Pattern WORD = Pattern.compile("[A-Za-z][A-Za-z']+(?<!\\bXI)(?<!\\bII)");
    private static final Pattern ICON = Pattern.compile("\\[[A-Za-z0-9_:]+]");
    /** "1h 40m", "2m 10s", "42s", "4d 4h": a length of time with nothing after it. */
    private static final Pattern DURATION = Pattern.compile("^~?(\\d+d ?)?(\\d+h ?)?(\\d+m ?)?(\\d+(\\.\\d+)?s)?$");
    /** What makes a length of time clear: which way it runs, or what it measures. */
    private static final Pattern TIME_WORD = Pattern.compile("(?i)\\b(in|left|time|avg|average|best|for|ago|after|reset|resets"
            + "|lag|since|until|last|fastest|lap|run|record|with|despawn|within|stayed|next|stun|entry|open|clear|kill)\\b");

    private static Map<Id, HudWidget> cards;

    @BeforeAll
    static void collect(@TempDir Path folder) throws IOException {
        cards = HudCards.all(folder);
        StringBuilder out = new StringBuilder();
        cards.forEach((id, widget) -> {
            out.append(id).append("  rows ").append(widget.rows()).append('\n');
            for (String line : lines(widget)) {
                out.append("    ").append(line).append('\n');
            }
        });
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build/hud-cards.txt"), out.toString());
    }

    private static List<String> lines(HudWidget widget) {
        return HudCards.lines(widget.content().apply(widget.previewReader()));
    }

    @Test
    void everyFeatureAreaIsCovered() {
        assertTrue(cards.size() > 100, cards.size() + " cards");
    }

    /** Not cards: the outlined arrow below the crosshair (Marc, round 17) and the tiny sprint icon (Marc, 2026-12-28). */
    private static final java.util.Set<String> BARE = java.util.Set.of("dungeons.copilot_aim", "everyday.sprint");

    /** Text straight over the world is hard to read and looks like a bug next to the other cards. */
    @Test
    void everyCardHasItsPanel() {
        List<String> bad = new ArrayList<>();
        cards.forEach((id, widget) -> {
            Element card = widget.content().apply(widget.previewReader());
            if (!id.value().startsWith("sbu.") && !(card instanceof Element.Empty)
                    && !BARE.contains(id.value())
                    && !(card instanceof Element.Reveal) // brings its own ground
                    && !Ui.isSlots(card) // its slots are its panel, as see-through as the player asked for
                    && !(card instanceof Element.Box box && BoxStyle.HUD_PANEL.background().equals(box.style().background())
                            && BoxStyle.HUD_PANEL.border().equals(box.style().border()))) { // its room may be its own
                bad.add(id.value());
            }
        });
        assertEquals(List.of(), bad, "cards without Ui.card");
    }

    /** The HUD editor and the setup show the preview: an empty one is a card nobody can place. */
    @Test
    void everyCardHasAPreview() {
        List<String> bad = cards.entrySet().stream().filter(e -> !e.getKey().value().startsWith("sbu.")
                && lines(e.getValue()).isEmpty()).map(e -> e.getKey().value()).toList();
        assertEquals(List.of(), bad, "cards with an empty preview");
    }

    /**
     * Nothing runs out of its card. A {@code Ui.row} fills the width it gets, so a chip beside one in the same
     * line lands outside the panel: give it its own row.
     */
    @Test
    void everythingStaysInsideTheCard() {
        var layout = new ElementLayout(new FixedWidthMeasurer());
        List<String> bad = new ArrayList<>();
        cards.forEach((id, widget) -> {
            if (sticksOut(layout.layout(widget.content().apply(widget.previewReader()), Constraints.UNBOUNDED))) {
                bad.add(id.value());
            }
        });
        assertEquals(List.of(), bad, "cards with something outside their panel");
    }

    private static boolean sticksOut(LayoutNode node) {
        for (int i = 0; i < node.children().size(); i++) {
            LayoutNode child = node.children().get(i);
            if (node.childX()[i] + child.width() > node.width() + 0.5f || sticksOut(child)) {
                return true;
            }
        }
        return false;
    }

    /** Signs the HUD font does not have are drawn in the game's pixel font: write "~12" and "12+". */
    @Test
    void amountsUseSignsTheFontHas() {
        List<String> bad = new ArrayList<>();
        cards.forEach((id, widget) -> lines(widget).forEach(line -> {
            if (line.matches(".*[≈≥≤].*")) {
                bad.add(id + ": " + line);
            }
        }));
        assertEquals(List.of(), bad, "signs the HUD font does not have");
    }

    /** The order under the scoreboard names real cards that show by default, so that a renamed one cannot fall out unseen. */
    @Test
    void everyGroupUnderTheScoreboardExists() {
        List<String> bad = io.github.maltenn.skyblockultimate.core.hud.CardPlaces.all().stream()
                .filter(group -> cards.values().stream().noneMatch(card -> card.shownByDefault() && card.place().value().equals(group)))
                .sorted().toList();
        assertEquals(List.of(), bad, "groups in CardPlaces without a card that shows by default");
    }

    /** Every card has its own icon (round 10): a new card needs an entry in CardIcons, not the fallback. */
    @Test
    void everyCardHasItsIcon() {
        var icons = io.github.maltenn.skyblockultimate.core.hud.CardIcons.all().keySet();
        List<String> bad = cards.keySet().stream().map(Id::value)
                .filter(id -> !id.startsWith("sbu.") && !icons.contains(id)).toList();
        assertEquals(List.of(), bad, "cards without an icon in CardIcons");
    }

    /** An icon alone never says what a number is (Marc, round 7). */
    @Test
    void aRowWithANumberHasAWord() {
        List<String> bad = new ArrayList<>();
        cards.forEach((id, widget) -> lines(widget).forEach(line -> {
            String text = ICON.matcher(line).replaceAll("").strip();
            // A number on a slot is how many of its item, as in every inventory.
            if (Ui.isSlots(widget.content().apply(widget.previewReader()))) return;
            boolean stopwatch = id.value().startsWith("everyday.timer_"); // its header is the timer's name
            if (!stopwatch && !BARE.contains(id.value()) && text.matches(".*\\d.*") && !WORD.matcher(text).find()) {
                bad.add(id + ": " + line);
            }
        }));
        assertEquals(List.of(), bad, "numbers without a word");
    }

    /** "Farming 1h 40m" could be spent or left; "Time left 1h 40m" and "in 1h 40m" cannot. */
    @Test
    void aLengthOfTimeSaysWhichWayItRuns() {
        List<String> bad = new ArrayList<>();
        cards.forEach((id, widget) -> {
            boolean named = false; // the names over the columns say it for every row below
            for (String line : lines(widget)) {
                if (line.startsWith(HudCards.NAMES)) named = TIME_WORD.matcher(line).find();
                String text = ICON.matcher(line).replaceAll("").strip();
                for (String part : text.split(" · |  ")) {
                    String p = part.strip();
                    if (!p.isEmpty() && DURATION.matcher(p).matches() && !named && !TIME_WORD.matcher(text).find()) {
                        bad.add(id + ": " + line);
                    }
                }
            }
        });
        assertEquals(List.of(), bad, "lengths of time without in / left / ago / time");
    }

    /** A rate names what is counted: "Profit/h 1.2M", "18 bosses/h" or "Kills 12 · 18/h", never "1.2M/h". */
    @Test
    void aRateNamesWhatItCounts() {
        List<String> bad = new ArrayList<>();
        cards.forEach((id, widget) -> lines(widget).forEach(line -> {
            String text = ICON.matcher(line).replaceAll("").strip();
            if (text.matches("[^A-Za-z]*\\d[\\d.,]*[kmMb]?/(h|s|min)\\b.*")) {
                bad.add(id + ": " + line);
            }
        }));
        assertEquals(List.of(), bad, "rates without a name");
    }

    /** One way to write a number on every card: "3/4", "40s", "2.3M" and "×12", never "3 / 4", "40 s", "2.3m" or "x12". */
    @Test
    void numbersAreWrittenOneWay() {
        Pattern other = Pattern.compile("\\b\\d[\\d.,]*[kMB]? / ~?\\d|\\d s\\b|\\d\\.\\d+m\\b|(?<![\\w!])x\\d");
        List<String> bad = new ArrayList<>();
        cards.forEach((id, widget) -> lines(widget).forEach(line -> {
            if (other.matcher(ICON.matcher(line).replaceAll("")).find()) {
                bad.add(id + ": " + line);
            }
        }));
        assertEquals(List.of(), bad, "numbers written another way");
    }

    /**
     * "One number" (round 17): a value is plain or has the colour of its state, and at most one on a card, the one the
     * player came for, is in the key colour. Mark it with {@code Ui.key} or {@code Ui.keyRow}; never colour text yourself.
     */
    @Test
    void aCardHasOneKeyNumberAndNoOtherAccent() {
        List<String> bad = new ArrayList<>();
        cards.forEach((id, widget) -> {
            List<String> keys = new ArrayList<>(), accents = new ArrayList<>();
            colours(widget.content().apply(widget.previewReader()), keys, accents);
            if (keys.size() > 1) bad.add(id + " has " + keys.size() + " keys: " + keys);
            if (!accents.isEmpty()) bad.add(id + " colours " + accents);
        });
        assertEquals(List.of(), bad, "cards with two key numbers or an accent of their own");
    }

    private static final Pattern WORDS = Pattern.compile("[A-Za-z0-9]");
    private static final List<ColorRef> ACCENTS = List.of(ThemeTokens.ACCENT, ThemeTokens.ACCENT_TEXT, ThemeTokens.INFO);

    private static void colours(Element element, List<String> keys, List<String> accents) {
        switch (element) {
            case Element.Text text -> text.spans().forEach(span -> {
                if (ThemeTokens.KEY_VALUE.equals(span.color())) keys.add(span.text());
                // A mark such as a star or an arrow is a sign, not a value.
                if (span.color() != null && ACCENTS.contains(span.color()) && WORDS.matcher(span.text()).find()) {
                    accents.add(span.text());
                }
            });
            case Element.Box box -> {
                // A chip, a button or a choice has a surface of its own.
                if (box.style().background() == null || BoxStyle.HUD_PANEL.equals(box.style())) {
                    colours(box.child(), keys, accents);
                }
            }
            case Element.Flex flex -> colours(flex.child(), keys, accents);
            case Element.Flow flow -> flow.children().forEach(child -> colours(child, keys, accents));
            case Element.Stack stack -> stack.children().forEach(child -> colours(child, keys, accents));
            case Element.Columns row -> {
                colours(row.label(), keys, accents);
                row.cells().forEach(cell -> colours(cell, keys, accents));
            }
            default -> { }
        }
    }
}
