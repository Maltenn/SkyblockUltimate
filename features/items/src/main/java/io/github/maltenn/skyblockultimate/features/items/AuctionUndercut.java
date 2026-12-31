package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@RegisterFeature(id = "items.ah_undercut")
public final class AuctionUndercut implements Feature, ItemGuard.Guard {
    private static final String ID = "items.ah_undercut";
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> SIGN = Setting.toggle(ID + ".sign", true);
    public static final Setting<Boolean> FEES = Setting.toggle(ID + ".fees", true);
    public static final Setting<String> UNDERCUT = Setting.choice(ID + ".undercut", "round", "round", "one_coin");
    public static final Setting<Long> OUTLIER_PERCENT = Setting.wholeNumber(ID + ".outlier_percent", 25, 5, 90);

    /** Ask before a BIN goes up below this share of the market. 0 never asks. */
    public static final Setting<Long> ASK_PERCENT = Setting.wholeNumber(ID + ".ask_percent", 50, 0, 90);

    public static final ValueKey<Long> PRICE = ValueKey.of(ID + "_price", Long.class);
    public static final ValueKey<Long> LOWEST_BIN = ValueKey.of(ID + "_lowest_bin", Long.class);
    public static final ValueKey<Long> NET = ValueKey.of(ID + "_net", Long.class);
    public static final ValueKey<Long> GEMS = ValueKey.of(ID + "_gems", Long.class);
    public static final ValueKey<String> FLAG = ValueKey.of(ID + "_flag", String.class);

    private enum Listing { BIN, AUCTION }

