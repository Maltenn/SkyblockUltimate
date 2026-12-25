package io.github.maltenn.skyblockultimate.domain.sidebar;

import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;

/**
 * Reads a sidebar fact into a {@link ParsedSidebar}. Pure: no state, no events, so it is tested
 * line by line and replayed against recordings.
 *
 * <p>Each line is matched once against the known lines in {@link SidebarPatterns}; the first match
 * wins. The line after {@code Objective} is the objective. Lines nothing recognises are kept as
 * {@link Sidebar#unparsed()}, never an error.
 */
public final class SidebarParser {
    /**
     * The glyphs before the area name, lost once the line is cleaned: everywhere, and in the Rift, whose
     * sidebar has no time line above it. Source: live recording 2026-12-14; Skyblocker SkyBlockIcons.java
     */
    private static final String AREA_GLYPHS = "\uE067\uE020";

    private final PatternCatalog catalog;

    public SidebarParser(PatternCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog);
    }

    boolean guestTitle(String title) {
        return matches(SidebarPatterns.GUEST_TITLE, title) != null;
    }

    boolean plainTitle(String title) {
        return matches(SidebarPatterns.PLAIN_TITLE, title) != null;
    }

    public ParsedSidebar parse(Facts.Scoreboard fact) {
        ParsedSidebar.Builder out = new ParsedSidebar.Builder();
        List<String> lines = new ArrayList<>(fact.lines().size());
        List<List<String>> sections = new ArrayList<>();
        List<String> section = new ArrayList<>();
        List<String> unparsed = new ArrayList<>();
        SidebarKinds kinds = new SidebarKinds(this::matches);
        Map<Integer, Integer> bars = null;
        Map<Integer, List<Integer>> symbols = null;
        boolean objectiveNext = false;
        boolean areaNext = false;
        for (GameText raw : fact.lines()) {
            String line = CleanText.clean(raw.plain()).strip();
            lines.add(line);
            if (line.startsWith("▎") && matches(SidebarPatterns.SEGMENTS, line) != null) {
                int percent = barPercent(raw.formatted(), line.length());
                if (percent >= 0) {
                    if (bars == null) bars = new HashMap<>();
                    bars.put(lines.size() - 1, percent);
                }
            }
            int row = symbolRow(line);
            if (row > 0) {
                var colors = symbolColors(raw.formatted(), line.codePointAt(line.length() - 1), row);
                if (!colors.isEmpty()) {
                    if (symbols == null) symbols = new HashMap<>();
                    symbols.put(lines.size() - 1, colors);
                }
            }
            if (line.isEmpty()) {
                kinds.blank();
                // Hypixel can leave the area blank for a while. What follows the gap is another section.
                areaNext = false;
                objectiveNext = false;
                if (!section.isEmpty()) {
                    sections.add(section);
                    section = new ArrayList<>();
                }
                continue;
            }
            section.add(line);
            if (objectiveNext) {
                objectiveNext = false;
                out.objective = line;
                kinds.add(line);
                continue;
            }
            boolean areaLine = areaNext || startsWithAreaGlyph(raw.plain());
            areaNext = false;
            if (areaLine && out.area == null && !isValueLine(line)) {
                Matcher area = matches(SidebarPatterns.AREA_AFTER_TIME, line);
                if (area != null) {
                    out.area = area.group("area").strip();
                    kinds.area();
                    continue;
                }
            }
            kinds.add(line);
            boolean hadTime = out.time != null;
            if (!read(line, out)) {
                if (matches(SidebarPatterns.OBJECTIVE, line) != null) {
                    objectiveNext = true;
                } else if (matches(SidebarPatterns.FOOTER, line) == null) {
                    unparsed.add(line);
                }
            } else if (!hadTime && out.time != null) {
                areaNext = true;
            }
        }
        if (!section.isEmpty()) {
            sections.add(section);
        }
        String title = CleanText.clean(fact.title().plain()).strip();
        Matcher mode = matches(SidebarPatterns.PROFILE_MODE, title);
        if (out.profileMode == null && mode != null) {
            out.profileMode = Objects.requireNonNullElse(mode.group("mode"), title.endsWith("☀") ? "Stranded" : "Ironman");
        }
        return out.build(new Sidebar(title, lines, sections, unparsed, bars == null ? Map.of() : bars,
                symbols == null ? Map.of() : symbols,
                kinds.all()));
    }

    /** How many times one symbol repeats at the end of a line with words in front, or 0. */
    private static int symbolRow(String line) {
        int end = line.length(), at = end - 1;
        if (end < 5) return 0;
        char symbol = line.charAt(at);
        if (symbol < 128 || Character.isLetterOrDigit(symbol) || Character.isSurrogate(symbol)) return 0;
        while (at > 0 && line.charAt(at - 1) == symbol) at--;
        return at > 0 && end - at >= 3 ? end - at : 0;
    }

    private static List<Integer> symbolColors(String formatted, int symbol, int length) {
        var colors = new ArrayList<Integer>(length);
        int color = -1;
        for (int i = 0; i < formatted.length(); i++) {
            char c = formatted.charAt(i);
            if (c == '§' && i + 1 < formatted.length()) {
                char code = Character.toLowerCase(formatted.charAt(++i));
                if (code == 'r') color = -1;
                else if (Character.digit(code, 16) >= 0) color = Character.digit(code, 16);
            } else if (c == symbol) {
                if (color < 0) return List.of();
                colors.add(color);
            }
        }
        return colors.size() == length ? List.copyOf(colors) : List.of();
    }

    private static boolean startsWithAreaGlyph(String plain) {
        String text = plain.strip();
        return !text.isEmpty() && AREA_GLYPHS.indexOf(text.charAt(0)) >= 0;
    }

    // Plain text validates the whole row without team fillers. Only formatted text knows the fill.
    private static int barPercent(String formatted, int length) {
        int colour = -1, filled = 0, count = 0;
        for (int i = 0; i < formatted.length(); i++) {
            char c = formatted.charAt(i);
            if (c == '§' && i + 1 < formatted.length()) {
                char code = Character.toLowerCase(formatted.charAt(++i));
                if (code == 'r') colour = -1;
                else if (Character.digit(code, 16) >= 0) colour = Character.digit(code, 16);
            } else if (c == '▎') {
                if (colour < 0) return -1;
                if (colour != 7) filled++;
                count++;
            }
        }
        return count == length ? Math.round(100f * filled / length) : -1;
    }

    /** True if the line is one of the value lines, so it is never taken for an area name. */
    private boolean isValueLine(String line) {
        for (TextPattern pattern : new TextPattern[] {SidebarPatterns.AREA, SidebarPatterns.SERVER,
                SidebarPatterns.DATE, SidebarPatterns.TIME, SidebarPatterns.PROFILE_MODE, SidebarPatterns.PURSE,
                SidebarPatterns.BITS, SidebarPatterns.COPPER, SidebarPatterns.SOWDUST, SidebarPatterns.MOTES,
                SidebarPatterns.NORTH_STARS, SidebarPatterns.OBJECTIVE, SidebarPatterns.FOOTER}) {
            if (matches(pattern, line) != null) {
                return true;
            }
        }
        return false;
    }

    /** Reads one line into {@code out}; false if it is none of the value lines. */
    private boolean read(String line, ParsedSidebar.Builder out) {
        Matcher m;
        if (out.purse == null && (m = matches(SidebarPatterns.PURSE, line)) != null) {
            out.purse = CleanText.number(m.group("coins"));
        } else if (out.bits == null && (m = matches(SidebarPatterns.BITS, line)) != null) {
            out.bits = CleanText.number(m.group("bits"));
        } else if (out.area == null && (m = matches(SidebarPatterns.AREA, line)) != null) {
            out.area = m.group("area").strip();
        } else if (out.server == null && (m = matches(SidebarPatterns.SERVER, line)) != null) {
            out.server = m.group("server");
            String room = m.group("room");
            if (room != null && matches(SidebarPatterns.SHAFT_LAYOUT, room) != null) out.shaftLayout = room;
        } else if (out.date == null && (m = matches(SidebarPatterns.DATE, line)) != null) {
            int day = Integer.parseInt(m.group("day"));
            if (day >= 1 && day <= 31) {
                out.date = SkyblockDate.Season.byName(m.group("season"))
                        .map(season -> new SkyblockDate(season, day))
                        .orElse(null);
            }
        } else if (out.time == null && (m = matches(SidebarPatterns.TIME, line)) != null) {
            out.time = m.group("time").replace(" ", "");
        } else if (out.profileMode == null && (m = matches(SidebarPatterns.PROFILE_MODE, line)) != null) {
            out.profileMode = m.group("mode");
        } else if (out.copper == null && (m = matches(SidebarPatterns.COPPER, line)) != null) {
            out.copper = CleanText.number(m.group("amount"));
        } else if (out.sowdust == null && (m = matches(SidebarPatterns.SOWDUST, line)) != null) {
            // Shortened ("30.1M") while it rises: a known line, but no exact balance.
            if (m.group("unit").isEmpty() && m.group("decimals") == null) {
                out.sowdust = CleanText.number(m.group("amount"));
            }
        } else if (out.motes == null && (m = matches(SidebarPatterns.MOTES, line)) != null) {
            try {
                double amount = Double.parseDouble(m.group("amount").replace(",", ""));
                out.motes = Double.isFinite(amount) ? amount : null;
            } catch (NumberFormatException ignored) {
                return false;
            }
        } else if (out.northStars == null && (m = matches(SidebarPatterns.NORTH_STARS, line)) != null) {
            out.northStars = CleanText.number(m.group("amount"));
        } else {
            return false;
        }
        return true;
    }

    private Matcher matches(TextPattern declared, String line) {
        Matcher matcher = catalog.compiled(declared).matcher(line);
        return matcher.matches() ? matcher : null;
    }
}
