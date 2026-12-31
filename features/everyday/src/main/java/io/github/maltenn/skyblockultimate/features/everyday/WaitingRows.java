package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.command.HelpOffers.Place;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * What waits for the player, from the values other features publish. A value that is absent is unknown, so it is left
 * out: nothing here guesses.
 */
final class WaitingRows {
    enum Group { READY, TERM, IDLE, TODAY, RUNNING }

    /**
     * @param news the kind of {@link SessionCard} news this row tells, or empty
     * @param place where the player goes for it, or null when no warp helps
     */
    record Row(Group group, String news, String label, String value, Place place) {
        Element draw() {
            return Ui.row(label, value, group == Group.READY ? Tone.SUCCESS : Tone.NEUTRAL);
        }
    }

    private static final ValueKey<Long> AUCTIONS = ValueKey.of("auctions.to_collect", Long.class);
    private static final ValueKey<Long> AUCTION_COINS = ValueKey.of("auctions.to_collect_coins", Long.class);
    private static final ValueKey<Long> AUCTION_DAYS = ValueKey.of("auctions.to_collect_seen_days", Long.class);
    private static final ValueKey<Long> BAZAAR = ValueKey.of("items.bazaar_orders_claimable", Long.class);
    private static final ValueKey<Long> FORGE_READY = ValueKey.of("mining.forge_ready", Long.class);
    private static final ValueKey<Long> FORGE_FREE = ValueKey.of("mining.forge_free", Long.class);
    private static final ValueKey<Long> FORGE_NEXT = ValueKey.of("mining.forge_next", Long.class);
    private static final ValueKey<String> FORGE_BEST = ValueKey.of("mining.forge_best", String.class);
    private static final ValueKey<Long> CROESUS = ValueKey.of("dungeon.croesus_unclaimed", Long.class);
    private static final ValueKey<String> KAT_WAITING = ValueKey.of("items.kat_waiting", String.class);
    private static final ValueKey<Boolean> KAT_FREE = ValueKey.of("items.kat_free", Boolean.class);
    private static final ValueKey<Long> SHOP_READY = ValueKey.of("items.shop_upgrades_ready", Long.class);
    private static final ValueKey<Long> SHOP_FREE = ValueKey.of("items.shop_upgrades_free", Long.class);
    private static final ValueKey<Long> SHOP_NEXT = ValueKey.of("items.shop_upgrades_next_seconds", Long.class);
    private static final ValueKey<Long> CONTESTS = ValueKey.of("garden.contest_unclaimed", Long.class);
    private static final ValueKey<Long> BOSSES = ValueKey.of("combat.boss_rewards_waiting", Long.class);
    private static final ValueKey<Long> MOB_TYPES = ValueKey.of("combat.mob_types_waiting", Long.class);
    private static final ValueKey<Long> CLOCK = ValueKey.of("everyday.clock_ready", Long.class);
    private static final ValueKey<Long> MINIONS = ValueKey.of("items.minions_known", Long.class);
    private static final ValueKey<Long> MINIONS_FULL = ValueKey.of("items.minions_full", Long.class);
    private static final ValueKey<Long> MINIONS_NEXT = ValueKey.of("items.minions_next_full_seconds", Long.class);
    private static final ValueKey<Long> COMPOSTER = ValueKey.of("garden.composter_left", Long.class);
    private static final ValueKey<Boolean> FETCHUR = ValueKey.of("mining.fetchur_done", Boolean.class);
    private static final ValueKey<Long> COMMISSIONS = ValueKey.of("mining.daily_commissions", Long.class);
    private static final ValueKey<Long> COMMISSIONS_LEFT = ValueKey.of("mining.daily_commissions_left", Long.class);
    private static final ValueKey<Boolean> COMMISSIONS_PARTIAL =
            ValueKey.of("mining.daily_commissions_partial", Boolean.class);

    private static final long DAY = 86_400;

    private final Values values;
    private final WaitingHabits habits;
    private final long now;
    private final List<Row> rows = new ArrayList<>();

    private WaitingRows(Values values, WaitingHabits habits, long now) {
        this.values = values;
        this.habits = habits;
        this.now = now;
    }

