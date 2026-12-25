package io.github.maltenn.skyblockultimate.domain.tab;

import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.item.GardenIconPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * Splits a tab-list fact into players and widgets. Pure: no state, no events.
 *
 * <p>The SkyBlock tab list is four columns of twenty entries. A column starts with a header:
 * {@code Players (n)} (also {@code Guests} and {@code Coop}) starts a list of player names,
 * {@code Info} starts widgets. A widget is a line without indentation, such as {@code Skills: 55.3}
 * or {@code Commissions:}, followed by the indented lines under it; a blank line or the next
 * unindented line ends it. Inside a player list, a line that names a known widget also ends the
 * list. Widgets the mod does not know are kept with their name and lines and reported, never an
 * error.
 */
public final class TabListParser {
    private final PatternCatalog catalog;

    public TabListParser(PatternCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog);
    }

    public ParsedTabList parse(Facts.TabList fact) {
        List<String> players = new ArrayList<>();
        List<TabWidget> widgets = new ArrayList<>();
        List<String> unknown = new ArrayList<>();
        Values values = new Values();

        if (!hasSectionHeader(fact)) {
            // While a server loads, the list is plain player names without the SkyBlock columns.
            for (GameText entry : fact.entries()) {
                String text = CleanText.clean(entry.plain()).strip();
                if (!text.isEmpty()) {
                    players.add(text);
                }
            }
            return values.build(new TabList(players, widgets, List.of()), unknown);
        }

        boolean inPlayers = false;
        String header = null;
        List<String> lines = new ArrayList<>();
        for (GameText entry : fact.entries()) {
            String cleaned = CleanText.clean(entry.plain());
            String text = cleaned.strip();
            boolean indented = !text.isEmpty() && Character.isWhitespace(cleaned.charAt(0));
            if (!text.isEmpty()) {
                values.read(text);
            }
            if (text.isEmpty() || matches(TabPatterns.PLAYERS_HEADER, text) || matches(TabPatterns.INFO_HEADER, text)) {
                header = finish(header, lines, widgets, unknown);
                if (!text.isEmpty()) {
                    inPlayers = matches(TabPatterns.PLAYERS_HEADER, text);
                }
                continue;
            }
            if (inPlayers && !indented && !matches(TabPatterns.KNOWN_WIDGET, name(text))) {
                players.add(text);
                continue;
            }
            inPlayers = false;
            // The live Garden Level widget also arrives with a leading space after Area.
            if (indented && header != null && !matches(GardenIconPatterns.TAB, text)) {
                lines.add(text);
            } else {
                header = finish(header, lines, widgets, unknown);
                header = text;
            }
        }
        finish(header, lines, widgets, unknown);

        List<String> footer = new ArrayList<>();
        for (String line : fact.footer().plain().split("\n")) {
            String text = CleanText.clean(line).strip();
            if (!text.isEmpty()) {
                footer.add(text);
            }
        }
        return values.build(new TabList(players, widgets, footer), unknown);
    }

    private boolean hasSectionHeader(Facts.TabList fact) {
        for (GameText entry : fact.entries()) {
            String text = CleanText.clean(entry.plain()).strip();
            if (matches(TabPatterns.PLAYERS_HEADER, text) || matches(TabPatterns.INFO_HEADER, text)) {
                return true;
            }
        }
        return false;
    }

    /** Closes the widget under construction, if any; returns null as the new open header. */
    private String finish(String header, List<String> lines, List<TabWidget> widgets, List<String> unknown) {
        if (header != null) {
            String name = name(header);
            boolean known = matches(TabPatterns.KNOWN_WIDGET, name);
            widgets.add(new TabWidget(name, header, lines, known));
            if (!known) {
                unknown.add(header);
            }
        }
        lines.clear();
        return null;
    }

    /** A header's name: the text before the first colon or opening parenthesis. */
    static String name(String header) {
        int end = header.length();
        int colon = header.indexOf(':');
        if (colon >= 0) {
            end = colon;
        }
        int paren = header.indexOf(" (");
        if (paren >= 0 && paren < end) {
            end = paren;
        }
        return header.substring(0, end).strip();
    }

    private boolean matches(TextPattern declared, String text) {
        return catalog.compiled(declared).matcher(text).matches();
    }

    private Matcher matcher(TextPattern declared, String text) {
        Matcher matcher = catalog.compiled(declared).matcher(text);
        return matcher.matches() ? matcher : null;
    }

    /** The values read from the lines, wherever in the list they appear. */
    private final class Values {
        String area;
        String profile;
        Long level;
        Long gems;
        Long fairySouls;
        String bank;
        String personalBank;

        void read(String text) {
            Matcher m;
            if (area == null && (m = matcher(TabPatterns.AREA, text)) != null) {
                area = m.group("area").strip();
            } else if (profile == null && (m = matcher(TabPatterns.PROFILE, text)) != null) {
                profile = m.group("profile").strip();
            } else if (level == null && (m = matcher(TabPatterns.SKYBLOCK_LEVEL, text)) != null) {
                level = CleanText.number(m.group("level"));
            } else if (gems == null && (m = matcher(TabPatterns.GEMS, text)) != null) {
                gems = CleanText.number(m.group("gems"));
            } else if (fairySouls == null && (m = matcher(TabPatterns.FAIRY_SOULS, text)) != null) {
                fairySouls = CleanText.number(m.group("found"));
            } else if (bank == null && (m = matcher(TabPatterns.BANK, text)) != null) {
                bank = m.group("bank").strip();
                personalBank = m.group("personal") == null ? null : m.group("personal").strip();
            }
        }

        ParsedTabList build(TabList tabList, List<String> unknown) {
            return new ParsedTabList(tabList, unknown, Optional.ofNullable(area),
                    Optional.ofNullable(profile), Optional.ofNullable(level),
                    Optional.ofNullable(gems), Optional.ofNullable(fairySouls),
                    Optional.ofNullable(bank), Optional.ofNullable(personalBank));
        }
    }
}
