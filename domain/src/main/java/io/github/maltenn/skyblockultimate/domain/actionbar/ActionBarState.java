package io.github.maltenn.skyblockultimate.domain.actionbar;

import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.state.PublishedValues;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the action bar: health, defence and mana as values, and skill XP gains as
 * {@link SkillXpGained} events.
 *
 * <p>Since late 2026 Hypixel draws the stat icons with private-use glyphs from its resource pack
 * ({@code 5,580/5,205     924     747/747 400}); the patterns match the
 * glyphs, which the data repository can correct if they move. The bar is split into segments at
 * runs of two or more spaces and each segment is matched on its own. Hypixel repeats the bar about
 * twice a second, so a skill gain is reported only when its segment changes.
 */
public final class ActionBarState {
    private static final String LIVE = "live recording 2026-12-14 (testkit recordings/live)";
    private static final Pattern SEGMENTS = Pattern.compile(" {2,}");

    public static final TextPattern HEALTH = TextPattern.of(
            "actionbar.health",
            "(?<current>[\\d,]+)/(?<max>[\\d,]+)\\x{e010}",
            "5,580/5,205", "395/3,143");
    public static final TextPattern DEFENSE = TextPattern.of(
            "actionbar.defense",
            "(?<defense>[\\d,]+)\\x{e008}",
            "924", "173");
    public static final TextPattern MANA = TextPattern.of(
            "actionbar.mana",
            "(?<current>[\\d,]+)/(?<max>[\\d,]+)\\x{e003}(?: (?<overflow>[\\d,]+)\\x{e017})?",
            "747/747 400", "568/568");
    public static final TextPattern SKILL_XP = TextPattern.of(
            "actionbar.skill_xp",
            "\\+(?<gained>[\\d,.]+) (?<skill>Farming|Mining|Combat|Foraging|Fishing|Enchanting|Alchemy|Taming"
                    + "|Carpentry|Runecrafting|Social|Hunting|Catacombs) \\((?:(?<progress>[\\d,.]+)/(?<needed>[\\d,.]+)"
                    + "|(?<percent>[\\d.]+)%)\\)",
            "+12.5 Farming (1,234.5/50,000)", "+3 Mining (45.2%)", "+1,024 Combat (12,345/200,000)");

    private final PublishedValues values;
    private final SimpleEventBus events;
    private final PatternCatalog patterns;
    private String lastSkillSegment = "";

    public ActionBarState(PatternCatalog patterns, PublishedValues values, SimpleEventBus events) {
        this.patterns = Objects.requireNonNull(patterns);
        this.values = Objects.requireNonNull(values);
        this.events = Objects.requireNonNull(events);
    }

    public static void register(PatternCatalog catalog) {
        for (TextPattern pattern : List.of(HEALTH, DEFENSE, MANA)) {
            catalog.add(pattern, Confidence.VERIFIED, LIVE);
        }
        catalog.add(SKILL_XP, Confidence.UNVERIFIED, "game knowledge; not yet in a live recording");
    }

    /** Reads one action bar text (plain, with Hypixel's glyphs). */
    public void accept(String plain) {
        boolean sawSkill = false;
        for (String segment : segments(plain)) {
            Matcher m;
            if ((m = match(HEALTH, segment)) != null) {
                setNumber(SkyblockValues.HEALTH, m.group("current"));
                setNumber(SkyblockValues.MAX_HEALTH, m.group("max"));
            } else if ((m = match(DEFENSE, segment)) != null) {
                setNumber(SkyblockValues.DEFENSE, m.group("defense"));
            } else if ((m = match(MANA, segment)) != null) {
                setNumber(SkyblockValues.MANA, m.group("current"));
                setNumber(SkyblockValues.MAX_MANA, m.group("max"));
                String overflow = m.group("overflow");
                setNumber(SkyblockValues.OVERFLOW_MANA, overflow == null ? "0" : overflow);
            } else if ((m = match(SKILL_XP, segment)) != null) {
                sawSkill = true;
                if (!segment.equals(lastSkillSegment)) {
                    lastSkillSegment = segment;
                    events.post(new SkillXpGained(m.group("skill"), decimal(m.group("gained")),
                            optional(m.group("progress")), optional(m.group("needed")), optional(m.group("percent"))));
                }
            }
        }
        if (!sawSkill) {
            lastSkillSegment = "";
        }
    }

    /** Called when the player leaves SkyBlock. */
    public void leaveSkyblock() {
        values.withdrawAll();
        lastSkillSegment = "";
    }

    /** The segments of an action bar text, for readers and for coverage reports. */
    public static List<String> segments(String plain) {
        return SEGMENTS.splitAsStream(plain.strip()).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    private Matcher match(TextPattern pattern, String text) {
        Matcher m = patterns.compiled(pattern).matcher(text);
        return m.matches() ? m : null;
    }

    private void setNumber(io.github.maltenn.skyblockultimate.api.value.ValueKey<Long> key, String digits) {
        Long number = CleanText.number(digits);
        if (number != null) {
            values.set(key, number);
        }
    }

    private static double decimal(String digits) {
        return Double.parseDouble(digits.replace(",", ""));
    }

    private static OptionalDouble optional(String digits) {
        return digits == null ? OptionalDouble.empty() : OptionalDouble.of(decimal(digits));
    }
}
