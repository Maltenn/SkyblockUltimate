package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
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
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.stream.Stream;

/** What the Archfiend Dice cost and paid, per dice. Counts only; it never says to roll. */
@RegisterFeature(id = "everyday.dice_ledger")
public final class DiceLedger implements Feature {
    private static final String ID = "everyday.dice_ledger";
    private static final String LOW = "missing_in";
    private static final String COSTLY = "missing_out";

    /** One dice's figures, or both together. */
    record Sheet(long rolls, long sixes, long sevens, long in, long out, String about) {
        long net() { return in - out; }

        String netText() { return about + Format.shortNumber(net()); }
    }

    static final ValueKey<Long> LAST = ValueKey.of("dice.last", Long.class);
    static final ValueKey<Long> ROLLS = ValueKey.of("dice.rolls", Long.class);
    static final ValueKey<Long> SIXES = ValueKey.of("dice.sixes", Long.class);
    static final ValueKey<Long> SEVENS = ValueKey.of("dice.sevens", Long.class);
    static final ValueKey<Long> COINS_IN = ValueKey.of("dice.coins_in", Long.class);
    static final ValueKey<Long> COINS_OUT = ValueKey.of("dice.coins_out", Long.class);
    static final ValueKey<Long> NET = ValueKey.of("dice.net", Long.class);
    static final ValueKey<String> NET_TEXT = ValueKey.of("dice.net_text", String.class);
    static final ValueKey<Long> TOTAL_ROLLS = ValueKey.of("dice.total_rolls", Long.class);
    static final ValueKey<Long> TOTAL_NET = ValueKey.of("dice.total_net", Long.class);
    static final ValueKey<String> TOTAL_TEXT = ValueKey.of("dice.total_text", String.class);
    static final ValueKey<Sheet> NORMAL = ValueKey.of("dice.normal", Sheet.class);
    static final ValueKey<Sheet> HIGH = ValueKey.of("dice.high", Sheet.class);
    /** Rolls that one six pays for, with the last dice rolled. */
    static final ValueKey<Double> BREAK_EVEN = ValueKey.of("dice.break_even", Double.class);

    private static final DiceTier[] TIERS = DiceTier.values();
    /** The counter names of each dice. They are read once a second, so they are put together once. */
    private static final Map<DiceTier, String[]> COUNTERS = new EnumMap<>(DiceTier.class);

    static {
        for (DiceTier tier : TIERS) {
            COUNTERS.put(tier, Stream.of("rolls", "sixes", "sevens", "in", "out", LOW, COSTLY)
                    .map(name -> tier.key + "." + name).toArray(String[]::new));
        }
    }

    private final Map<DiceTier, DiceTier.Terms> terms = new EnumMap<>(DiceTier.class);
    private final Map<ValueKey<?>, ValuePublisher<?>> out = new HashMap<>();
    private Tracker tracker;
    private String profile = "";
    private Prices prices;
    private Triggers triggers;

