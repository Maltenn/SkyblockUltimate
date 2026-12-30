package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.everyday.DyePlan.Bonus;
import io.github.maltenn.skyblockultimate.features.everyday.DyeTable.Dye;
import java.util.*;
import org.junit.jupiter.api.Test;

class DyePlanTest {
    private static final Bonus NONE = new Bonus(0, 0, 1);

    private static Dye dye(String id) { return DyeTable.byId(id).orElseThrow(); }

    private static DyePlan plan(String id, Bonus bonus, long xp, long... done) {
        var dye = dye(id);
        var all = new ArrayList<Long>();
        for (int i = 0; i < dye.sources().size(); i++) all.add(i < done.length ? done[i] : 0L);
        return DyePlan.of(dye, all, bonus, xp, item -> 1_000_000);
    }

    @Test void bonusesMultiply() {
        var bone = dye("DYE_BONE");
        var source = bone.sources().getFirst();
        assertEquals(1 / 3e6, DyePlan.chance(bone, source, NONE), 1e-15);
        assertEquals(3 * 4 * 1.01 / 3e6, DyePlan.chance(bone, source, new Bonus(300, 1, 3)), 1e-12);
        assertEquals(6 / 3e6, DyePlan.chance(bone, source, new Bonus(900, 0, 1)), 1e-12, "capped");
        // Magic Find does nothing for a dragon and for a visitor.
        var end = dye("DYE_PEARLESCENT");
        assertEquals(1 / 12_500., DyePlan.chance(end, end.sources().getFirst(), new Bonus(300, 0, 1)), 1e-12);
        var brass = dye("DYE_COPPER");
        assertEquals(1e-5, DyePlan.chance(brass, brass.sources().getFirst(), new Bonus(300, 0, 1)), 1e-12);
    }

    @Test void whatWasDoneDoesNotBringItCloser() {
        var before = plan("DYE_JADE", NONE, 0, 0);
        var after = plan("DYE_JADE", NONE, 0, 100_000);
        assertEquals(100_000, before.tries(), 1);
        assertEquals(before.tries(), after.tries());
        assertEquals(0, before.hadOne());
        assertEquals(1 - 1 / Math.E, after.hadOne(), .001);
        assertEquals(20_000, before.hours(), 1);
    }

    /** Played out step by step with the rule of the meter, in place of the integral. */
    @Test void aPickedMeterShortensIt() {
        double chance = 1 / 5000., still = 1, tries = 0;
        for (int run = 0; ; run++) {
            double filled = run * 300 / 1e6;
            tries += still;
            if (filled >= 1) break;
            still *= 1 - chance * (1 + 2 * filled);
        }
        assertEquals(tries, plan("DYE_LIVID", NONE, 0).tries(), tries * .01);
        assertTrue(tries < 2500, "far fewer than 5,000: " + tries);
        assertEquals(1, plan("DYE_LIVID", NONE, 1_000_000).tries());
        assertTrue(plan("DYE_LIVID", NONE, 900_000).tries() < 334);
    }

    @Test void thePlayersOwnTierDecides() {
        assertEquals("Sven Packmaster V", plan("DYE_CELESTE", NONE, 0).best().label());
        assertEquals("Sven Packmaster III", plan("DYE_CELESTE", NONE, 0, 40, 20, 5).best().label());
        assertEquals("Sven Packmaster V", plan("DYE_CELESTE", NONE, 0, 1).best().label(), "one is no habit");
    }

    @Test void theOwnMixReplacesTheUsualOne() {
        var usual = plan("DYE_PELT", NONE, 0, 10);
        assertNull(usual.best());
        assertEquals(.4 / 5e4 + .28 / 25e3 + .19 / 1e4 + .1 / 5e3 + .03 / 2500, usual.chance(), 1e-9);
        assertEquals(1 / 2500., plan("DYE_PELT", NONE, 0, 0, 0, 0, 0, 200).chance(), 1e-9);
    }

    @Test void coins() {
        assertEquals("High Class Dice", plan("DYE_ARCHFIEND", NONE, 0).best().label());
        assertEquals(666 * 6_666_666., plan("DYE_ARCHFIEND", NONE, 0).coins(), 1e6);
        assertEquals(8e9, plan("DYE_HOLLY", NONE, 0).coins(), 1);
        assertEquals(20_000_000, plan("DYE_DARK_PURPLE", NONE, 0).coins());
    }
}
