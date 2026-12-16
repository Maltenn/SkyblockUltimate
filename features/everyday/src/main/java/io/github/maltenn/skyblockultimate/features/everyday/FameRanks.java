package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Locale;

/** Unverified fallback percentages. Keep the table separate from measured profile yields. */
final class FameRanks {
    private FameRanks() {}

    static long perCookie(String rank) {
        int percent = switch (rank.toLowerCase(Locale.ROOT)) {
            case "settler" -> 110;
            case "citizen" -> 120;
            case "contributor" -> 130;
            case "philanthropist" -> 140;
            case "patron" -> 160;
            case "famous player" -> 180;
            case "attaché", "attache" -> 190;
            case "ambassador" -> 200;
            case "statesperson" -> 204;
            case "senator" -> 208;
            case "dignitary" -> 212;
            case "councilor" -> 216;
            case "minister" -> 220;
            case "premier" -> 222;
            case "chancellor" -> 224;
            case "supreme" -> 226;
            case "overseer" -> 228;
            case "regent" -> 230;
            case "viceroy" -> 232;
            case "sovereign" -> 234;
            case "archon" -> 236;
            case "imperator" -> 238;
            case "paragon" -> 240;
            default -> 100;
        };
        return 4_800L * percent / 100;
    }
}
