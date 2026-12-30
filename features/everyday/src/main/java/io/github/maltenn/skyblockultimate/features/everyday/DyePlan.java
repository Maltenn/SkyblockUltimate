package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.features.everyday.DyeTable.Dye;
import io.github.maltenn.skyblockultimate.features.everyday.DyeTable.Factor;
import io.github.maltenn.skyblockultimate.features.everyday.DyeTable.Source;
import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * What a dye still takes. Nothing here is a countdown: without an RNG meter the chance is the same on every try, however
 * many came before, so what is left is the average from now on.
 *
 * @param best the source it is worked out for, null when several come together
 * @param chance of one try now, with every bonus that is known
 * @param tries how many it takes on average from now on, with the RNG meter when there is one
 * @param hours at a usual pace, infinite when nobody can say
 * @param coins on average, NaN without a cost or a price
 * @param hadOne the chance that what was done so far had brought one, without the dye's years
 */
record DyePlan(Source best, double chance, double tries, double hours, double coins, double hadOne, long done) {
    /** Magic Find on a drop stops counting there. */
    static final double MAGIC_FIND_CAP = 500;
    /** From here on the player's own mix is used in place of the usual one. */
    static final long OWN_MIX = 200;
    /** A source counts as open to the player after this many. */
    static final long OPEN = 3;
    private static final int STEPS = 400;

    /**
     * What is known about the player.
     *
     * @param magicFind 0 when it was not read
     * @param extra percent from Miracle Chance
     * @param times 1, 2 or 3 in this year
     */
    record Bonus(double magicFind, double extra, int times) {}

    /** @param meterXp what is in the dye's RNG meter, 0 for one nobody read */
    static DyePlan of(Dye dye, List<Long> done, Bonus bonus, long meterXp, ToDoubleFunction<String> price) {
        long all = 0;
        double none = 1;
        double usual = 0;
        double own = 0;
        for (int i = 0; i < dye.sources().size(); i++) {
            var source = dye.sources().get(i);
            long n = done.get(i);
            double now = chance(dye, source, bonus);
            all += n;
            none *= Math.pow(1 - chance(dye, source, new Bonus(bonus.magicFind(), bonus.extra(), 1)), n);
            usual += now * source.per() / 100;
            own += now * n;
        }
        if (dye.mix()) {
            double chance = all >= OWN_MIX ? own / all : usual;
            return new DyePlan(null, chance, 1 / chance, 1 / chance / dye.perHour(), Double.NaN, 1 - none, all);
        }
        DyePlan plan = null;
        boolean open = done.stream().anyMatch(n -> n >= OPEN);
        for (int i = 0; i < dye.sources().size(); i++) {
            var source = dye.sources().get(i);
            if (open && done.get(i) < OPEN) continue;
            double chance = chance(dye, source, bonus);
            double tries = dye.meter().isPresent() && source.xp() > 0
                    ? metered(chance, source.xp(), meterXp, dye.meter().get().goal()) : 1 / chance;
            double hours = source.per() > 0 ? tries / source.per() : Double.POSITIVE_INFINITY;
            var next = new DyePlan(source, chance, tries, hours, coins(source, tries, price), 1 - none, all);
            if (plan == null || (dye.way() == DyeTable.Way.COINS ? next.coins < plan.coins : next.hours < plan.hours)) plan = next;
        }
        return plan;
    }

    static double chance(Dye dye, Source source, Bonus bonus) {
        double find = dye.factor() == Factor.MAGIC_FIND && !source.own().equals("none")
                ? Math.clamp(bonus.magicFind(), 0, MAGIC_FIND_CAP) : 0;
        return Math.min(1, bonus.times() * (1 + find / 100) * (1 + (dye.extra() ? bonus.extra() : 0) / 100) / source.oneIn());
    }

    /** Tries on average with the dye picked in its meter: the chance grows up to three times, and a full meter gives it. */
    static double metered(double chance, int xpEach, long xp, long goal) {
        double left = Math.ceil((goal - Math.min(goal, xp)) / (double) xpEach);
        if (left < 1) return 1;
        double step = left / STEPS;
        double still = 1;
        double tries = 0;
        for (int i = 0; i < STEPS; i++) {
            double filled = Math.min(1, (xp + (i + .5) * step * xpEach) / goal);
            double now = Math.min(1, chance * (1 + 2 * filled));
            double after = still * Math.exp(-now * step);
            tries += (still - after) / now;
            still = after;
        }
        return Math.max(1, tries);
    }

    private static double coins(Source source, double tries, ToDoubleFunction<String> price) {
        String[] cost = source.own().split(":", 2);
        return switch (cost[0]) {
            case "coins" -> tries * Double.parseDouble(cost[1]);
            case "once" -> Double.parseDouble(cost[1]);
            case "item" -> tries * price.applyAsDouble(cost[1]);
            default -> Double.NaN;
        };
    }
}
