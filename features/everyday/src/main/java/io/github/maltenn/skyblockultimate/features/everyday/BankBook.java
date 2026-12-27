package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.regex.Matcher;

/** One profile's bank: the rules and limits from its menus, the balances from the tab list or, without it, the menus. */
final class BankBook {
    /** A deposit that raises the next payout. {@code own}: into the member's own account of a co-op. */
    record Deposit(double coins, double gain, boolean own) {}

    /** A balance from a menu: co-op members, chests and Auto-Slayer change it without us, so it soon says nothing. */
    static final long MENU_SECONDS = 3600;
    /** From the tab list, which Hypixel keeps up to date. */
    private static final long LIVE = -1;

    private final Tracker tracker;
    /** Null until a bank menu was read. */
    BankRules read;
    double main;
    double own;
    double mainLimit;
    double ownLimit;
    /** The profile has a shared account and one of the player's own. */
    boolean coop;
    /** The menu of that account projected another payout than we do: say nothing rather than something wrong. */
    private boolean mainOdd;
    private boolean ownOdd;
    private long mainAt;
    private long ownAt;

    BankBook(Tracker tracker) {
        this.tracker = tracker;
        read = tracker.label("rules").map(BankRules::load).orElse(null);
        mainOdd = tracker.label("odd").isPresent();
        ownOdd = tracker.label("own_odd").isPresent();
        coop = tracker.label("coop").isPresent();
        mainAt = tracker.label("main_at").flatMap(SavedNumbers::whole).orElse(0L);
        ownAt = tracker.label("own_at").flatMap(SavedNumbers::whole).orElse(0L);
        main = saved("main");
        own = saved("own");
        mainLimit = saved("main_limit");
        ownLimit = saved("own_limit");
    }

    BankRules rules() {
        return read == null ? BankRules.STARTER : read;
    }

    private double saved(String key) {
        return tracker.label(key).flatMap(SavedNumbers::decimal).filter(n -> n >= 0).orElse(-1.0);
    }

    private void save(String key, double value) {
        if (value >= 0) tracker.setLabel(key, Double.toString(value));
    }

    private void rules(BankRules next) {
        if (next.equals(read)) return;
        read = next;
        tracker.setLabel("rules", next.save());
    }

    private void mark(String key, boolean on) {
        if (on) tracker.setLabel(key, "1");
        else tracker.removeLabel(key);
    }

    private void coop(boolean shared) {
        if (coop == shared) return;
        coop = shared;
        mark("coop", shared);
    }

    /** Forgets balances from a menu that are over an hour old, or from before the last payout. */
    void expire(long now) {
        if (old(mainAt, now)) main = -1;
        if (old(ownAt, now)) own = -1;
    }

    private static boolean old(long at, long now) {
        return at != LIVE && (at > now || now - at > MENU_SECONDS || BankInterest.payout(at) != BankInterest.payout(now));
    }

    /** Coins are about to move, or the tab list stopped showing the bank: wait for the next reading. */
    void forgetBalances() {
        main = own = -1;
        mainAt = ownAt = 0;
        tracker.removeLabel("main_at");
        tracker.removeLabel("own_at");
    }

    boolean missing() {
        return main < 0 || coop && own < 0;
    }

    /** Purse and every account together, or -1 while a balance is not known. */
    double owned(double purse) {
        return missing() ? -1 : purse + main + Math.max(0, own);
    }

    boolean live() {
        return mainAt == LIVE;
    }

    void tab(String line) {
        Matcher match = BankPatterns.TAB.compiled().matcher(line);
        if (!match.matches()) return;
        mainAt = ownAt = LIVE;
        coop(match.group("own") != null);
        main = BankPatterns.coins(match.group("main"));
        own = BankPatterns.coins(match.group("own"));
    }

    /** One of the two account menus. */
    void account(Menu menu, long now) {
        MenuItem deposit = menu.item("Deposit Coins").orElse(null);
        MenuItem information = menu.item("Information").orElse(null);
        if (deposit == null || information == null) return;
        Matcher balance = BankPatterns.find(BankPatterns.BALANCE, deposit);
        Matcher first = BankPatterns.find(BankPatterns.FIRST, deposit);
        BankRules found = BankPatterns.rules(information);
        if (balance == null || first == null || found == null) return;
        double coins = BankPatterns.coins(balance.group("coins"));
        double scale = Double.parseDouble(first.group("millions")) * 1e6 / found.brackets().getFirst().end();
        boolean small = scale < 0.99;
        rules(found);
        double limit = BankPatterns.limit(information);
        if (small) {
            save("own", own = coins);
            ownAt = now;
            tracker.setLabel("own_at", Long.toString(now));
            save("own_limit", ownLimit = limit);
        } else {
            save("main", main = coins);
            mainAt = now;
            tracker.setLabel("main_at", Long.toString(now));
            save("main_limit", mainLimit = limit);
        }
        Matcher projected = BankPatterns.find(BankPatterns.MENU_INTEREST, information);
        double ours = found.interest(coins, small ? BankRules.OWN_SCALE : 1);
        // The projection may be one deposit behind the balance, but never by a lot.
        boolean odd = Math.abs(scale - (small ? BankRules.OWN_SCALE : 1)) > 0.001 || projected != null
                && Math.abs(BankPatterns.coins(projected.group("coins")) - ours) > 1 + ours * 0.02;
        if (small) ownOdd = odd;
        else mainOdd = odd;
        mark(small ? "own_odd" : "odd", odd);
        if (small || menu.title().startsWith("Co-op")) {
            coop(true);
        }
    }

    /** Interest of both accounts at the next payout, or -1 while it is not known. */
    double projected() {
        if (read == null || !complete()) return -1;
        return read.interest(main, 1) + (own < 0 ? 0 : read.interest(own, BankRules.OWN_SCALE));
    }

    boolean odd(boolean personal) {
        return personal ? ownOdd : mainOdd;
    }

    /** Every account of the profile is known and adds up. */
    private boolean complete() {
        return main >= 0 && !mainOdd && (!coop || own >= 0 && !ownOdd);
    }

    /** The account where coins from the purse earn most, or null when no deposit is worth it. */
    Deposit deposit(double purse) {
        Deposit shared = deposit(purse, false);
        Deposit personal = deposit(purse, true);
        return shared == null || personal != null && personal.gain() >= shared.gain() ? personal : shared;
    }

    Deposit deposit(double purse, boolean personal) {
        double balance = personal ? own : main;
        if (odd(personal) || balance < 0) return null;
        double scale = personal ? BankRules.OWN_SCALE : 1;
        double limit = personal ? ownLimit : mainLimit;
        if (limit < 0) limit = BankRules.STARTER_LIMIT * scale;
        double coins = Math.min(purse, Math.min(limit, rules().goodEnd(scale)) - balance);
        if (coins < 1) return null;
        return new Deposit(coins, rules().interest(balance + coins, scale) - rules().interest(balance, scale), personal);
    }

    /** What {@code better} would pay on top of the account of today, at the balances of today; -1 when unknown. */
    double raise(BankRules now, BankRules better) {
        if (!complete()) return -1;
        double more = better.interest(main, 1) - now.interest(main, 1);
        return own < 0 ? more : more + better.interest(own, BankRules.OWN_SCALE) - now.interest(own, BankRules.OWN_SCALE);
    }

    /** The upgrades menu names the account of today, right after an upgrade too. */
    void current(BankRules account) {
        rules(account);
    }
}
