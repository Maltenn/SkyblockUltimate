package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaCrownCard.compact;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

/**
 * @param profit of this session, for orbs that began while we watched
 * @param done pigs ever, with those the player told us about
 * @param left pigs until {@code prize} is certain, 0 when nothing is ahead
 */
record ShinyPigCard(List<Line> pigs, long profit, long done, long tokens, long left, String prize, boolean stats, boolean npc) {
    /** @param metres from the pig to its orb, -1 while the pig is out of sight */
    record Line(int slot, boolean charged, long seconds, long metres, boolean soon) {}

    static ShinyPigCard preview() {
        return new ShinyPigCard(List.of(new Line(0, false, 48, 12, false)), 340_000, 37, 37, 963, "Crest", true, false);
    }

    static String clock(long seconds) {
        return SkyblockCalendar.countdown(seconds);
    }

    Element render(boolean expanded) {
        var rows = new ArrayList<Element>();
        for (var pig : pigs) {
            String name = pigs.size() > 1 ? "Shiny Pig " + (pig.slot + 1) : "Shiny Pig";
            if (pig.charged) rows.add(Ui.row(name, "loot ready", Tone.SUCCESS));
            else rows.add(Ui.row(name, (pig.seconds > 0 ? clock(pig.seconds) + " left" : "ending")
                    + (pig.metres < 0 ? "" : " · " + pig.metres + " m to orb"), pig.soon ? Tone.WARNING : Tone.NEUTRAL));
        }
        if (expanded || stats) {
            if (profit != 0) rows.add(Ui.row("Profit", (profit < 0 ? "-" : "") + compact(Math.abs(profit)) + (npc ? " NPC" : "")));
            if (done > 0) rows.add(Ui.row("Pigs done", Long.toString(done)));
        }
        if (expanded) {
            if (tokens > 0) rows.add(Ui.row("Tokens", tokens + " this session"));
            if (left > 0) rows.add(Ui.row(prize + " for sure", "in " + left + " pigs"));
        }
        return Ui.card(Element.EMPTY, rows);
    }
}
