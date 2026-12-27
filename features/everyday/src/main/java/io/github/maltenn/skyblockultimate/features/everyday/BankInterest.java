package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.CookieBuff;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.PiggyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Matcher;

/**
 * The next bank interest, what it paid so far, and coins that lie in the wrong place: in the purse when the bank pays,
 * or in the purse when a death takes a tenth.
 *
 * <p>Interest is paid when a season (three SkyBlock months) begins: in recording 2026-12-14-menus the tab list went from
 * "15 Hours" to "14 Hours" as Winter 18th began, exactly 15 hours before Early Spring 1st. So the countdown needs
 * neither the menu nor the tab list.
 */
@RegisterFeature(id = "everyday.bank_interest")
public final class BankInterest implements Feature {
    public static final String ID = "everyday.bank_interest";
    public static final Setting<Boolean> REMIND = Setting.toggle(ID + ".remind", true);
    public static final Setting<Long> REMIND_MINUTES = Setting.wholeNumber(ID + ".remind_minutes", 60, 1, 600);
    public static final Setting<Long> MIN_GAIN = Setting.wholeNumber(ID + ".min_gain", 10_000, 0, 1_000_000);
    /** Stands in for {@link #MIN_GAIN} until the mod has seen this profile's bank. */
    public static final Setting<Long> MIN_PURSE = Setting.wholeNumber(ID + ".min_purse", 1_000_000, 0, 1_000_000_000);
    public static final Setting<Boolean> DEATH = Setting.toggle(ID + ".death", true);
    public static final Setting<Long> MIN_LOSS = Setting.wholeNumber(ID + ".min_loss", 500_000, 10_000, 100_000_000);
    public static final Setting<Boolean> MENU_LINES = Setting.toggle(ID + ".menu_lines", true);

