package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SpookyPatterns {
    /** Source: SkyHanni SpookyChestAlert.kt event.spooky.chat.chest; OBSERVED */
    static final TextPattern CHEST = TextPattern.anchored("chat.spooky.chest", " has appeared!",
            "^ *(?<call>PARTY|SPOOKY)! A (?<chest>Party Chest|Trick or Treat Chest) has appeared!.*$",
            "SPOOKY! A Trick or Treat Chest has appeared!", "PARTY! A Party Chest has appeared!");
    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt; OBSERVED */
    static final TextPattern FESTIVAL = TextPattern.of("sidebar.spooky.festival",
            "^ *Spooky Festival (?<time>(?:[0-9]+:){0,2}[0-9]+) *$", "Spooky Festival 50:54");
    /** Source: SkyHanni 9.8.0 ScoreboardEventSpooky.kt reads the footer line by its start; OBSERVED. The counts follow its
     * settings sample; UNVERIFIED */
    static final TextPattern CANDY = TextPattern.of("tab.spooky.candy",
            "^ *Your Candy: +(?<green>[0-9,]+) Green, (?<purple>[0-9,]+) Purple \\((?<points>[0-9,]+) pts\\.\\) *$",
            "Your Candy: 1 Green, 0 Purple (1 pts.)");
    /** Source: SkyHanni SpookyAchievement.kt spooky-candy; OBSERVED */
    static final TextPattern RESULT = TextPattern.anchored("chat.spooky.result", "Your Candy:",
            "^ *Your Candy: (?<candy>[0-9,]+) \\(Position #(?<position>[0-9,]+)\\).*$",
            "                   Your Candy: 4,036 (Position #342)");
    static final List<TextPattern> ALL = List.of(CHEST, FESTIVAL, CANDY, RESULT);

    private SpookyPatterns() {}

    static String kind(TextMatch match) {
        return "Party Chest".equals(match.group("chest")) ? "party" : "trick";
    }

    static long seconds(String time) {
        long total = 0;
        for (String part : time.split(":")) total = total * 60 + Long.parseLong(part);
        return total;
    }

    record Candy(long green, long purple, long points) {}

    static Candy candy(List<String> footer) {
        for (int i = 0; i < footer.size(); i++) {
            String line = footer.get(i);
            if (line.strip().equals("Your Candy:") && i + 1 < footer.size()) {
                line = line.strip() + " " + footer.get(i + 1).strip();
            }
            var matcher = CANDY.compiled().matcher(line);
            if (matcher.matches()) {
                var match = new TextMatch(CANDY, line, matcher);
                return new Candy(match.number("green"), match.number("purple"), match.number("points"));
            }
        }
        return null;
    }
}