    /** Notes what the player uses, so that a thing given up long ago is not listed for ever. */
    static boolean learn(Values values, WaitingHabits habits, long now) {
        boolean changed = false;
        if (values.get(FORGE_NEXT).isPresent() || many(values, FORGE_READY) > 0) changed |= habits.did("forge", now);
        if (many(values, COMPOSTER) > 0) changed |= habits.did("composter", now);
        if (many(values, SHOP_NEXT) > 0 || many(values, SHOP_READY) > 0) changed |= habits.did("shop", now);
        if (values.get(FETCHUR).orElse(false)) changed |= habits.did("fetchur", now);
        if (many(values, COMMISSIONS) > 0) changed |= habits.did("commissions", now);
        return changed;
    }

    private static long many(Values values, ValueKey<Long> key) {
        return values.get(key).orElse(0L);
    }

    private long many(ValueKey<Long> key) {
        return many(values, key);
    }

    /** Most valuable first within its group. */
    static List<Row> of(Values values, WaitingHabits habits, long now, boolean ready, boolean idle, boolean today,
                        TermNews.Standing term, boolean asked) {
        var found = new WaitingRows(values, habits, now);
        if (ready) found.ready();
        if (ready && term != null) found.term(term, asked);
        if (idle) found.idle();
        if (today) found.today();
        return List.copyOf(found.rows);
    }

    /** The kinds of news the ready rows can tell. */
    static java.util.Set<String> news() {
        return java.util.Set.of(SessionCard.AUCTIONS, SessionCard.BAZAAR, SessionCard.FORGE, SessionCard.KAT,
                SessionCard.SHOP_UPGRADES, SessionCard.BOSS_REWARDS, SessionCard.MOB_TYPES, SessionCard.CLOCK, SessionCard.MAYOR);
    }

    private void add(Group group, String news, String label, String value, Place place) {
        rows.add(new Row(group, news, label, value, place));
    }

    private void count(ValueKey<Long> key, String news, String label, String one, String more, Place place) {
        long n = many(key);
        if (n > 0) add(Group.READY, news, label, n + " " + (n == 1 ? one : more), place);
    }

    private void ready() {
        long auctions = many(AUCTIONS), coins = many(AUCTION_COINS);
        long days = many(AUCTION_DAYS); // in a co-op somebody else may have collected them since
        if (auctions > 0) add(Group.READY, SessionCard.AUCTIONS, "Auctions", auctions
                + (days > 0 ? " seen " + days + "d ago" : " to collect")
                + (coins > 0 ? " · " + Format.shortNumber(coins) : ""), Place.HUB);
        count(BAZAAR, SessionCard.BAZAAR, "Bazaar", "order to claim", "orders to claim", Place.HUB);
        count(FORGE_READY, SessionCard.FORGE, "Forge", "item ready", "items ready", Place.FORGE);
        count(CROESUS, "", "Croesus", "run to open", "runs to open", Place.DUNGEON_HUB);
        values.get(KAT_WAITING).ifPresent(pet -> add(Group.READY, SessionCard.KAT, "Kat", pet + " done", Place.HUB));
        count(SHOP_READY, SessionCard.SHOP_UPGRADES, "Shop upgrades", "to claim", "to claim", Place.ELIZABETH);
        count(CONTESTS, "", "Jacob's contests", "reward to claim", "rewards to claim", null);
        count(BOSSES, SessionCard.BOSS_REWARDS, "Boss Collections", "reward to claim", "rewards to claim", null);
        count(MOB_TYPES, SessionCard.MOB_TYPES, "Mob types", "to claim", "to claim", null);
        count(CLOCK, SessionCard.CLOCK, "Enchanted Clock", "boost ready", "boosts ready", null);
    }

