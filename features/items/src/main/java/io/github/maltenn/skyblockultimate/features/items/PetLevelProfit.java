package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.PetSkills;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

@RegisterFeature(id = "items.pet_leveling")
public final class PetLevelProfit implements Feature {
    private static final String ID = "items.pet_leveling";
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", false);
    public static final Setting<Boolean> PICKS = Setting.toggle(ID + ".picks", true).more().onlyIf(PANEL);
    public static final Setting<Boolean> FANN = Setting.toggle(ID + ".fann", true);
    public static final Setting<Boolean> FANN_COMPARE = Setting.toggle(ID + ".fann_compare", true).more().onlyIf(FANN);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 4, 1, 12).onlyIf(PANEL);
    public static final Setting<Boolean> MAXED_CHAT = Setting.toggle(ID + ".maxed_chat", true);
    public static final Setting<Boolean> MAXED_TITLE = Setting.toggle(ID + ".maxed_title", false);
    public static final Setting<Boolean> LEVELS = Setting.toggle(ID + ".levels", false);
    public static final Setting<Long> LEVELS_FROM = Setting.wholeNumber(ID + ".levels_from", 80, 2, 199).onlyIf(LEVELS);

    public static final ValueKey<Long> ACTIVE_GAIN = ValueKey.of(ID + "_active_gain", Long.class);
    public static final ValueKey<Double> ACTIVE_PER_XP = ValueKey.of(ID + "_active_per_xp", Double.class);
    public static final ValueKey<Long> ACTIVE_XP_LEFT = ValueKey.of(ID + "_active_xp_left", Long.class);
    public static final ValueKey<String> BEST = ValueKey.of(ID + "_best", String.class);
    public static final ValueKey<Double> BEST_PER_XP = ValueKey.of(ID + "_best_per_xp", Double.class);
    public static final ValueKey<Long> FANN_XP = ValueKey.of("items.fann_xp", Long.class);
    public static final ValueKey<Long> FANN_LEVEL = ValueKey.of("items.fann_level", Long.class);
    public static final ValueKey<Double> FANN_COINS_PER_XP = ValueKey.of("items.fann_coins_per_xp", Double.class);
    public static final ValueKey<Double> FANN_XP_PER_BIT = ValueKey.of("items.fann_xp_per_bit", Double.class);
    public static final ValueKey<Long> FANN_NET = ValueKey.of("items.fann_net", Long.class);
    private static final ValueKey<String> NAME = ValueKey.of("pet.name", String.class);
    private static final ValueKey<String> TIER = ValueKey.of("pet.rarity", String.class);
    private static final ValueKey<Long> LEVEL = ValueKey.of("pet.level", Long.class);
    private static final ValueKey<Long> RATE = ValueKey.of("pet.xp_per_hour", Long.class);
    private static final ValueKey<Double> PERCENT = ValueKey.of("pet.xp_percent", Double.class);

    /** Seconds a level line stays, and how long a gain waits to share it with the next one. */
    private static final int LINE_SECONDS = 3;

    private static final PetPicks CANDIDATES = PetPicks.load();

    private Settings settings;
    private Prices prices;
    private Values values;
    private Alerts alerts;
    private OneVoice voice;
    private Triggers triggers;
    private InstantSource clock;
    private Tracker tracker;
    private ValuePublisher<Long> gain;
    private ValuePublisher<Double> perXp;
    private ValuePublisher<Long> left;
    private ValuePublisher<String> best;
    private ValuePublisher<Double> bestRate;
    private PetSeen seen = new PetSeen();
    /** Null while the profile id is unknown, as for a moment after each warp. */
    private String profile;
    private final Map<String, Instant> notices = new HashMap<>();
    private record Gain(String text, Instant until) {}
    /** Level gains still on screen by pet type, the latest one last. */
    private final Map<String, Gain> gains = new LinkedHashMap<>();
    private List<Row> picks = List.of();
    private boolean activeFresh;
    private FannPanel fann;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        gain = context.own(values.publish(ACTIVE_GAIN));
        perXp = context.own(values.publish(ACTIVE_PER_XP));
        left = context.own(values.publish(ACTIVE_XP_LEFT));
        best = context.own(values.publish(BEST));
        bestRate = context.own(values.publish(BEST_PER_XP));
        fann = new FannPanel(context);
        profile(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        activeFresh = true;
        refresh();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> profile(id.orElse(null))));
        for (var key : List.of(NAME, TIER, LEVEL, RATE, PERCENT)) {
            context.own(values.observe(key.id(), ignored -> {
                activeFresh = true;
                cache.clear();
                refreshActive();
            }));
        }
        context.on(PricesUpdated.class, ignored -> {
            cache.clear();
            refresh();
        });
        context.own(settings.onChange(PetXp.SHIFT_ONLY, ignored -> cache.clear()));
        context.own(values.observe(AuctionFees.CLAIM_PERCENT, ignored -> cache.clear()));
        context.on(InventorySnapshot.class, snapshot -> remember(snapshot.slots().values()));
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this::tooltip));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), PetLevelingPatterns.UP,
                match -> levelUp(match.group("pet"), Integer.parseInt(match.group("level")))));
    }

    private void profile(String id) {
        // After a warp the pets come before the id: they are this profile's, and nothing sends them again.
        boolean late = profile == null && id != null;
        var early = late ? seen : new PetSeen();
        profile = id;
        cache.clear();
        // Trackers retain the previous profile while the new ID is still unknown.
        seen = new PetSeen();
        if (id != null) seen.load(tracker.label("seen").orElse(""), tracker.label("mixed").orElse(""));
        if (seen.merge(early)) saveSeen();
        if (!late) {
            notices.clear();
            gains.clear();
            activeFresh = false;
        }
        refreshActive();
    }

    private void saveSeen() {
        tracker.setLabel("seen", seen.save());
        tracker.setLabel("mixed", seen.saveMixed());
    }

    private void remember(Collection<SkyblockItem> items) {
        boolean changed = false;
        for (var item : items) {
            if (item.pet().isPresent()) changed |= seen.remember(item.pet().orElseThrow());
        }
        if (changed && profile != null) saveSeen();
    }

    /** The 200-level dragons are called "Golden Dragon Egg" until they hatch, with the same pet type. */
    private static String typeOf(String name) {
        String type = PetSkills.typeOf(name);
        return type.endsWith("_DRAGON_EGG") ? type.substring(0, type.length() - "_EGG".length()) : type;
    }

    private PetLevelQuote full(String type, Rarity tier) {
        return PetLevelQuote.step(type, tier, 1, new PetLeveling(type, tier).cap(), prices, AuctionFees.claimRate(values));
    }

    private void refreshActive() {
        String name = values.get(NAME).orElse("");
        var tier = values.get(TIER).flatMap(Rarity::parse);
        if (!activeFresh || name.isBlank() || tier.isEmpty()) {
            gain.clear();
            perXp.clear();
            left.clear();
            return;
        }
        String type = typeOf(name);
        var quote = full(type, tier.get());
        quote.gain().ifPresentOrElse(gain::set, gain::clear);
        quote.coinsPerXp().ifPresentOrElse(perXp::set, perXp::clear);
        var curve = new PetLeveling(type, tier.get());
        long level = values.get(LEVEL).orElse(0L);
        double percent = values.get(PERCENT).orElse(-1.0);
        if (level >= 1 && level <= curve.cap() && percent >= 0 && percent <= 100) {
            left.set(Math.round(quote.xp() - curve.totalFor((int) level) - percent / 100 * curve.cost((int) level)));
        } else left.clear();
    }

    private void refresh() {
        refreshActive();
        picks = CANDIDATES.picks().stream().map(p -> new Row(p.type(), p.tier(), 0,
                        full(p.type(), p.tier())))
                .filter(row -> row.priced() && row.rate() > 0).sorted(Row.ORDER).toList();
        if (picks.isEmpty()) {
            best.clear();
            bestRate.clear();
        } else {
            best.set(picks.getFirst().name());
            bestRate.set(picks.getFirst().rate());
        }
    }

    private static String amount(double value) {
        // Round halfway coin amounts up at the displayed precision (42.65M -> 42.7M).
        return Format.shortNumber(Math.nextUp(Math.abs(value)));
    }

    private static String signed(long value) {
        return (value < 0 ? "−" : "+") + amount(value);
    }

    private static String profit(PetLevelQuote q) {
        return (q.rough() ? "~" : "") + signed(q.gain().orElseThrow()) + " · "
                + PetLevelQuote.perXp(q.coinsPerXp().orElseThrow());
    }

    private record Row(String type, Rarity tier, double exp, PetLevelQuote quote) {
        static final Comparator<Row> ORDER = Comparator.comparingDouble(Row::rate)
                .thenComparingDouble(Row::exp).reversed();

        boolean priced() {
            return quote.coinsPerXp().isPresent();
        }

        double rate() {
            return quote.coinsPerXp().orElseThrow();
        }

        String name() {
            return java.util.Arrays.stream(type.toLowerCase(Locale.ROOT).split("_"))
                    .filter(word -> !word.isEmpty()).map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                    .collect(Collectors.joining(" ")) + " " + tier.name().charAt(0);
        }

        Element render() {
            return Ui.row(name(), profit(quote) + "/XP", rate() < 0 ? Tone.DANGER : Tone.SUCCESS);
        }
    }

    private Element panel(MenuContents contents) {
        var training = fann.panel(contents);
        if (training != Element.EMPTY) return training;
        if (!contents.menu().map(Menu::type).orElse("").equals("pets")) return Element.EMPTY;
        remember(contents.items());
        refresh();
        if (!settings.get(PANEL)) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        long limit = settings.get(ROWS);
        // Prorating gain by remaining XP and dividing by that XP cancels the remaining fraction.
        var own = contents.items().stream().flatMap(item -> item.pet().stream()).filter(PetLevelProfit::valid)
                .map(p -> new Row(p.type(), p.tier(), p.exp(), full(p.type(), p.tier())))
                .filter(row -> row.priced() && row.exp() < row.quote().xp()).sorted(Row.ORDER).limit(limit).toList();
        own.stream().map(Row::render).forEach(rows::add);
        // Level the one you have first: the same pet at the same rate stands above.
        var listed = own.stream().map(Row::name).collect(Collectors.toSet());
        var buy = picks.stream().filter(row -> !listed.contains(row.name())).limit(limit).toList();
        if (settings.get(PICKS) && !buy.isEmpty()) {
            rows.add(Ui.header("Pets worth buying"));
            buy.stream().map(Row::render).forEach(rows::add);
        }
        if (rows.isEmpty()) return Element.EMPTY;
        return Ui.card(Ui.header("Pet leveling"), rows);
    }

    private static boolean valid(PetInfo pet) {
        return Double.isFinite(pet.exp()) && pet.exp() >= 0;
    }

    private record Cached(double exp, Optional<Instant> updated, List<TooltipLine> lines) {}
    private final Map<String, Cached> cache = new HashMap<>();

    private List<TooltipLine> tooltip(SkyblockItem item, boolean shift) {
        if (!settings.get(TOOLTIP) || item.pet().filter(PetLevelProfit::valid).isEmpty()) return List.of();
        if (prices.valuation() == Valuation.NPC) return List.of();
        PetInfo pet = item.pet().orElseThrow();
        String key = prices.priceKey(item) + (shift ? ":shift" : "");
        var last = cache.get(key);
        var updated = prices.lowestBinUpdated();
        if (last == null || last.exp() != pet.exp() || !last.updated().equals(updated)) {
            last = new Cached(pet.exp(), updated, lines(pet, shift).stream().map(TooltipLine::asDetail).toList());
            cache.put(key, last);
        }
        return last.lines();
    }

    private List<TooltipLine> lines(PetInfo pet, boolean shift) {
        var curve = new PetLeveling(pet.type(), pet.tier());
        var first = PetLevelQuote.step(pet.type(), pet.tier(), 1, 100, prices, AuctionFees.claimRate(values));
        if (first.net().isEmpty() && curve.cap() == 100) {
            // Keep the compact Shift-only XP view clean for pets with no market data at all.
            if (!shift || first.buy().isEmpty() && settings.get(PetXp.SHIFT_ONLY)) return List.of();
            return List.of(new TooltipLine("No level 100 price yet", TooltipLine.GRAY));
        }
        if (first.net().isEmpty() && !shift) return List.of();
        var lines = new ArrayList<TooltipLine>();
        step(lines, first, shift);
        var progress = curve.levelAt(pet.exp());
        boolean max = progress.level() == curve.cap();
        var last = first;
        if (curve.cap() == 200 && (shift || max)) {
            last = PetLevelQuote.step(pet.type(), pet.tier(), 100, 200, prices, AuctionFees.claimRate(values));
            if (shift) step(lines, last, true);
        }
        if (max) {
            if (last.net().isPresent()) lines.add(new TooltipLine("Sells for ~" + amount(last.net().getAsLong())
                    + " after fees at level " + curve.cap(), TooltipLine.GOLD));
        } else {
            String text = Format.shortNumber(progress.xpToMax()) + " XP to level " + curve.cap();
            long rate = values.get(RATE).orElse(0L);
            if (activeFresh && rate > 0 && values.get(LEVEL).orElse(0L) == progress.level()
                    && typeOf(values.get(NAME).orElse("")).equals(pet.type())
                    && values.get(TIER).orElse(pet.tier().name()).equals(pet.tier().name())) {
                long seconds = (long) Math.ceil(progress.xpToMax() * 3600 / rate);
                text += " · " + SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
            }
            lines.add(new TooltipLine(text, TooltipLine.GRAY));
        }
        return List.copyOf(lines);
    }

    private static void step(List<TooltipLine> lines, PetLevelQuote q, boolean shift) {
        if (q.net().isEmpty()) {
            if (shift) lines.add(new TooltipLine("No level " + q.toLevel() + " price yet", TooltipLine.GRAY));
            return;
        }
        if (q.gain().isPresent()) {
            lines.add(new TooltipLine("Level " + q.fromLevel() + " → " + q.toLevel() + ": " + profit(q)
                    + " coins/XP", q.gain().getAsLong() < 0 ? TooltipLine.RED : TooltipLine.GREEN));
        }
        if (shift) lines.add(new TooltipLine("Buy " + price(q.buy()) + " · Sell " + detail(q.sale())
                + " (lowest " + price(q.lowest()) + ", usual 1d " + price(q.median()) + ") · fees "
                + amount(Math.round(q.sale()) - q.net().orElseThrow()), TooltipLine.GRAY));
    }

    private static String price(OptionalDouble price) {
        return price.isPresent() ? detail(price.getAsDouble()) : "unknown";
    }

    private static String detail(double value) {
        String text = amount(value);
        int unit = text.length() - 1;
        return Character.isLetter(text.charAt(unit)) && !text.contains(".")
                ? text.substring(0, unit) + ".0" + text.charAt(unit) : text;
    }

    private void levelUp(String name, int level) {
        String type = typeOf(name);
        boolean active = activeFresh && name.equalsIgnoreCase(values.get(NAME).orElse(""));
        var tier = active ? values.get(TIER).flatMap(Rarity::parse).or(() -> seen.tier(type)) : seen.tier(type);
        // Cap depends only on type. Never use the fallback tier for pricing.
        int cap = new PetLeveling(type, tier.orElse(Rarity.COMMON)).cap();
        if (level < cap) {
            gained(name, type, level, active);
            return;
        }
        gains.remove(type);
        if (!active && tier.isEmpty() || level != cap) return;
        Instant now = clock.instant();
        Instant previous = notices.get(type);
        if (previous != null && now.isBefore(previous.plusSeconds(60))) return;
        notices.put(type, now);
        var quote = tier.map(t -> full(type, t));
        long net = quote.map(q -> q.net().orElse(0)).orElse(0L);
        long delta = quote.map(q -> q.gain().orElse(0)).orElse(0L);
        triggers.fire(Id.of("items.pet_maxed"), Map.of("pet", name, "type", type, "tier",
                tier.map(Rarity::name).orElse(""), "level", level, "net", net, "gain", delta));
        if (settings.get(MAXED_CHAT) && net > 0) {
            String extra = quote.orElseThrow().gain().isPresent() ? ", " + signed(delta) + " over level 1" : "";
            alerts.chat(name + " maxed: sells for ~" + amount(net) + " after fees" + extra);
            voice.tell(OneVoice.PET_MAXED);
        }
        if (settings.get(MAXED_TITLE)) {
            alerts.notice("minecraft:bone", name + " maxed", 2);
            voice.tell(OneVoice.PET_MAXED);
        }
    }

    /** One small line for a level below the maximum. Gains close together share it. */
    private void gained(String name, String type, int level, boolean active) {
        if (!settings.get(LEVELS) || level < settings.get(LEVELS_FROM)) return;
        Instant now = clock.instant();
        gains.values().removeIf(gain -> !now.isBefore(gain.until()));
        gains.remove(type);
        gains.put(type, new Gain(name + " " + level, now.plusSeconds(LINE_SECONDS)));
        String text = gains.values().stream().map(Gain::text).collect(Collectors.joining(" · "));
        // What is left fits only beside a single pet.
        alerts.asked(gains.size() == 1 ? text + toMax(type, level, active) : text, LINE_SECONDS);
    }

    /** XP to the maximum, with the time for the active pet; empty while the rarity is not certain. */
    private String toMax(String type, int level, boolean active) {
        var activeTier = active ? values.get(TIER).flatMap(Rarity::parse) : Optional.<Rarity>empty();
        var tier = activeTier.or(() -> seen.onlyTier(type));
        if (tier.isEmpty()) return "";
        var curve = new PetLeveling(type, tier.get());
        long xp = curve.totalFor(curve.cap()) - curve.totalFor(level);
        String text = " · " + Format.shortNumber(xp) + " XP to level " + curve.cap();
        long rate = active ? values.get(RATE).orElse(0L) : 0;
        return rate <= 0 ? text : text + " · "
                + SkyblockCalendar.countdown(Duration.ofSeconds((long) Math.ceil(xp * 3600.0 / rate)));
    }
}
