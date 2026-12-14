package io.github.maltenn.skyblockultimate.domain.sidebar;

import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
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
    private final PatternCatalog catalog;

    public SidebarParser(PatternCatalog catalog) {
        this.catalog = Objects.requireNonNull(catalog);
    }

    public ParsedSidebar parse(Facts.Scoreboard fact) {
        ParsedSidebar.Builder out = new ParsedSidebar.Builder();
        List<String> lines = new ArrayList<>(fact.lines().size());
        List<List<String>> sections = new ArrayList<>();
        List<String> section = new ArrayList<>();
        List<String> unparsed = new ArrayList<>();
        boolean objectiveNext = false;
        for (GameText raw : fact.lines()) {
            String line = CleanText.clean(raw.plain()).strip();
            lines.add(line);
            if (line.isEmpty()) {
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
                continue;
            }
            if (!read(line, out)) {
                if (matches(SidebarPatterns.OBJECTIVE, line) != null) {
                    objectiveNext = true;
                } else if (matches(SidebarPatterns.FOOTER, line) == null) {
                    unparsed.add(line);
                }
            }
        }
        if (!section.isEmpty()) {
            sections.add(section);
        }
        String title = CleanText.clean(fact.title().plain()).strip();
        return out.build(new Sidebar(title, lines, sections, unparsed));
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
        } else if (out.motes == null && (m = matches(SidebarPatterns.MOTES, line)) != null) {
            out.motes = CleanText.number(m.group("amount"));
        } else if (out.northStars == null && (m = matches(SidebarPatterns.NORTH_STARS, line)) != null) {
            out.northStars = CleanText.number(m.group("amount"));
        } else {
            return false;
        }
        return true;
    }

    private Matcher matches(TextPattern declared, String line) {
        Matcher matcher = catalog.get(declared).compiled().matcher(line);
        return matcher.matches() ? matcher : null;
    }
}