    private Settings settings;
    private Prices prices;
    private Values values;
    private BazaarTax tax;
    private ItemUpgrades upgrades;
    private InstantSource clock;
    private ValuePublisher<Long> price;
    private ValuePublisher<Long> lowest;
    private ValuePublisher<Long> net;
    private ValuePublisher<Long> gems;
    private ValuePublisher<String> flag;
    private Suggestion suggestion;
    /** The kind of listing being made, also for an item without a price to undercut. */
    private Listing listing;
    private long timeFee;
    /** The item in the Create BIN Auction menu, from the panel, and that menu as it is now, for the guard. */
    private SkyblockItem listed;
    private Menu shown;
    private Instant expires;
    private boolean logged;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        tax = context.service(BazaarTax.class);
        upgrades = ItemValue.upgrades(context);
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        price = context.own(values.publish(PRICE));
        lowest = context.own(values.publish(LOWEST_BIN));
        net = context.own(values.publish(NET));
        gems = context.own(values.publish(GEMS));
        flag = context.own(values.publish(FLAG));
        clear();
        forget();
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        context.own(context.service(SignSuggestions.class).add(context.featureId(), this::suggest));
        context.own(context.service(TextInputs.class).add(context.featureId(), this::typed));
        context.own(context.service(ModCommands.class).add(context.featureId(), "fee", new ModCommands.Command() {
            @Override public String run(String input) { return ListingFees.command(input, claim()); }
            @Override public List<String> suggest(String typed) {
                return List.of("12.5m", "12.5m auction", "keep 10m", "500k 14d", "12.5m auction 6h", "keep 10m 2d");
            }
        }));
        context.on(GameContextChanged.class, ignored -> {
            clear();
            forget();
        });
        context.on(MenuChanged.class, change -> {
            // MenuState also posts identical repaints. The panel cache skips them, so keep its values.
            if (!change.reset() && change.menu().isPresent() && change.menu().equals(change.previous())) return;
            shown = change.menu().filter(menu -> menu.type().equals("create_bin_auction")).orElse(null);
            if (shown == null) listed = null;
            if (change.menu().isPresent() || change.reset()) {
                clear();
            } else {
                clearValues();
                if (listing != null && expires == null) {
                    expires = clock.instant().plusSeconds(30);
                }
            }
        });
    }

    private void clearValues() {
        price.clear();
        lowest.clear();
        net.clear();
        gems.clear();
        flag.clear();
    }

    private void clear() {
        clearValues();
        suggestion = null;
        listing = null;
        timeFee = 0;
        expires = null;
    }

    private void forget() {
        listed = null;
        shown = null;
    }

    /** One more click for a BIN far below or far above the market. A click before the first panel is let through. */
    @Override
    public Optional<String> reason(SkyblockItem icon, ItemGuard.Action action) {
        long percent = settings.get(ASK_PERCENT);
        if (action != ItemGuard.Action.MENU || percent == 0 || listed == null || !ListingGuard.button(icon.name())) {
            return Optional.empty();
        }
        var ask = ListingGuard.asked(icon.lore(), Optional.ofNullable(shown));
        if (ask.isEmpty()) return Optional.empty();
        return ListingGuard.reason(listed, ask.getAsLong(), prices, ItemValue.estimate(listed, prices, upgrades),
                percent, clock.instant());
    }

    private double claim() {
        return AuctionFees.claimRate(values);
    }

    private void expire() {
        if (expires != null && !clock.instant().isBefore(expires)) {
            clear();
        }
    }

    /** What is left of the price in the sign. Smaller numbers may be a duration, "5m" is the calculator's. */
    private Optional<TextInputs.Hint> typed(TextInputs.Input input) {
        if (input.kind() != TextInputs.Kind.SIGN || input.line() != 0) return Optional.empty();
        expire();
        String text = input.text().strip().replace(",", "");
        if (listing == null || !settings.get(FEES) || !text.matches("[0-9]{4,11}")) return Optional.empty();
        long price = Long.parseLong(text);
        if (price < 1000 || price > ListingFees.MAX) return Optional.empty();
        boolean bin = listing == Listing.BIN;
        long best = bin ? ListingFees.best(price, claim()) : price;
        double proceeds = ListingFees.keep(price, bin, claim()) - timeFee;
        String label = "You keep " + amount(proceeds) + " · fee to list "
                + amount(ListingFees.listing(price, bin) + timeFee);
        return Optional.of(best == price ? new TextInputs.Hint(label,
                proceeds < 0 ? Tone.WARNING : Tone.SUCCESS, Optional.empty())
                : new TextInputs.Hint("You keep more at " + ListingFees.exact(best), Tone.WARNING, Optional.empty()));
    }

    // A compact 4.9M would hide even a change of several thousand coins.
    private String amount(double coins) {
        return timeFee == 0 ? Format.coins(coins) : ListingFees.exact(Math.round(coins));
    }

    private Optional<Suggestion> suggest(List<String> lines) {
        expire();
        if (suggestion == null || !settings.get(SIGN)) {
            return Optional.empty();
        }
        if (!logged && !lines.isEmpty()) {
            logged = true;
            System.getLogger(ID).log(System.Logger.Level.DEBUG, "Auction sign lines: {0}", lines);
        }
        return Optional.of(suggestion);
    }

    private GemRemoval removal(SkyblockItem item) {
        GemRemoval removal = GemRemoval.quote(item, prices, tax);
        if (removal.net() > 0) gems.set(removal.net());
        else gems.clear();
        return removal;
    }

    private static void gemRows(List<Element> rows, GemRemoval removal) {
        if (removal.net() < 100_000) return;
        rows.add(Ui.row("Gems to take out", Format.coins(removal.net()) + (removal.partial() ? "+" : ""), Tone.SUCCESS));
        rows.add(Ui.hint(removal.names() + " · Gemstone Grinder, Dwarven Mines (87.5 199 -115.5)"));
    }

    private Element panel(MenuContents contents) {
        String type = contents.menu().map(menu -> menu.type()).orElse("");
        boolean bin = type.equals("create_bin_auction");
        if (!bin && !type.equals("create_auction")) {
            if (contents.menu().isPresent()) {
                clear();
            }
            return Element.EMPTY;
        }
        if (contents.items().size() != 1 || contents.items().getFirst().id().isBlank()) {
            clear();
            listed = null;
            return Element.EMPTY;
        }
        SkyblockItem item = contents.items().getFirst();
        var time = contents.menu().flatMap(ListingTime::read);
        timeFee = time.map(ListingTime::coins).orElse(0L);
        listed = bin ? item : null;
        int level = item.pet().map(AuctionUndercut::level).orElse(1);
        String step = "+" + (level < 200 ? 100 : 200);
        String trained = prices.exactKey(item) + step;
        // Nobody sells one like it with this skin: then the price without a skin is the nearest.
        if (prices.lowestBin(trained).isEmpty()) trained = prices.priceKey(item) + step;
        boolean known = level >= 100 && prices.lowestBin(trained).isPresent();
        var like = ListingPrice.of(item, prices, upgrades);
        String key = known ? trained : like.key();
        // The lowest BIN of a pet is one of level 1, far below what a trained one brings.
        boolean anyLevel = level > 1 && !known;
        var unit = prices.lowestBin(key);
        var q = ListingQuote.quote(unit, known ? unit : like.ask(), prices.averageBin(key, 3), prices.npcSell(item.id()),
                item.count(), bin, item.rarity().orElse(null) == Rarity.COMMON,
                settings.get(UNDERCUT), settings.get(OUTLIER_PERCENT), timeFee, claim());
        String label = bin ? "List for" : "Start at";
        listing = bin ? Listing.BIN : Listing.AUCTION;
        if (q.price() == 0) {
            clearValues();
            suggestion = null;
            var bazaar = prices.bazaarSell(key);
            boolean product = unit.isEmpty() && bazaar.isPresent();
            flag.set(product ? "bazaar_item" : "no_data");
            if (unit.isPresent()) {
                lowest.set(Math.round(q.lowest()));
            }
            String hint = product ? "Sells on Bazaar for " + Format.coins(bazaar.getAsDouble() * item.count())
                    : "No BIN to undercut";
            GemRemoval removal = removal(item);
            if (!settings.get(PANEL)) return Element.EMPTY;
            List<Element> rows = new ArrayList<>();
            rows.add(Ui.hint(hint));
            gemRows(rows, removal);
            return Ui.card(Ui.header(label), rows);
        }
        price.set(q.price());
        lowest.set(Math.round(q.lowest()));
        net.set(q.net());
        flag.set(q.flag());
        GemRemoval removal = removal(item);
        String display = q.step() ? ListingFees.exact(q.price()) : Format.coins(q.price());
        suggestion = anyLevel ? null : new Suggestion(Long.toString(q.price()), label + " " + display);
        expires = null;
        if (!settings.get(PANEL)) {
            return Element.EMPTY;
        }
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Lowest BIN", Format.coins(q.lowest())));
        ListingPrice.words(key).ifPresent(words -> rows.add(Ui.hint("Cheapest one " + words)));
        FairPrice.ageNote(prices, clock.instant()).ifPresent(note -> rows.add(Ui.hint(note)));
        boolean warning = q.flag().equals("low_outlier") || q.flag().equals("above_usual");
        if (q.usual() > 0) rows.add(Ui.row("Usual", Format.coins(q.usual()),
                warning ? Tone.WARNING : Tone.NEUTRAL));
        if (settings.get(FEES)) {
            rows.add(Ui.row("You keep", amount(q.net()), q.net() < 0 ? Tone.WARNING : Tone.SUCCESS));
            rows.add(Ui.row("Fee to list", amount(q.fee())));
            if (time.isPresent()) {
                rows.add(Ui.row(ListingTime.label(time.get().hours()), ListingFees.exact(timeFee)));
                time.get().comparison(q.price()).ifPresent(hint -> rows.add(Ui.hint(hint)));
            } else {
                rows.add(Ui.hint("Duration fee not included"));
            }
            ListingFees.later(q.price(), claim()).ifPresent(hint -> rows.add(Ui.hint(hint)));
        }
        if (q.step()) {
            rows.add(Ui.hint("Lower fee here, you keep more"));
        }
        switch (q.flag()) {
            case "low_outlier" -> rows.add(Ui.hint("Lowest is far below usual"));
            case "above_usual" -> rows.add(Ui.hint("No one is selling cheaper than usual"));
            case "npc_cap" -> rows.add(Ui.hint("Capped at 5x NPC for Common items"));
            default -> { }
        }
        if (!q.flag().equals("npc_cap")) {
            switch (like.basis()) {
                case UPGRADES -> rows.add(Ui.hint("Priced by what its upgrades are worth"));
                case BUILD -> rows.add(Ui.hint("Any higher, building one is cheaper"));
                case LOWEST -> { }
            }
        }
        if (ItemValue.partial(item, prices, upgrades)) rows.add(Ui.hint("Some upgrades have no price"));
        if (anyLevel) rows.add(Ui.hint("Lowest BIN is for any level, yours is level " + level));
        gemRows(rows, removal);
        if (settings.get(SIGN) && !anyLevel) {
            rows.add(Ui.hint("Tab in the price sign fills it in"));
        }
        return Ui.card(Ui.header(item.id(), label, anyLevel ? Element.EMPTY : Ui.value(display)), rows);
    }

    private static int level(PetInfo pet) {
        if (!Double.isFinite(pet.exp()) || pet.exp() <= 0) return 1;
        return new PetLeveling(pet.type(), pet.tier()).levelAt(pet.exp()).level();
    }
}