    @Override
    public void activate(FeatureContext context) {
        tracker = context.service(Trackers.class).tracker(context.featureId());
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        for (ValueKey<?> key : List.of(LAST, ROLLS, SIXES, SEVENS, COINS_IN, COINS_OUT, NET, NET_TEXT,
                TOTAL_ROLLS, TOTAL_NET, TOTAL_TEXT, NORMAL, HIGH, BREAK_EVEN)) {
            out.put(key, context.own(values.publish(key)));
        }
        profile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // After a warp the id comes late: a roll made before it is this profile's.
            if (id.isEmpty()) return;
            if (!profile.isEmpty() && !profile.equals(id.get())) {
                set(LAST, null);
                set(BREAK_EVEN, null);
            }
            profile = id.get();
            publish();
        }));
        context.on(InventorySnapshot.class, this::read);
        context.own(context.service(ChatPatterns.class).on(context.featureId(), DicePatterns.ROLL, this::rolled));
        // A reset from the command has no event of its own.
        context.scheduler().every(20, this::publish);
        publish();
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Archfiend Dice")
                .placement(Placement.below(Id.of("everyday.frozen_treasure"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(LAST).content(DiceLedger::content)
                .preview(LAST, 3L).preview(ROLLS, 24L).preview(NET_TEXT, "-1M").preview(NET, -1_000_000L)
                .preview(NORMAL, new Sheet(24, 1, 0, 15_000_000, 16_000_000, ""))
                .preview(BREAK_EVEN, 21.2).preview(TOTAL_TEXT, "4.2M").build()));
    }

    private void read(InventorySnapshot inventory) {
        for (int slot = 0; slot < 36; slot++) {
            var item = inventory.slots().get(slot);
            if (item == null) continue;
            for (DiceTier tier : TIERS) {
                if (tier.id.equals(item.id())) terms.put(tier, tier.read(item));
            }
        }
    }

    private void rolled(TextMatch match) {
        DiceTier tier = match.group("high") == null ? DiceTier.NORMAL : DiceTier.HIGH;
        long number = match.number("number");
        var now = terms.getOrDefault(tier, tier.fallback);
        long paid = now.cost();
        long earned = 0;
        boolean unknown = false;
        add(tier, "rolls", 1);
        if (number >= 6) {
            add(tier, number == 6 ? "sixes" : "sevens", 1);
            // Both numbers take the dice.
            OptionalDouble dice = buy(tier.id);
            if (dice.isPresent()) paid += Math.round(dice.getAsDouble());
            else {
                add(tier, COSTLY, 1);
                unknown = true;
            }
        }
        if (number == 6) earned = now.payout();
        if (number == 7) {
            OptionalDouble dye = sell(DiceTier.DYE);
            if (dye.isPresent()) earned = Math.round(dye.getAsDouble());
            else {
                add(tier, LOW, 1);
                unknown = true;
            }
        }
        add(tier, "out", paid);
        if (earned > 0) add(tier, "in", earned);
        // Counts up on every roll, so two equal rolls in a row both wake the card.
        set(LAST, Math.round(tracker.total(DiceTier.NORMAL.key + ".rolls") + tracker.total(DiceTier.HIGH.key + ".rolls")));
        OptionalDouble dice = buy(tier.id);
        set(BREAK_EVEN, dice.isPresent() && now.payout() > dice.getAsDouble()
                ? (Double) ((now.payout() - dice.getAsDouble()) / now.cost()) : null);
        publish();
        triggers.fire(Id.of("dice.rolled"), Map.of("dice", tier.key, "number", number, "paid", paid,
                "earned", earned, "net", earned - paid, "unpriced", unknown));
    }

    private void add(DiceTier tier, String counter, long amount) {
        tracker.add(tier.key + "." + counter, amount);
    }

    private OptionalDouble buy(String id) {
        if (prices.valuation() == Valuation.NPC) return prices.worthOf(id);
        var bin = known(prices.lowestBin(id));
        return bin.isPresent() ? bin : known(prices.bazaarBuy(id));
    }

    /** What a sale leaves: the auction house takes a listing fee and one percent of a claim above 1M. */
    private OptionalDouble sell(String id) {
        if (prices.valuation() == Valuation.NPC) return prices.worthOf(id);
        var bin = known(prices.lowestBin(id));
        if (bin.isEmpty()) return bin;
        double price = bin.getAsDouble();
        double listing = price * (price < 10_000_000 ? 0.01 : price < 100_000_000 ? 0.02 : 0.025);
        double claim = Math.min(price * 0.01, Math.max(0, price - 1_000_000));
        return OptionalDouble.of(price - listing - claim);
    }

    private static OptionalDouble known(OptionalDouble price) {
        return price.orElse(0) > 0 ? price : OptionalDouble.empty();
    }

    private Sheet sheet(boolean session, DiceTier... tiers) {
        long[] sum = new long[7];
        for (DiceTier tier : tiers) {
            String[] names = COUNTERS.get(tier);
            for (int i = 0; i < names.length; i++) {
                String counter = names[i];
                sum[i] += Math.round(session ? tracker.session(counter) : tracker.total(counter));
            }
        }
        // A dye without a price leaves the result too low, a lost dice without one too high.
        String about = sum[5] > 0 && sum[6] > 0 ? "about " : sum[5] > 0 ? "at least " : sum[6] > 0 ? "at most " : "";
        return new Sheet(sum[0], sum[1], sum[2], sum[3], sum[4], about);
    }

    private void publish() {
        Sheet now = sheet(true, TIERS);
        Sheet ever = sheet(false, TIERS);
        Sheet normal = sheet(true, DiceTier.NORMAL);
        Sheet high = sheet(true, DiceTier.HIGH);
        boolean any = now.rolls() > 0;
        set(ROLLS, any ? now.rolls() : null);
        set(SIXES, any ? now.sixes() : null);
        set(SEVENS, any ? now.sevens() : null);
        set(COINS_IN, any ? now.in() : null);
        set(COINS_OUT, any ? now.out() : null);
        set(NET, any ? now.net() : null);
        set(NET_TEXT, any ? now.netText() : null);
        set(TOTAL_ROLLS, ever.rolls() > 0 ? ever.rolls() : null);
        set(TOTAL_NET, ever.rolls() > 0 ? ever.net() : null);
        set(TOTAL_TEXT, ever.rolls() > 0 ? ever.netText() : null);
        set(NORMAL, normal.rolls() > 0 ? normal : null);
        set(HIGH, high.rolls() > 0 ? high : null);
    }

    @SuppressWarnings("unchecked")
    private <T> void set(ValueKey<T> key, T value) {
        var publisher = (ValuePublisher<T>) out.get(key);
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    static Element content(ValueReader values) {
        // Only after a roll in this world: old numbers are in /sbu values, not on the screen.
        if (values.get(LAST).isEmpty() || values.get(ROLLS).isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        long net = values.get(NET).orElse(0L);
        Tone tone = net > 0 ? Tone.SUCCESS : net < 0 ? Tone.DANGER : Tone.NEUTRAL;
        values.get(NORMAL).ifPresent(sheet -> rows.add(Ui.row(DiceTier.NORMAL.title, line(sheet))));
        values.get(HIGH).ifPresent(sheet -> rows.add(Ui.row(DiceTier.HIGH.title, line(sheet))));
        values.get(BREAK_EVEN).ifPresent(n -> rows.add(Ui.row("A six pays for", Format.shortNumber(n) + " rolls")));
        values.get(TOTAL_TEXT).ifPresent(text -> rows.add(Ui.row("All time", coins(text))));
        return Ui.card(Ui.header("Archfiend Dice", Ui.value(coins(values.get(NET_TEXT).orElse("")), tone)), rows);
    }

    private static String coins(String amount) {
        return amount.isEmpty() ? "" : amount.replace('-', '−') + " coins";
    }

    private static String line(Sheet sheet) {
        return sheet.rolls() + (sheet.rolls() == 1 ? " roll" : " rolls")
                + (sheet.sixes() > 0 ? " · " + sheet.sixes() + (sheet.sixes() == 1 ? " six" : " sixes") : "")
                + (sheet.sevens() > 0 ? " · " + sheet.sevens() + (sheet.sevens() == 1 ? " seven" : " sevens") : "");
    }
}
