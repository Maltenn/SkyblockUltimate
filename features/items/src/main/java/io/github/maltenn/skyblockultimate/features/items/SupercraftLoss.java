package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Press;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.SupercraftReading.Reading;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Asks for a second click on Supercraft when selling the materials would pay far more than the result. */
@RegisterFeature(id = "items.supercraft_loss")
public final class SupercraftLoss implements Feature, ItemGuard.Guard, Tooltips.ShiftProvider {
    public static final Setting<Long> MIN_LOSS = Setting.wholeNumber("items.supercraft_loss.min_loss",
            2_000_000, 0, Long.MAX_VALUE).main();
    public static final Setting<Long> MIN_PERCENT = Setting.wholeNumber("items.supercraft_loss.min_percent", 20, 0, 100);
    public static final Setting<String> ALLOW = Setting.text("items.supercraft_loss.allow", "");
    public static final Id STOPPED = Id.of("items.supercraft_loss_stopped");
    private static final int DEPTH = 4;

    record Verdict(double materials, double result) {
        double loss() { return materials - result; }
    }

    private Settings settings;
    private Prices prices;
    private Values values;
    private BazaarTax tax;
    private Recipes recipes;
    private SkyblockState state;
    private Triggers triggers;
    private Menu menu;
    private Reading reading;
    /** For the amount the button shows, null when nothing is wrong with it. */
    private Verdict shown;
    /** The coins of the click that was just stopped. A Shift click may lose more than the button says. */
    private double stopped;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        values = context.service(Values.class);
        tax = context.service(BazaarTax.class);
        recipes = context.service(Recipes.class);
        state = context.service(SkyblockState.class);
        triggers = context.service(Triggers.class);
        for (var setting : List.of(MIN_LOSS, MIN_PERCENT, ALLOW, ShoppingList.ITEMS, SupercraftPresets.TARGETS)) {
            context.own(settings.onChange(setting, ignored -> check()));
        }
        context.own(values.observe(BazaarTax.PERCENT, ignored -> check()));
        context.own(values.observe(AuctionFees.CLAIM_PERCENT, ignored -> check()));
        context.on(PricesUpdated.class, ignored -> check());
        context.on(MenuChanged.class, event -> read(event.menu().orElse(null)));
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this));
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
        read(state.menu().orElse(null));
    }

    private void read(Menu next) {
        menu = next != null && SupercraftReading.matches(next, TextPattern::compiled) ? next : null;
        reading = menu == null ? null
                : SupercraftReading.read(menu, prices::idForName, TextPattern::compiled).orElse(null);
        check();
    }

    private void check() {
        shown = reading == null ? null : verdict(crafts()).orElse(null);
    }

    /** What one click makes. The button says how many items, and one craft when it says nothing. */
    private long crafts() {
        return Math.max(1, Math.ceilDiv(reading.setAmount().orElse(1), reading.perCraft()));
    }

    /** What the materials at hand allow, for a shift click that asks for as many as possible. */
    private long most() {
        return Math.max(crafts(), reading.ingredients().stream().mapToLong(i -> i.have().orElse(0) / i.perCraft())
                .min().orElse(0));
    }

    /** Empty when the craft is fine, cannot happen, is wanted, or cannot be judged. */
    private Optional<Verdict> verdict(long crafts) {
        if (reading.locked() || prices.valuation() == Valuation.NPC || reading.itemId().isEmpty()) return Optional.empty();
        var parts = new LinkedHashMap<String, Long>();
        for (var part : reading.ingredients()) {
            if (part.have().isPresent() && part.have().getAsLong() / part.perCraft() < crafts) return Optional.empty();
            part.id().ifPresent(id -> parts.merge(id, part.perCraft(), Long::sum));
        }
        long tax = this.tax.points();
        String key = reading.itemId().get();
        double result = CraftValue.best(prices, tax, AuctionFees.claimRate(values), key, (double) crafts * reading.perCraft());
        double materials = CraftValue.materials(prices, tax, parts, crafts);
        double loss = materials - result;
        if (result <= 0 || loss <= 0 || loss < settings.get(MIN_LOSS) || loss * 100 < materials * settings.get(MIN_PERCENT)
                || allowed(key) || wanted(key)) return Optional.empty();
        return Optional.of(new Verdict(materials, result));
    }

    private boolean allowed(String key) {
        String text = settings.get(ALLOW).toLowerCase(Locale.ROOT);
        if (text.isBlank()) return false;
        if (ItemLocks.parse(text).contains(key.toLowerCase(Locale.ROOT))) return true;
        for (String entry : text.split(",")) if (entry.strip().equalsIgnoreCase(reading.item())) return true;
        return false;
    }

    /** A goal of the player's own lists, or something crafted on the way to one. */
    private boolean wanted(String key) {
        String items = settings.get(ShoppingList.ITEMS), plans = settings.get(SupercraftPresets.TARGETS);
        if (items.isBlank() && plans.isBlank()) return false;
        Set<String> known = new HashSet<>();
        List<String> step = ShoppingListBook.resolve(items, plans, prices, recipes).goals().stream()
                .map(ShoppingListBook.Goal::key).toList();
        for (int depth = 0; depth <= DEPTH && !step.isEmpty(); depth++) {
            var next = new ArrayList<String>();
            for (String goal : step) {
                if (goal.equalsIgnoreCase(key)) return true;
                if (known.add(goal)) recipes.producing(goal).forEach(r -> r.inputs().forEach(i -> next.add(i.key())));
            }
            step = next;
        }
        return false;
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        return reason(item, action, ItemGuard.NO_SLOT, Press.LEFT);
    }

    /** A right click only sets the amount, so it always goes through. */
    @Override
    public Optional<String> reason(SkyblockItem item, Action action, int slot, Press press) {
        if (action != Action.MENU || press == Press.RIGHT || reading == null
                || !item.name().equals(menu.item(SupercraftReading.BUTTON_SLOT).orElseThrow().name())) return Optional.empty();
        return verdict(press == Press.SHIFT ? most() : crafts()).map(v -> {
            stopped = v.loss();
            return "selling the materials pays " + Format.coins(stopped) + " coins more";
        });
    }

    @Override
    public Runnable blocked(List<SkyblockItem> items, Action action) {
        triggers.fire(STOPPED, Map.of("item", reading.item(), "loss", stopped));
        return () -> { };
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem item, boolean shift) {
        return List.of();
    }

    @Override
    public List<TooltipLine> iconLines(List<String> lore, boolean shift) {
        if (shown == null || !lore.equals(menu.item(SupercraftReading.BUTTON_SLOT).orElseThrow().lore())) return List.of();
        var lines = new ArrayList<TooltipLine>();
        lines.add(new TooltipLine("Loses " + Format.coins(shown.loss()) + " \u00b7 click twice to craft", TooltipLine.RED));
        if (shift) {
            lines.add(new TooltipLine("Materials sell now for " + Format.coins(shown.materials()), TooltipLine.GRAY));
            lines.add(new TooltipLine("Result sells for " + Format.coins(shown.result()) + " at best", TooltipLine.GRAY));
        }
        return lines;
    }
}
