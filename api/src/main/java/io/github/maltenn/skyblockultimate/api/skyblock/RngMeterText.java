package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.math.BigDecimal;

/** Shared RNG menu text. The title alone cannot identify which XP a meter consumes. */
@Experimental
public final class RngMeterText {
    private RngMeterText() {}

    public static final TextPattern OVERVIEW = TextPattern.of("menu.dungeon.meter", "Catacombs RNG Meter",
            "Catacombs RNG Meter");
    public static final TextPattern TITLE = TextPattern.of("menu.dungeon.meter_title", "(?<prefix>.+) RNG Meter",
            "Catacombs RNG Meter");
    /** The part of a page title before " RNG Meter". */
    public static final TextPattern FLOOR = TextPattern.of("menu.dungeon.meter_detail",
            "(?:Catacombs )?(?:(?<floor>[FM][1-7])|\\((?<wrapped>[FM][1-7])\\))|Catacombs - Floor (?<number>[1-7])",
            "Catacombs (F1)", "M7", "Catacombs - Floor 1");
    public static final TextPattern SELECTED = TextPattern.of("menu.dungeon.meter_selected",
            "(?!.*\\bNOT SELECTED\\b).*\\bSELECTED\\b.*", "SELECTED", "▶ SELECTED!");
    public static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kKmM]?";
    public static final TextPattern SCORE = TextPattern.of("menu.dungeon.meter_score",
            "Dungeon Score: (?<score>" + NUMBER + ")\\s*/\\s*(?<goal>" + NUMBER + ")",
            "Dungeon Score: 489,850/75,000", "Dungeon Score: 1.5k/2M");
    public static final TextPattern PROGRESS = TextPattern.of("menu.dungeon.meter_progress",
            "\\s*(?<score>" + NUMBER + ")/(?<goal>" + NUMBER + ")\\s*",
            "                           12,345/75,000", "1,234,567/25M");
    public static final TextPattern SELECTABLE = TextPattern.of("menu.combat.slayer_rng_selectable", "Click to select!",
            "Click to select!");

    public static long number(String token) {
        int scale = switch (Character.toLowerCase(token.charAt(token.length() - 1))) {
            case 'k' -> 3;
            case 'm' -> 6;
            default -> 0;
        };
        String digits = scale == 0 ? token : token.substring(0, token.length() - 1);
        try {
            return new BigDecimal(digits.replace(",", "")).movePointRight(scale).longValueExact();
        } catch (ArithmeticException | NumberFormatException invalid) {
            return -1;
        }
    }
}
