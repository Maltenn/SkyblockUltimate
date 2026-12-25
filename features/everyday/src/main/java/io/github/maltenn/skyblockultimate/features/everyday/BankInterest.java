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
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.PiggyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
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
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Matcher;

/** Coins that lie in the wrong place: in the purse when the bank pays, or in the purse when a death takes a tenth. */
@RegisterFeature(id = "everyday.bank")
public final class BankInterest implements Feature {
    private static final String ID = "everyday.bank";
    public static final Setting<Boolean> REMIND = Setting.toggle(ID + ".remind", true);
    public static final Setting<Long> MINUTES = Setting.wholeNumber(ID + ".minutes", 60, 5, 600);
    public static final Setting<Long> MIN_GAIN = Setting.wholeNumber(ID + ".min_gain", 10_000, 0, 1_000_000);
    public static final Setting<Boolean> DEATH = Setting.toggle(ID + ".death", true);
    public static final Setting<Long> MIN_LOSS = Setting.wholeNumber(ID + ".min_loss", 500_000, 10_000, 100_000_000);
    public static final Setting<Boolean> MENU_LINES = Setting.toggle(ID + ".menu_lines", true);

    static final ValueKey<Long> MINUTES_LEFT = ValueKey.of("bank.interest_minutes", Long.class);
    static final ValueKey<Long> PROJECTED = ValueKey.of("bank.interest_projected", Long.class);
    static final ValueKey<Long> DEPOSIT = ValueKey.of("bank.deposit", Long.class);
    static final ValueKey<Long> GAIN = ValueKey.of("bank.deposit_gain", Long.class);
    static final ValueKey<Long> LOSS = ValueKey.of("bank.death_loss", Long.class);
    /** Payout close and a deposit still helps: the only time the card comes up on its own. */
    static final ValueKey<Boolean> SOON = ValueKey.of("bank.deposit_soon", Boolean.class);

    /** Interest comes when a SkyBlock season begins: the countdowns of both recordings end there, to the second. */
    static final long PAYOUT_SECONDS = SkyblockCalendar.DAY_SECONDS * SkyblockCalendar.DAYS_PER_MONTH * 3;
    private static final int CARD_SECONDS = 600;
    private static final long DAY_MILLIS = 86_400_000L;
    /** Checks, one a second, until sidebar, tab list and armor of a new island are in. */
    private static final int SETTLE = 4;

