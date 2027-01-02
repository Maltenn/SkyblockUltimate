package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CraftPlanner.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The crafting side of the shopping list: the recipes this profile has opened, what is still locked, the amounts the player
 * wants checked, and the values and triggers of what was the craft plan, which widgets and rules of players use. Those follow
 * the one list and count every step down to its materials, whatever buying would cost.
 */
final class CraftSteps implements Tooltips.ShiftProvider {
    /** Where the opened recipes are stored, from the time when this was a feature of its own. */
    static final Id RECIPES = Id.of("items.supercraft_presets");

    static final ValueKey<Long> COUNT = ValueKey.of("items.supercraft_targets", Long.class);
    static final ValueKey<Long> TARGETS_READY = ValueKey.of("items.supercraft_targets_ready", Long.class);
    static final ValueKey<Long> TARGETS_DONE = ValueKey.of("items.supercraft_targets_done", Long.class);
    static final ValueKey<String> NEXT_TARGET = ValueKey.of("items.supercraft_next_target", String.class);
    static final ValueKey<Long> MISSING_ITEMS = ValueKey.of("items.supercraft_missing_items", Long.class);
    static final ValueKey<Double> MISSING_COST = ValueKey.of("items.supercraft_missing_cost", Double.class);
    static final ValueKey<Long> LOCKED_TARGETS = ValueKey.of("items.supercraft_locked_targets", Long.class);
    static final ValueKey<Long> SAVED_RECIPES = ValueKey.of("items.supercraft_saved_recipes", Long.class);
    static final ValueKey<Long> CRAFTED_SESSION = ValueKey.of("items.supercraft_crafted_session", Long.class);
    private static final Id SAVED = Id.of("items.supercraft_recipe_saved");
    private static final Id READY = Id.of("items.supercraft_plan_ready");
    private static final Id DONE = Id.of("items.supercraft_target_done");
    private static final Id CRAFTED = Id.of("items.supercraft_crafted");

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T last;

        Output(ValuePublisher<T> publisher) {
            this.publisher = publisher;
        }

        void set(T value) {
            if (Objects.equals(last, value)) return;
            last = value;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }

