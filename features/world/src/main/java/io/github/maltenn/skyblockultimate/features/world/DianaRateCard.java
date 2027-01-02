package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.math.BigDecimal;
import java.util.*;

record DianaRateCard(DianaRateInputs inputs, DianaRateMath odds, Map<RareKind, Streak> streaks, String age) {
    record Streak(long since, double probability) {
        String text() {
            long percent = Math.round(100 * probability);
            return " · since " + since + " · " + (percent == 0 ? "<1" : percent) + "% get this dry";
        }
    }

    /** The same card for every restart of the feature; working the odds out is not free. */
    private static final class Preview {
        static final DianaRateCard CARD = sample();
    }

    static DianaRateCard preview() { return Preview.CARD; }

    private static DianaRateCard sample() {
        var sample = new DianaRateInputs(30, "menu", 0, 15, 312, "last drop", Rarity.MYTHIC, "");
        return new DianaRateCard(sample, DianaRateMath.calculate(sample.griffin(), sample.tracking(), sample.mf()),
                Map.of(), " 2h ago");
    }

    static String age(long now, long at) {
        if (at <= 0) return "";
        long minutes = Math.max(0, now - at) / 60_000;
        if (minutes == 0) return " just now";
        return " " + SkyblockCalendar.rough(minutes * 60) + " ago";
    }

    private static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }

    String hint() {
        String pet = inputs.griffin().name().charAt(0) + inputs.word().substring(1) + " Griffin";
        if (!inputs.griffinSource().isEmpty()) pet += " (" + inputs.griffinSource() + ")";
        return "Magic Find " + number(inputs.mf()) + " (" + inputs.mfSource() + ") · " + pet
                + " · Tracking from " + inputs.source() + age
                + (inputs.burrow() > 0 ? " +" + number(inputs.burrow()) + " from burrows" : "");
    }

    Element render(boolean expanded) {
        var header = Ui.header("Rare mob odds", Ui.chip("Tracking " + number(inputs.tracking()), Tone.ACCENT));
        var body = new ArrayList<Element>();
        odds.rares().forEach((kind, chance) -> {
            var streak = expanded ? streaks.get(kind) : null;
            body.add(Ui.row(kind == RareKind.INQUISITOR ? "Inquisitor" : kind.word,
                    (expanded ? DianaRateMath.odds(chance) : DianaRateMath.oneIn(chance))
                            + (streak == null ? "" : streak.text()),
                    streak != null && streak.probability() < 0.1 ? Tone.WARNING : Tone.NEUTRAL));
        });
        if (expanded) {
            odds.kills().forEach((reward, chance) -> body.addAll(Ui.rowLines(
                    reward == DianaMagicReward.LOOTING ? "Looting VII" : reward.title,
                    DianaRateMath.odds(chance) + " per kill · loot share "
                            + DianaRateMath.percent(DianaRateMath.share(chance)), Tone.NEUTRAL)));
            for (String part : hint().split(" · ")) body.add(Ui.hint(part));
        }
        // Keep the unlocked creatures together when the HUD folds the card.
        return Ui.card(header, List.of(new Element.Flow(false, body, Ui.ROW_GAP, Align.STRETCH)));
    }
}