    public static final ValueKey<Long> SECONDS = ValueKey.of("bank.interest_seconds", Long.class);
    public static final ValueKey<Long> EXPECTED = ValueKey.of("bank.interest_expected", Long.class);
    public static final ValueKey<Long> LAST = ValueKey.of("bank.interest_last", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("bank.interest_total", Long.class);
    static final ValueKey<Long> DEPOSIT = ValueKey.of("bank.deposit", Long.class);
    static final ValueKey<Long> GAIN = ValueKey.of("bank.deposit_gain", Long.class);
    static final ValueKey<Long> LOSS = ValueKey.of("bank.death_loss", Long.class);
    /** Payout close and a deposit still helps: the only time the card comes up on its own. */
    static final ValueKey<Boolean> SOON = ValueKey.of("bank.deposit_soon", Boolean.class);

    static final long SEASON_SECONDS = 3L * SkyblockCalendar.DAYS_PER_MONTH * SkyblockCalendar.DAY_SECONDS;
    private static final int CARD_SECONDS = 600;
    private static final long DAY_MILLIS = 86_400_000L;
    /** Checks, one a second, until sidebar, tab list and armor of a new island are in. */
    private static final int SETTLE = 4;

    private static final class Buff {
        boolean on;
    }

    private record Payout(long coins, String account, boolean away, long at) {}

    private static final Kept<Buff> BUFF = new Kept<>(Buff::new);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private Prices prices;
    private SkyblockState sky;
    private InstantSource clock;
    private InventoryQuery inventory;
    private Tracker tracker;
    private BankBook book;
    private DeathCoins death;
    private String profile = "";
    private int age;
    /** Payouts since joining, until the server says which profile this is. */
    private final List<Payout> early = new ArrayList<>();
    private Menu page;
    private Map<Integer, List<MenuLine>> notes = Map.of();
    /** The next payout as the tab list has it, or -1. */
    private double shown;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<Long> expected;
    private ValuePublisher<Long> last;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> deposit;
    private ValuePublisher<Long> gain;
    private ValuePublisher<Long> loss;
    private ValuePublisher<Boolean> soon;

    @Override
    public void activate(FeatureContext context) {
        CookieBuff.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        sky = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        inventory = context.service(InventoryQuery.class);
        tracker = context.service(Trackers.class).tracker(Id.of("bank"));
        seconds = context.own(values.publish(SECONDS));
        expected = context.own(values.publish(EXPECTED));
        last = context.own(values.publish(LAST));
        total = context.own(values.publish(TOTAL));
        deposit = context.own(values.publish(DEPOSIT));
        gain = context.own(values.publish(GAIN));
        loss = context.own(values.publish(LOSS));
        soon = context.own(values.publish(SOON));
        BUFF.open(context);
        profile = "";
        book = null;
        death = null;
        early.clear();
        age = 0;
        shown = -1;
        closed();
        seconds.set(left(clock.instant()));
        publish();

        readTab();
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::open);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::open)));
        context.own(tracker.onReset(this::publish));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), BankPatterns.INTEREST, this::paid));
        context.on(TabWidgetChanged.class, change -> {
            if (change.name().equals("Profile") || change.name().equals("Bank")) readTab();
        });
        context.on(MenuChanged.class, change -> change.menu().ifPresentOrElse(this::menu, this::closed));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), PiggyPatterns.DAMAGE, match -> {
            if (death != null) death.died(match);
        }));
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) ->
                page == menu ? notes.getOrDefault(item.slot(), List.of()) : List.of()));
        context.own(settings.onChange(MENU_LINES, on -> sky.menu().ifPresent(this::menu)));
        context.scheduler().every(20, this::check);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Bank interest")
                .takesTurns("everyday.coin_tracker", 20).rows(1)
                .happening(r -> r.get(SOON).orElse(false)).content(BankInterest::content)
                .preview(SOON, true).preview(SECONDS, 480L).preview(DEPOSIT, 6_000_000L)
                .preview(GAIN, 120_000L).preview(EXPECTED, 959_100L).preview(TOTAL, 12_400_000L)
                .preview(LOSS, 600_000L).build()));
    }

    /** Labels belong to a profile, so nothing is read or told before its id is known. */
    private void open(String id) {
        if (id.equals(profile)) return;
        profile = id;
        age = 0;
        book = new BankBook(tracker);
        death = new DeathCoins(values, sky, inventory, tracker);
        shown = -1;
        clearDeposit();
        loss.clear();
        for (Payout payout : early) paid(payout);
        early.clear();
        publish();
        readTab();
        sky.menu().ifPresent(this::menu);
    }

    private void readTab() {
        var tab = sky.tabList();
        Optional<String> line = tab.widget("Profile").flatMap(w -> w.value("Bank"));
        if (line.isEmpty()) line = tab.widget("Bank").map(TabWidget::headerValue);
        if (book == null) {
            // The profile is not known yet: only the line about interest can be used.
        } else if (line.isPresent()) {
            book.tab(line.get());
            if (tracker.label("seen").isEmpty()) tracker.setLabel("seen", "1");
        } else if (book.live()) {
            book.forgetBalances();
        }
        // Keep the last reading while the tab list is rebuilt.
        tab.widget("Profile").ifPresent(widget -> shown = widget.value("Interest")
                .map(BankPatterns.TAB_INTEREST.compiled()::matcher).filter(Matcher::matches)
                .map(match -> BankPatterns.coins(match.group("coins"))).orElse(-1.0));
        expect();
    }

    /** What the tab list says; without it what the balances of both accounts earn. */
    private void expect() {
        double next = shown >= 0 ? shown : book == null ? -1 : book.projected();
        if (next < 0) expected.clear();
        else expected.set(Math.round(next));
    }

    /** A solo and a co-op account each send a line, seconds apart. The last payout is the sum of both. */
    private void paid(TextMatch match) {
        long coins = Math.round(BankPatterns.coins(match.group("coins")));
        if (coins <= 0) return;
        var payout = new Payout(coins, match.group("account"), match.group("away") != null, clock.instant().getEpochSecond());
        if (book == null) early.add(payout);
        else paid(payout);
    }

    private void paid(Payout payout) {
        long coins = payout.coins(), now = payout.at();
        boolean same = now - number("paid_at") < 60;
        tracker.setLabel("last", Long.toString(same ? number("last") + coins : coins));
        tracker.setLabel("paid_at", Long.toString(now));
        tracker.add("interest", coins);
        publish();
        triggers.fire(Id.of("bank.interest"), Map.of("coins", coins, "account", payout.account(),
                "away", payout.away()));
    }

    private long number(String label) {
        return tracker.label(label).flatMap(SavedNumbers::whole).orElse(0L);
    }

    private void publish() {
        long sum = Math.round(tracker.total("interest"));
        if (sum > 0) total.set(sum);
        else total.clear();
        long paid = number("last");
        if (paid > 0) last.set(paid);
        else last.clear();
    }

    /** Which payout period a moment is in. */
    static long payout(long epochSecond) {
        return Math.floorDiv(epochSecond - SkyblockCalendar.EPOCH_SECOND, SEASON_SECONDS);
    }

    /** Seconds until the next season begins. */
    static long left(Instant now) {
        return SEASON_SECONDS - Math.floorMod(now.getEpochSecond() - SkyblockCalendar.EPOCH_SECOND, SEASON_SECONDS);
    }

    private void check() {
        long now = clock.instant().getEpochSecond();
        long left = left(clock.instant());
        seconds.set(left);
        if (book == null) return;
        if (age < SETTLE) {
            age++;
            return;
        }
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        Long purse = values.get(SkyblockValues.PURSE).orElse(null);
        book.expire(now);
        if (book.missing()) readTab();
        expect();
        // Nobody leaves a run for the bank, and the Rift has no purse.
        if (purse == null || island.isEmpty() || DeathCoins.free(island)) {
            clearDeposit();
            loss.clear();
            return;
        }
        interest(purse, left, now);
        death(purse, island);
    }

    private void clearDeposit() {
        deposit.clear();
        gain.clear();
        soon.clear();
    }

    private void interest(long purse, long left, long now) {
        // A Stranded profile cannot walk to a banker.
        boolean away = book.read == null && values.get(SkyblockValues.PROFILE_MODE).filter("Stranded"::equals).isPresent();
        BankBook.Deposit best = away ? null : book.deposit(purse);
        if (best == null || best.gain() < Math.max(1, settings.get(MIN_GAIN))) {
            clearDeposit();
            if (!away && book.read == null && tracker.label("seen").isEmpty()) unseen(purse, left, now);
            return;
        }
        deposit.set((long) best.coins());
        gain.set((long) best.gain());
        boolean due = due(left);
        soon.set(due && left <= CARD_SECONDS);
        // A boss fight is short: told right after it, with the numbers of that moment.
        if (!due || InFight.now(values) || !once(now)) return;
        String where = !book.coop ? "" : best.own() ? " in your personal account" : " in the co-op account";
        alerts.line("Interest in " + time((left + 59) / 60) + " · " + Format.shortNumber((long) best.coins()) + where
                + " adds " + (book.read == null ? "at least " : "") + Format.shortNumber((long) best.gain()), 6);
        triggers.fire(Id.of("bank.interest_soon"), Map.of("minutes", (left + 59) / 60, "deposit", (long) best.coins(),
                "gain", (long) best.gain(), "personal", best.own()));
    }

    private boolean due(long left) {
        return settings.get(REMIND) && left <= settings.get(REMIND_MINUTES) * 60;
    }

    /** Once per payout, also after a warp, and not to somebody who is at the bank. */
    private boolean once(long now) {
        if (sky.menu().filter(menu -> menu.type().startsWith("bank")).isPresent()) return false;
        String payout = Long.toString(payout(now));
        if (tracker.label("reminded").filter(payout::equals).isPresent()) return false;
        tracker.setLabel("reminded", payout);
        return true;
    }

    /** Neither the tab list nor a menu ever showed this bank: a full purse is all there is to go by. */
    private void unseen(long purse, long left, long now) {
        if (purse <= 0 || purse < settings.get(MIN_PURSE) || !due(left) || InFight.now(values) || !once(now)) return;
        alerts.line("Bank interest in " + SkyblockCalendar.countdown(Duration.ofSeconds(left)) + " · "
                + Format.shortNumber(purse) + " in purse", 6);
        triggers.fire(Id.of("bank.interest_soon"), Map.of("minutes", (left + 59) / 60, "deposit", purse,
                "gain", 0L, "personal", false));
    }

    private void death(long purse, String island) {
        Boolean cookie = death.cookie();
        Buff buff = BUFF.of(values);
        boolean ended = buff.on && Boolean.FALSE.equals(cookie);
        if (cookie != null) buff.on = cookie;
        long lost = death.loss(purse);
        long set = settings.get(MIN_LOSS);
        boolean banker = values.get(SkyblockValues.PROFILE_MODE).filter("Stranded"::equals).isEmpty();
        // A limit of the player's own counts as it is.
        long limit = banker && set == MIN_LOSS.defaultValue() ? DeathCoins.limit(set, book.owned(purse)) : set;
        if (lost < limit) loss.clear();
        else loss.set(lost);
        // Banked or spent: the next large purse is news again. Changing armor or pet is not.
        long risk = tracker.label("risk").flatMap(SavedNumbers::whole).orElse(0L);
        // So is a purse that grew past the limit after a word about few coins. Older versions saved a 1.
        boolean grown = risk >= DeathCoins.SMALL && risk < set && lost >= set;
        if ((grown || purse / 10 < (risk < DeathCoins.SMALL ? set : Math.min(risk, set)) / 2) && tracker.label("risk").isPresent()) {
            tracker.removeLabel("risk");
        }
        if (lost < limit || !settings.get(DEATH)) return;
        // Few coins: the Hub counts too, where new players die and the banker stands. The end of a cookie is no news of its own.
        boolean few = lost < set;
        if (few && sky.menu().filter(menu -> menu.type().startsWith("bank")).isPresent()) return;
        ended &= !few;
        long now = clock.millis();
        if (!ended) {
            long told = tracker.label("risk_told").flatMap(SavedNumbers::whole).orElse(Long.MIN_VALUE / 2);
            if (InFight.now(values)
                    || DeathCoins.calm(island) && !(few && Islands.id(island).equals("hub")) || tracker.label("risk").isPresent()
                    || told <= now && now - told < DAY_MILLIS) return;
        }
        tracker.setLabel("risk", Long.toString(lost));
        tracker.setLabel("risk_told", Long.toString(now));
        alerts.line((ended ? "Cookie Buff ended · a" : "A") + " death costs up to " + Format.shortNumber(lost)
                + " of your purse" + (ended || !banker ? "" : " · the bank is safe"), 6);
        triggers.fire(Id.of("bank.death_risk"), Map.of("loss", lost, "purse", purse, "cookie_ended", ended));
    }

    private void closed() {
        page = null;
        notes = Map.of();
    }

    private void menu(Menu menu) {
        closed();
        if (book == null || menu.items().isEmpty()) return;
        if (menu.type().startsWith("bank")) {
            // Purse and tab list follow a deposit a moment later.
            age = 0;
            book.expire(clock.instant().getEpochSecond());
        }
        switch (menu.type()) {
            case "accessory_bag" -> death.bag(menu);
            case "bank" -> {
                book.account(menu, clock.instant().getEpochSecond());
                note(menu, accountNotes(menu));
            }
            case "bank_deposit", "bank_withdrawal" -> {
                if (!book.live()) book.forgetBalances();
            }
            case "bank_upgrades" -> note(menu, upgradeNotes(menu));
            default -> { }
        }
    }

    private void note(Menu menu, Map<Integer, List<MenuLine>> lines) {
        if (!settings.get(MENU_LINES)) return;
        page = menu;
        notes = lines;
    }

    private static List<MenuLine> under(MenuItem item, List<TooltipLine> lines) {
        // The last lines of a button say what a click does: ours go above them.
        int last = item.lore().size() - 1;
        while (last > 0 && !item.lore().get(last).isBlank()) last--;
        int after = last <= 0 ? item.lore().size() - 1 : last - 1;
        return lines.stream().map(line -> new MenuLine(after, line)).toList();
    }

    /** On "Deposit Coins": what the purse would add, and how much room is left at a good rate. */
    private Map<Integer, List<MenuLine>> accountNotes(Menu menu) {
        MenuItem button = menu.item("Deposit Coins").orElse(null);
        if (button == null || book.read == null) return Map.of();
        Matcher first = BankPatterns.find(BankPatterns.FIRST, button);
        Matcher shown = BankPatterns.find(BankPatterns.BALANCE, button);
        if (first == null || shown == null) return Map.of();
        BankRules rules = book.read;
        double scale = Double.parseDouble(first.group("millions")) * 1e6 / rules.brackets().getFirst().end();
        boolean own = scale < 0.99;
        if (book.odd(own)) return Map.of();
        double balance = BankPatterns.coins(shown.group("coins"));
        var lines = new ArrayList<TooltipLine>();
        long purse = values.get(SkyblockValues.PURSE).orElse(0L);
        BankBook.Deposit best = book.deposit(purse, own);
        if (best != null && best.gain() >= 1) {
            lines.add(new TooltipLine(Format.shortNumber((long) best.coins()) + " from your purse adds "
                    + Format.shortNumber((long) best.gain()) + " a payout", TooltipLine.AQUA));
        }
        double room = rules.goodEnd(scale) - balance;
        var bracket = rules.at(balance, scale);
        if (room >= 1 && bracket != null) {
            lines.add(new TooltipLine("Next " + Format.shortNumber((long) (bracket.end() * scale - balance))
                    + " earns " + percent(bracket.rate() * rules.bonus()), TooltipLine.GRAY));
        } else {
            lines.add(new TooltipLine(bracket == null ? "More coins here earn nothing"
                    : "More coins here earn only " + percent(bracket.rate() * rules.bonus()), TooltipLine.GRAY));
        }
        return Map.of(button.slot(), under(button, lines));
    }

    /** On the next account: what it adds at the balance of today, and when it has paid for itself. */
    private Map<Integer, List<MenuLine>> upgradeNotes(Menu menu) {
        List<MenuItem> accounts = menu.items().stream().filter(i -> BankPatterns.rules(i) != null).toList();
        for (int i = 0; i < accounts.size(); i++) {
            if (BankPatterns.find(BankPatterns.CURRENT, accounts.get(i)) == null) continue;
            BankRules now = BankPatterns.rules(accounts.get(i));
            book.current(now);
            if (i + 1 == accounts.size()) return Map.of();
            MenuItem next = accounts.get(i + 1);
            BankRules better = BankPatterns.rules(next);
            double more = book.raise(now, better);
            if (more < 0) return Map.of();
            var lines = new HashMap<Integer, List<MenuLine>>();
            lines.put(next.slot(), under(next, upgrade(next, now, more)));
            return lines;
        }
        return Map.of();
    }

    private List<TooltipLine> upgrade(MenuItem next, BankRules now, double more) {
        if (more < 1) {
            return List.of(new TooltipLine("Adds no interest until you bank over "
                    + Format.shortNumber(now.lastEnd(1)), TooltipLine.GRAY));
        }
        var lines = new ArrayList<TooltipLine>();
        lines.add(new TooltipLine("Adds " + Format.shortNumber((long) more) + " a payout at your balance", TooltipLine.AQUA));
        double cost = 0;
        boolean complete = true;
        boolean list = false;
        for (String raw : next.lore()) {
            String line = raw.strip();
            if (!list) {
                list = line.equals("Cost");
                continue;
            }
            if (line.isEmpty()) break;
            Matcher coins = BankPatterns.COST_COINS.compiled().matcher(line);
            Matcher item = BankPatterns.COST_ITEM.compiled().matcher(line);
            if (coins.matches()) {
                cost += BankPatterns.coins(coins.group("coins"));
            } else {
                OptionalDouble each = item.matches() ? price(item.group("item")) : OptionalDouble.empty();
                if (each.isPresent()) cost += each.getAsDouble() * BankPatterns.coins(item.group("count"));
                else complete = false;
            }
        }
        if (cost > 0) {
            double days = cost / more * SEASON_SECONDS / 86_400;
            lines.add(new TooltipLine((complete ? "Pays off in " : "Coins alone pay off in ")
                    + (days < 1 ? "a day" : days < 730 ? Math.round(days) + " days"
                            : Math.round(days / 365) + " years"), TooltipLine.GRAY));
        }
        return lines;
    }

    private OptionalDouble price(String name) {
        // Without the Bazaar the blocks are farmed, not bought.
        if (prices.valuation() == Valuation.NPC) return OptionalDouble.empty();
        Optional<String> id = prices.idForName(name);
        if (id.isEmpty()) return OptionalDouble.empty();
        OptionalDouble price = prices.bazaarBuy(id.get());
        return price.orElse(0) > 0 ? price : OptionalDouble.empty();
    }

    /** {@code 2.8%}, {@code 0.014%}. */
    static String percent(double rate) {
        return new java.math.BigDecimal(rate * 100).round(new java.math.MathContext(3)).stripTrailingZeros()
                .toPlainString() + "%";
    }

    static String time(long minutes) {
        return minutes < 60 ? minutes + "m" : minutes % 60 == 0 ? minutes / 60 + "h"
                : minutes / 60 + "h " + minutes % 60 + "m";
    }

    static Element content(ValueReader r) {
        Long seconds = r.get(SECONDS).orElse(null);
        if (seconds == null) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        String next = "Interest in " + time((seconds + 59) / 60);
        Long more = r.get(GAIN).orElse(null);
        Long expected = r.get(EXPECTED).orElse(null);
        if (more != null) {
            rows.add(Ui.itemRow(CoinTracker.COIN_ICON, next, "+" + Format.shortNumber(more)
                    + " for " + Format.shortNumber(r.get(DEPOSIT).orElse(0L)), Tone.SUCCESS));
            if (expected != null) rows.add(Ui.row("Next payout", Format.shortNumber(expected)));
        } else {
            rows.add(Ui.itemRow(CoinTracker.COIN_ICON, next, expected == null ? "" : Format.shortNumber(expected),
                    Tone.NEUTRAL));
        }
        r.get(LOSS).ifPresent(n -> rows.add(Ui.row("Lost on death", Format.shortNumber(n), Tone.WARNING)));
        r.get(TOTAL).ifPresent(coins -> rows.add(Ui.row("Earned", Format.shortNumber(coins))));
        return Ui.card(Element.EMPTY, rows);
    }
}