    private static final class Buff {
        boolean on;
    }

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
    private Menu page;
    private Map<Integer, List<MenuLine>> notes = Map.of();
    private ValuePublisher<Long> minutes;
    private ValuePublisher<Long> projected;
    private ValuePublisher<Long> deposit;
    private ValuePublisher<Long> gain;
    private ValuePublisher<Long> loss;
    private ValuePublisher<Boolean> soon;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        sky = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        inventory = context.service(InventoryQuery.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        minutes = context.own(values.publish(MINUTES_LEFT));
        projected = context.own(values.publish(PROJECTED));
        deposit = context.own(values.publish(DEPOSIT));
        gain = context.own(values.publish(GAIN));
        loss = context.own(values.publish(LOSS));
        soon = context.own(values.publish(SOON));
        BUFF.open(context);
        profile = "";
        book = null;
        death = null;
        age = 0;
        closed();

        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::open);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::open)));
        context.on(TabWidgetChanged.class, change -> {
            if (book != null && (change.name().equals("Profile") || change.name().equals("Bank"))) readTab();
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
                .preview(SOON, true).preview(MINUTES_LEFT, 8L).preview(DEPOSIT, 6_000_000L)
                .preview(GAIN, 120_000L).preview(LOSS, 600_000L).build()));
    }

    /** Labels belong to a profile, so nothing is read or told before its id is known. */
    private void open(String id) {
        if (id.equals(profile)) return;
        profile = id;
        age = 0;
        book = new BankBook(tracker);
        death = new DeathCoins(values, sky, inventory, tracker);
        projected.clear();
        clearDeposit();
        loss.clear();
        readTab();
        sky.menu().ifPresent(this::menu);
    }

    private void readTab() {
        var tab = sky.tabList();
        Optional<String> line = tab.widget("Profile").flatMap(w -> w.value("Bank"));
        if (line.isEmpty()) line = tab.widget("Bank").map(TabWidget::headerValue);
        if (line.isPresent()) book.tab(line.get());
        else if (book.live()) book.forgetBalances();
    }

    /** Which payout period a moment is in. */
    static long payout(long epochSecond) {
        return Math.floorDiv(epochSecond - SkyblockCalendar.EPOCH_SECOND, PAYOUT_SECONDS);
    }

    static long secondsLeft(long epochSecond) {
        return PAYOUT_SECONDS - Math.floorMod(epochSecond - SkyblockCalendar.EPOCH_SECOND, PAYOUT_SECONDS);
    }

    private void check() {
        long now = clock.instant().getEpochSecond();
        long left = secondsLeft(now);
        minutes.set((left + 59) / 60);
        if (book == null) return;
        if (age < SETTLE) {
            age++;
            return;
        }
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        Long purse = values.get(SkyblockValues.PURSE).orElse(null);
        book.expire(now);
        if (book.missing()) readTab();
        double next = book.projected();
        if (next < 0) projected.clear();
        else projected.set(Math.round(next));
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
            return;
        }
        deposit.set((long) best.coins());
        gain.set((long) best.gain());
        boolean due = settings.get(REMIND) && left <= settings.get(MINUTES) * 60;
        soon.set(due && left <= CARD_SECONDS);
        if (!due || sky.menu().filter(menu -> menu.type().startsWith("bank")).isPresent()) return;
        String payout = Long.toString(payout(now));
        if (tracker.label("told").filter(payout::equals).isPresent()) return;
        tracker.setLabel("told", payout);
        String where = !book.coop ? "" : best.own() ? " in your personal account" : " in the co-op account";
        alerts.line("Interest in " + time((left + 59) / 60) + " · " + Format.shortNumber((long) best.coins()) + where
                + " adds " + (book.read == null ? "at least " : "") + Format.shortNumber((long) best.gain()), 6);
        triggers.fire(Id.of("bank.interest_soon"), Map.of("minutes", (left + 59) / 60, "deposit", (long) best.coins(),
                "gain", (long) best.gain(), "personal", best.own()));
    }

    private void death(long purse, String island) {
        Boolean cookie = death.cookie();
        Buff buff = BUFF.of(values);
        boolean ended = buff.on && Boolean.FALSE.equals(cookie);
        if (cookie != null) buff.on = cookie;
        long lost = death.loss(purse);
        long limit = settings.get(MIN_LOSS);
        if (lost < limit) loss.clear();
        else loss.set(lost);
        // Banked or spent: the next large purse is news again. Changing armor or pet is not.
        if (purse / 10 < limit / 2 && tracker.label("risk").isPresent()) tracker.removeLabel("risk");
        if (lost < limit || !settings.get(DEATH)) return;
        long now = clock.millis();
        if (!ended) {
            long told = tracker.label("risk_told").flatMap(SavedNumbers::whole).orElse(Long.MIN_VALUE / 2);
            if (DeathCoins.calm(island) || tracker.label("risk").isPresent()
                    || told <= now && now - told < DAY_MILLIS) return;
        }
        tracker.setLabel("risk", "1");
        tracker.setLabel("risk_told", Long.toString(now));
        alerts.line((ended ? "Cookie Buff ended · a" : "A") + " death costs up to " + Format.shortNumber(lost)
                + " of your purse", 6);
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
            double days = cost / more * PAYOUT_SECONDS / 86_400;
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
        var rows = new ArrayList<Element>();
        Long left = r.get(MINUTES_LEFT).orElse(null);
        Long more = r.get(GAIN).orElse(null);
        Long next = r.get(PROJECTED).orElse(null);
        if (left != null && more != null) {
            rows.add(Ui.itemRow(CoinTracker.COIN_ICON, "Interest in " + time(left), "+" + Format.shortNumber(more)
                    + " for " + Format.shortNumber(r.get(DEPOSIT).orElse(0L)), Tone.SUCCESS));
        }
        if (left != null && next != null) {
            rows.add(more == null ? Ui.itemRow(CoinTracker.COIN_ICON, "Interest in " + time(left), Format.shortNumber(next),
                    Tone.NEUTRAL) : Ui.row("Next payout", Format.shortNumber(next)));
        }
        r.get(LOSS).ifPresent(n -> rows.add(Ui.row("Lost on death", Format.shortNumber(n), Tone.WARNING)));
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Element.EMPTY, rows);
    }
}
