package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlayerTierWorthTest {
    private static final Tier FOUR = new Tier(SlayerLevels.ZOMBIE, 4);
    private Instant now = Instant.parse("2026-12-20T12:00:00Z");
    private Tracker ledger;

    @BeforeEach
    void start(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> now);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        ledger = game.services().trackers().tracker(SlayerTracker.TRACKER);
    }

    private void book(double bosses, double net) {
        ledger.add("bosses_revenant_4", bosses);
        ledger.add("profit_revenant_4", net);
    }

    @Test
    void tenBossesInTheMonthReplaceTheOlderTotalAndItsMissingPrices() {
        ledger.replace("bosses_revenant_4", 20);
        ledger.replace("profit_revenant_4", 400_000);
        ledger.replace("unpriced", 1);
        book(9, -110_000);
        assertEquals(Ui.value("~+10k"), new SlayerTierWorth(ledger, now).profit(FOUR));
        now = Election.Term.at(now).end().plusSeconds(1);
        book(1, -40_000);
        assertEquals(Ui.value("−15k", Tone.DANGER), new SlayerTierWorth(ledger, now).profit(FOUR));
        book(9, 240_000);
        assertEquals(Ui.value("+20k"), new SlayerTierWorth(ledger, now).profit(FOUR));
    }

    @Test
    void smallSamplesAndDamagedCountsStayBlank() {
        book(9, 900_000);
        assertEquals(Ui.value("–"), new SlayerTierWorth(ledger, now).profit(FOUR));
        ledger.replace("bosses_revenant_4", 10.5);
        assertEquals(Ui.value("–"), new SlayerTierWorth(ledger, now).profit(FOUR));
    }
}