        void clear() {
            set(null);
        }
    }

    private final Output<Long> targets, targetsReady, targetsDone, missingItems, lockedTargets, savedRecipes, craftedSession;
    private final Output<String> nextTarget;
    private final Output<Double> missingCost;
    private final Settings settings;
    private final Values values;
    private final Tracker tracker;
    private final Alerts alerts;
    private final OneVoice voice;
    private final Prices prices;
    private final Triggers triggers;
    private final InstantSource clock;
    private final Recipes recipes;
    private final Recipes known;
    private final BazaarClick bazaar;
    /** The player's list, empty while the profile is not known. */
    private final Supplier<String> list;
    /** Runs when a recipe or collection was read, which changes what is known to be at hand. */
    private final Runnable onRead;
    private String profile;
    private CraftPlanBook book = new CraftPlanBook();
    /** What the book's locks were last compared with; null until the profile's saved progress is there. */
    private PlayerProgress progress;
    /** The opened recipes by item key, made again after each reading. */
    private Map<String, List<Recipe>> own;
    private Map<Integer, SkyblockItem> inventory;
    private boolean sacksKnown;
    private Menu menu;
    private CraftPlanBook.Saved open;
    private List<CraftPlanUnlocks.Tier> tiers = List.of();
    private ShoppingListPanel.Extras extras = ShoppingListPanel.Extras.NONE;
    private List<Target> previous = List.of();
    private PinList pins = PinList.parse("");
    private record Goal(String item, long amount) {}
    /** What this session of the profile already counted and announced, across warps. */
    private static final class Kept {
        private final Set<Goal> announced = new HashSet<>();
        private final Set<Goal> ready = new HashSet<>();
        private long crafted;
        private CraftPlanBook observations = new CraftPlanBook();
    }
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept = new Kept();
    /** Lines on what the list still needs, by item id and by name. */
    private final Map<String, List<TooltipLine>> ids = new HashMap<>();
    private final Map<String, List<TooltipLine>> names = new HashMap<>();
    private final Map<List<String>, List<TooltipLine>> icons = new HashMap<>();

    CraftSteps(FeatureContext context, Supplier<String> list, Runnable onRead) {
        this.list = list;
        this.onRead = onRead;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(RECIPES);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        prices = context.service(Prices.class);
        recipes = context.service(Recipes.class);
        known = new OpenedRecipes(recipes, this::opened);
        bazaar = new BazaarClick(prices);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        targets = new Output<>(context.own(values.publish(COUNT)));
        targetsReady = new Output<>(context.own(values.publish(TARGETS_READY)));
        targetsDone = new Output<>(context.own(values.publish(TARGETS_DONE)));
        nextTarget = new Output<>(context.own(values.publish(NEXT_TARGET)));
        missingItems = new Output<>(context.own(values.publish(MISSING_ITEMS)));
        missingCost = new Output<>(context.own(values.publish(MISSING_COST)));
        lockedTargets = new Output<>(context.own(values.publish(LOCKED_TARGETS)));
        savedRecipes = new Output<>(context.own(values.publish(SAVED_RECIPES)));
        craftedSession = new Output<>(context.own(values.publish(CRAFTED_SESSION)));
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), CraftPlanPatterns.CRAFTED, this::crafted));
        for (var setting : List.of(ShoppingList.AMOUNTS, ShoppingList.TOOLTIP, ShoppingList.DEPTH, ShoppingList.COST,
                ShoppingList.LORE_MINUTES, ShoppingList.REMEMBER)) {
            context.own(settings.onChange(setting, ignored -> {
                if (setting == ShoppingList.REMEMBER && settings.get(ShoppingList.REMEMBER) && profile != null) restore();
                refresh(false);
            }));
        }
        context.on(MenuChanged.class, e -> read(e.menu().orElse(null)));
        context.on(InventorySnapshot.class, e -> {
            // The first reading after joining is what you already had, not a change.
            boolean before = inventory != null;
            inventory = e.slots();
            stockChanged(before);
        });
        context.on(PricesUpdated.class, ignored -> {
            if (open != null || !pins.pins().isEmpty()) refresh(false);
        });
        context.own(values.observe(SackStock.STOCK, stock -> {
            boolean before = sacksKnown;
            sacksKnown = stock.isPresent();
            stockChanged(before && sacksKnown);
        }));
        ProgressReading.READING.join(context);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.own(values.observe(PlayerProgress.VALUE, now -> progressed(now.orElse(null))));
        context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) reset();
            refresh(false);
        });
        sacksKnown = values.get(SackStock.STOCK).isPresent();
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        refresh(false);
        read(context.service(SkyblockState.class).menu().orElse(null));
    }

    CraftPlanBook book() {
        return book;
    }

    /** The recipe that is open in the game, with the counts it shows; or null. */
    CraftPlanBook.Saved open() {
        return open;
    }

    /** The catalogue, with the recipes the player has opened where it has none. */
    Recipes recipes() {
        return known;
    }

    /** What stands beside the open recipe besides what to buy for it. The same object until something changed. */
    ShoppingListPanel.Extras extras() {
        return extras;
    }

    BazaarClick bazaar() {
        return bazaar;
    }

    private List<Recipe> opened(String key) {
        if (own == null) {
            own = new HashMap<>();
            for (var recipe : book.seen()) {
                if (recipe.materials().isEmpty()) continue;
                String made = key(recipe.item());
                own.put(made, List.of(new Recipe("opened_" + made, RecipeKind.CRAFTING, recipe.materials().stream()
                        .map(m -> new RecipeStack(key(m.item()), m.perCraft(), 0)).toList(),
                        List.of(new RecipeStack(made, recipe.output(), 0)), recipe.coins(),
                        Optional.empty(), Optional.empty(), Optional.empty())));
            }
        }
        return own.getOrDefault(key, List.of());
    }

    private static String key(CraftPlanBook.Item item) {
        return item.id().orElseGet(() -> ShoppingListBook.keyOf(item.name()));
    }

    private void reset() {
        profile = null;
        menu = null;
        open = null;
        tiers = List.of();
        inventory = null;
        previous = List.of();
        kept = new Kept();
        book = new CraftPlanBook();
        progress = null;
        own = null;
    }

    /** A collection or Slayer level read now opens what an older page called locked. */
    private void progressed(PlayerProgress now) {
        var before = progress;
        progress = now;
        if (profile == null || before == null || now == null || !book.reached(before, now)) return;
        save();
        refresh(false);
        onRead.run();
    }

    private void identify(String id) {
        if (Objects.equals(id, profile)) return;
        if (profile != null) reset();
        profile = id;
        if (id != null) kept = KEPT.of(values, id);
        if (id != null && settings.get(ShoppingList.REMEMBER)) restore();
        progress = id == null ? null : values.get(PlayerProgress.VALUE).orElse(null);
        refresh(false);
    }

    // The profile may already have saved entries when its ID arrives or persistence is re-enabled.
    private void restore() {
        var pending = book;
        book = CraftPlanBook.decode(tracker::label);
        book.include(pending);
        own = null;
        save();
    }

    static CraftPlanBook observations(Values values) {
        return values.get(SkyblockValues.PROFILE_ID).map(id -> KEPT.of(values, id)).orElseGet(() -> KEPT.of(values)).observations;
    }

    /** With the list off, keep recipe observations in session memory only. */
    static void observePage(Menu menu, Values values, Prices prices, Trackers trackers, InstantSource clock) {
        if (values.get(SAVED_RECIPES).isPresent() || !SupercraftReading.matches(menu, TextPattern::compiled)) return;
        values.get(SkyblockValues.PROFILE_ID).ifPresent(id -> capture(menu, prices, clock).ifPresent(page -> {
            var kept = KEPT.of(values, id);
            var next = kept.observations.size() == 0
                    ? CraftPlanBook.decode(trackers.tracker(RECIPES)::label) : kept.observations.observations();
            if (next.save(page) || kept.observations.size() == 0) kept.observations = next;
        }));
    }

    private static Optional<CraftPlanBook.Saved> capture(Menu menu, Prices prices, InstantSource clock) {
        return SupercraftReading.read(menu, prices::idForName, TextPattern::compiled)
                .map(reading -> CraftPlanBook.capture(menu, reading, clock.millis()));
    }

    private void save() {
        kept.observations = book.observations();
        if (profile != null && settings.get(ShoppingList.REMEMBER)) book.encode().forEach(tracker::setLabel);
    }

    private void read(Menu next) {
        if (Objects.equals(menu, next)) return;
        boolean wasActive = menu != null;
        menu = null;
        open = null;
        tiers = List.of();
        if (next != null && SupercraftReading.matches(next, TextPattern::compiled)) {
            menu = next;
            capture(next, prices, clock).ifPresent(page -> {
                open = page;
                boolean changed = book.save(open);
                save();
                var r = page.recipe();
                if (changed) triggers.fire(SAVED, Map.of("item", r.item().name(), "ingredients", r.materials().size(),
                        "locked", r.locked()));
            });
        } else if (next != null && next.type().equals("collection")) {
            menu = next;
            tiers = CraftPlanUnlocks.tiers(next);
            if (!tiers.isEmpty()) {
                book.replace(next.titleDetail().orElseThrow(), tiers.stream().flatMap(t -> t.rewards().stream()).toList());
                save();
            }
        }
        if (!wasActive && menu == null) return;
        own = null;
        refresh(false);
        onRead.run();
    }

    private void crafted(TextMatch match) {
        long amount;
        try {
            amount = match.group("amount") == null ? 1 : match.number("amount");
        } catch (NumberFormatException invalid) {
            return;
        }
        String item = match.group("item").strip();
        kept.crafted = add(kept.crafted, amount);
        craftedSession.set(kept.crafted);
        triggers.fire(CRAFTED, Map.of("item", item, "amount", amount,
                "target", previous.stream().anyMatch(t -> t.name().equalsIgnoreCase(item))));
    }

    private void stockChanged(boolean change) {
        if (open != null || !pins.pins().isEmpty()) refresh(change);
    }

    private Optional<CraftPlanBook.Recipe> known(String id) {
        return CraftPlanBook.known(recipes, key -> ShoppingListBook.name(prices, key), id);
    }

    /** @param stockChange the player got or used something, so a target that is met now is news */
    void refresh(boolean stockChange) {
        pins = PinList.parse(ShoppingListBook.encode(list.get()), ShoppingListBook.MOST);
        book.catalogue(this::known);
        var planner = new CraftPlanner(book, stock(book, open, inventory, values.get(SackStock.STOCK).orElse(null),
                clock.millis(), settings.get(ShoppingList.LORE_MINUTES)), prices::idForName, prices::bazaarBuy,
                prices.valuation(), settings.get(ShoppingList.COST));
        // The list counts the target itself as a step.
        var plan = planner.plan(pins, Math.min(5, settings.get(ShoppingList.DEPTH).intValue() - 1));
        var all = plan.targets();
        targets.set(all.stream().filter(Target::resolved).count());
        targetsReady.set(all.stream().filter(Target::ready).count());
        targetsDone.set(all.stream().filter(Target::done).count());
        all.stream().filter(t -> !t.ready() && !t.done()).findFirst().map(Target::name)
                .ifPresentOrElse(nextTarget::set, nextTarget::clear);
        missingItems.set(plan.missing().stream().map(Missing::units).reduce(0L, CraftPlanner::add));
        plan.cost().coins().ifPresentOrElse(missingCost::set, missingCost::clear);
        lockedTargets.set(all.stream().filter(t -> !t.locks().isEmpty()).count());
        savedRecipes.set((long) book.size());
        craftedSession.set(kept.crafted);
        extras(planner);
        unlocks(all);
        transitions(all, stockChange);
        previous = all;
    }

    private void extras(CraftPlanner planner) {
        var unlock = new ArrayList<Element>();
        var amounts = new ArrayList<Element>();
        if (open != null) {
            var recipe = open.recipe();
            if (recipe.locked()) {
                book.unlock(recipe.item().name()).map(CraftPlanUnlocks.Unlock::label)
                        .ifPresent(label -> unlock.add(Ui.line("Locked · " + label)));
            }
            var checked = planner.presets(recipe, PinList.parse(settings.get(ShoppingList.AMOUNTS)));
            for (var amount : checked.rows()) {
                boolean blocked = recipe.locked() && amount.ready();
                amounts.add(Ui.row("×" + amount.crafts(), blocked ? "Locked" : amount.status(),
                        amount.ready() && !blocked ? Tone.SUCCESS : Tone.NEUTRAL));
            }
            int unread = checked.errors();
            if (unread > 0) amounts.add(Ui.hint(unread + (unread == 1 ? " amount" : " amounts") + " not read"));
        }
        extras = new ShoppingListPanel.Extras(unlock, amounts, settings.get(ShoppingList.COST),
                settings.get(ShoppingList.CLICK) ? bazaar : null);
    }

    private void transitions(List<Target> list, boolean stockChange) {
        for (var t : list) {
            var old = previous.stream().filter(p -> p.name().equals(t.name()) && p.goal() == t.goal()).findFirst();
            var goal = new Goal(t.name(), t.goal());
            // Right after a warp the stock is unknown. Only a sure reading ends "ready".
            if (t.resolved() && !t.ready() && !t.weakest().uncertain()) kept.ready.remove(goal);
            if (t.ready() && old.filter(Target::ready).isEmpty() && kept.ready.add(goal)) {
                triggers.fire(READY, Map.of("item", t.name(), "crafts", t.crafts()));
            }
            if (stockChange && t.done() && old.filter(p -> p.crafts() > 0).isPresent()
                    && kept.announced.add(goal)) {
                triggers.fire(DONE, Map.of("item", t.name(), "goal", t.goal()));
                String news = OneVoice.crafted(t.name());
                if (settings.get(ShoppingList.LINE) && !voice.told(news)) {
                    alerts.line(t.name() + " done", 3);
                    voice.tell(news);
                }
            }
        }
    }

    /** Which items the list still needs, on the items themselves. */
    void needs(ShoppingListPlan plan) {
        ids.clear();
        names.clear();
        if (plan == null || !settings.get(ShoppingList.TOOLTIP)) return;
        for (var leaf : plan.leaves()) {
            var uses = plan.targets().stream().filter(t -> t.plan().rawMissing().containsKey(leaf.key())).toList();
            String first = uses.isEmpty() || uses.getFirst().goal().key().equals(leaf.key()) ? "" : " · " + uses.getFirst().name();
            var line = List.of(new TooltipLine("Shopping list: " + ShoppingListCard.count(leaf.units()) + " more" + first
                    + (uses.size() > 1 ? " · +" + (uses.size() - 1) : ""), TooltipLine.YELLOW));
            ids.put(leaf.key(), line);
            names.put(leaf.name(), line);
        }
    }

    private void unlocks(List<Target> all) {
        icons.clear();
        if (!settings.get(ShoppingList.TOOLTIP)) return;
        for (var tier : tiers) {
            all.stream().filter(Target::resolved)
                    .filter(t -> tier.rewards().stream().anyMatch(u -> u.covers(t.name()))).findFirst()
                    .ifPresent(t -> icons.put(tier.lore(), List.of(new TooltipLine("Unlocks " + t.name() + " on your shopping list", TooltipLine.AQUA))));
        }
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem stack, boolean shiftDown) {
        return ids.getOrDefault(stack.id(), names.getOrDefault(stack.name(), List.of()));
    }

    @Override
    public List<TooltipLine> iconLines(List<String> lore, boolean shiftDown) {
        return icons.getOrDefault(lore, List.of());
    }
}