    /** News takes two rows: who, and what it is good for, or what ended when only that is the player's. On request all of it. */
    private void term(TermNews.Standing term, boolean asked) {
        Predicate<String> does = habit -> habits.daily(habit, now) || switch (habit) {
            case "farming" -> habits.daily("composter", now);
            case "mining" -> habits.daily("commissions", now) || habits.daily("puzzler", now) || habits.daily("fetchur", now);
            default -> false;
        };
        var actions = term.actions(does);
        add(Group.TERM, term.fresh() ? SessionCard.MAYOR : "", term.fresh() ? "New mayor" : "Mayor", term.names(), null);
        boolean over = term.fresh() && (asked || term.loss(does));
        if ((asked || !over) && !actions.isEmpty()) add(Group.TERM, "", "Now", TermNews.row(actions, 0), null);
        if (!term.fresh() && actions.size() > 2) add(Group.TERM, "", "", TermNews.row(actions, 2), null);
        var ended = term.ended(does);
        if (over && !ended.isEmpty()) add(Group.TERM, "", "Over", TermNews.row(ended, 0), null);
    }

    private void idle() {
        long free = many(FORGE_FREE);
        if (free > 0 && habits.within("forge", now, 14 * DAY)) {
            // One place, one row: what is ready there already leads the player to it.
            int ready = rows.stream().map(Row::news).toList().indexOf(SessionCard.FORGE);
            if (ready < 0) add(Group.IDLE, "", "Forge", free + (free == 1 ? " free slot" : " free slots"), Place.FORGE);
            else rows.set(ready, new Row(Group.READY, SessionCard.FORGE, "Forge", many(FORGE_READY) + " ready · " + free + " free", Place.FORGE));
        }
        if (many(SHOP_FREE) > 0 && habits.within("shop", now, 30 * DAY)) {
            add(Group.IDLE, "", "Community Shop", many(SHOP_FREE) == 1 ? "1 upgrade can start" : "2 upgrades can start",
                    Place.ELIZABETH);
        }
        if (values.get(KAT_FREE).orElse(false)) add(Group.IDLE, "", "Kat", "Has no pet", Place.HUB);
        // It ran within the last week: somebody who gave it up is left alone.
        if (values.get(COMPOSTER).filter(left -> left == 0).isPresent() && habits.within("composter", now, 7 * DAY)) {
            add(Group.IDLE, "", "Composter", "Empty", Place.GARDEN);
        }
        if (many(MINIONS_FULL) > 0) add(Group.IDLE, "", "Minions", "~" + many(MINIONS_FULL) + " of "
                + many(MINIONS) + " full", Place.HOME);
    }

    private void today() {
        List<String> open = new ArrayList<>();
        // Known by the feature that counts the day.
        if (values.get(FETCHUR).filter(done -> !done).isPresent() && habits.daily("fetchur", now)) open.add("Fetchur");
        long bonus = many(COMMISSIONS_LEFT);
        if (bonus > 0 && !values.get(COMMISSIONS_PARTIAL).orElse(true) && habits.daily("commissions", now)) {
            open.add(bonus + " bonus commission" + (bonus == 1 ? "" : "s"));
        }
        // A day after the last time they are open for sure, whatever hour they reset at.
        if (habits.openAgain("experiments", now)) open.add("Experiments");
        if (habits.openAgain("puzzler", now)) open.add("Puzzler");
        if (habits.openAgain("factions", now)) open.add("Faction quests");
        for (int i = 0; i < open.size(); i += 2) {
            add(Group.TODAY, "", i == 0 ? "Open today" : "", String.join(", ", open.subList(i, Math.min(i + 2, open.size()))), null);
        }
    }

    /** For the player who is about to leave: what runs, and for how long. */
    static List<Row> running(Values values) {
        var found = new WaitingRows(values, new WaitingHabits(""), 0);
        if (many(values, FORGE_FREE) > 0 || many(values, FORGE_READY) > 0) {
            values.get(FORGE_BEST).ifPresent(best -> found.add(Group.RUNNING, "", "Best Forge job", best, null));
        }
        found.time(FORGE_NEXT, "Forge", "next in ");
        found.time(SHOP_NEXT, "Shop upgrades", "next in ");
        found.time(COMPOSTER, "Composter", "empty in ");
        found.time(MINIONS_NEXT, "Minions", "next full in ~");
        return List.copyOf(found.rows);
    }

    private void time(ValueKey<Long> key, String label, String before) {
        long seconds = many(key);
        if (seconds > 0) add(Group.RUNNING, "", label, before + SkyblockCalendar.countdown(Duration.ofSeconds(seconds)), null);
    }
}
