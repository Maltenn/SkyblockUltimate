package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.track.TrackPeriod;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/** One menu's reading of the shared slayer ledger, even when profit tracking is off. */
final class SlayerTierWorth {
    private static final int MIN_BOSSES = 10;
    private static final Element UNKNOWN = Ui.value("–");
    private final Tracker ledger;
    private final List<TrackPeriod> periods;

    SlayerTierWorth(Tracker ledger, Instant now) {
        this.ledger = ledger;
        var zone = ZoneId.systemDefault();
        var month = now.atZone(zone).toLocalDate().withDayOfMonth(1).atStartOfDay(zone).toInstant();
        periods = Election.Term.at(now).start().isAfter(month)
                ? List.of(TrackPeriod.MAYOR, TrackPeriod.MONTH, TrackPeriod.TOTAL)
                : List.of(TrackPeriod.MONTH, TrackPeriod.MAYOR, TrackPeriod.TOTAL);
    }

    /** Whether enough bosses of this tier were counted to say what the player really made. */
    boolean known(Tier tier) {
        return !profit(tier).equals(UNKNOWN);
    }

    Element profit(Tier tier) {
        String key = SlayerLoot.key(tier.line().boss + " " + tier.roman());
        for (var period : periods) {
            double bosses = ledger.amount(period, "bosses_" + key);
            if (bosses < MIN_BOSSES || !Double.isFinite(bosses) || bosses != Math.rint(bosses)) continue;
            double average = ledger.amount(period, "profit_" + key) / bosses;
            if (!Double.isFinite(average) || Math.abs(average) >= Long.MAX_VALUE) continue;
            // Missing prices are counted across the whole ledger, not separately by tier.
            String prefix = ledger.amount(period, "unpriced") > 0 ? "~" : "";
            String text = prefix + SlayerProfit.signed(Math.round(average));
            return average < 0 ? Ui.value(text, Tone.DANGER) : Ui.value(text);
        }
        return UNKNOWN;
    }
}
