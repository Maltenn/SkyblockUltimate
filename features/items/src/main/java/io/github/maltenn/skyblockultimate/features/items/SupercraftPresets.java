package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CraftPlanner.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "items.supercraft_presets")
public final class SupercraftPresets implements Feature, Tooltips.ShiftProvider {
    private static final String ID = "items.supercraft_presets";
    public static final Setting<String> TARGETS = Setting.text(ID + ".targets", "").main();
    public static final Setting<String> AMOUNTS = Setting.text(ID + ".amounts", "").main();
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> CLICK = Setting.toggle(ID + ".bazaar_click", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);
    public static final Setting<Long> HUD_ROWS = Setting.wholeNumber(ID + ".hud_rows", 6, 1, 12);
    public static final Setting<Long> DEPTH = Setting.wholeNumber(ID + ".depth", 2, 0, 3);
    public static final Setting<Boolean> COST = Setting.toggle(ID + ".cost", true);
    public static final Setting<Long> LORE_MINUTES = Setting.wholeNumber(ID + ".lore_minutes", 30, 0, 240);
    public static final Setting<Boolean> DONE_ALERT = Setting.toggle(ID + ".done_alert", true);
    public static final Setting<Boolean> REMEMBER = Setting.toggle(ID + ".remember", true);

    static final ValueKey<Long> COUNT = ValueKey.of("items.supercraft_targets", Long.class);
    static final ValueKey<Long> TARGETS_READY = ValueKey.of("items.supercraft_targets_ready", Long.class);
    static final ValueKey<Long> TARGETS_DONE = ValueKey.of("items.supercraft_targets_done", Long.class);
    static final ValueKey<String> NEXT_TARGET = ValueKey.of("items.supercraft_next_target", String.class);
    static final ValueKey<Long> MISSING_ITEMS = ValueKey.of("items.supercraft_missing_items", Long.class);
    static final ValueKey<Double> MISSING_COST = ValueKey.of("items.supercraft_missing_cost", Double.class);
    static final ValueKey<Long> LOCKED_TARGETS = ValueKey.of("items.supercraft_locked_targets", Long.class);
    static final ValueKey<Long> SAVED_RECIPES = ValueKey.of("items.supercraft_saved_recipes", Long.class);
    static final ValueKey<Long> CRAFTED_SESSION = ValueKey.of("items.supercraft_crafted_session", Long.class);
    static final ValueKey<CraftPlanCard> CARD = ValueKey.of(ID + "_card", CraftPlanCard.class);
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

    private Output<Long> targets;
    private Output<Long> targetsReady;
    private Output<Long> targetsDone;
    private Output<String> nextTarget;
    private Output<Long> missingItems;
    private Output<Double> missingCost;
    private Output<Long> lockedTargets;
    private Output<Long> savedRecipes;
    private Output<Long> craftedSession;
    private Output<CraftPlanCard> card;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Alerts alerts;
    private OneVoice voice;
    private Prices prices;
    private Triggers triggers;
    private InstantSource clock;
    private String profile;
    private CraftPlanBook book = new CraftPlanBook();
    private Map<Integer, SkyblockItem> inventory;
    private boolean sacksKnown;
    private Menu menu;
    private CraftPlanBook.Saved open;
    private List<CraftPlanUnlocks.Tier> tiers = List.of();
    private Element panel = Element.EMPTY;
    private Element toggle = Element.EMPTY;
    private Recipes recipes;
    private BazaarClick bazaar;
    private List<Target> previous = List.of();
    private PinList pins;
    private PinList amounts;
    private record Goal(String item, long amount) {}
    /** What this session of the profile already counted and announced, across warps. */
    private static final class Kept {
        private final Set<Goal> announced = new HashSet<>();
        private final Set<Goal> ready = new HashSet<>();
        private long crafted;
    }
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept = new Kept();
    private final Map<String, List<TooltipLine>> ids = new HashMap<>();
    private final Map<String, List<TooltipLine>> names = new HashMap<>();
    private final Map<List<String>, List<TooltipLine>> icons = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        prices = context.service(Prices.class);
        recipes = context.service(Recipes.class);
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
        card = new Output<>(context.own(values.publish(CARD)));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Craft plan").hiddenByDefault()
                .show(Show.WHEN_ACTIVE).activity(CARD).happening(r -> r.get(CARD).isPresent())
                .placement(Placement.below(Id.of("items.sack_contents"), 4))
                .content(r -> r.get(CARD).map(CraftPlanCard::draw).orElse(Element.EMPTY))
                .preview(CARD, CraftPlanCard.preview()).build()));
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents ->
                menu != null && menu.equals(contents.menu().orElse(null)) ? panel : Element.EMPTY,
                element -> element == toggle ? Optional.of(PanelPart.local(this::toggle))
                        : settings.get(CLICK) ? bazaar.part(element) : Optional.empty()));
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), CraftPlanPatterns.CRAFTED, this::crafted));
        pins = PinList.parse(settings.get(TARGETS));
        amounts = PinList.parse(settings.get(AMOUNTS));
        for (var setting : List.of(TARGETS, AMOUNTS, PANEL, TOOLTIP, HUD_ROWS, DEPTH, COST, LORE_MINUTES, DONE_ALERT, REMEMBER)) {
            settings.get(setting);
            context.own(settings.onChange(setting, ignored -> {
                if (setting == TARGETS) pins = PinList.parse(settings.get(TARGETS));
                if (setting == AMOUNTS) amounts = PinList.parse(settings.get(AMOUNTS));
                if (setting == REMEMBER && settings.get(REMEMBER) && profile != null) restore();
                refresh(false);
            }));
        }
        context.on(MenuChanged.class, e -> read(e.menu().orElse(null)));
        context.on(InventorySnapshot.class, e -> {
            // The first reading after joining is what you already had, not a change.
            boolean known = inventory != null;
            inventory = e.slots();
            stockChanged(known);
        });
        context.on(PricesUpdated.class, ignored -> {
            if (open != null || !pins.pins().isEmpty()) refresh(false);
        });
        context.own(values.observe(SackStock.STOCK, stock -> {
            boolean known = sacksKnown;
            sacksKnown = stock.isPresent();
            stockChanged(known && sacksKnown);
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) reset();
            refresh(false);
        });
        reset();
        sacksKnown = values.get(SackStock.STOCK).isPresent();
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        refresh(false);
        read(context.service(SkyblockState.class).menu().orElse(null));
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
    }

    private void identify(String id) {
        if (Objects.equals(id, profile)) return;
        if (profile != null) reset();
        profile = id;
        if (id != null) kept = KEPT.of(values, id);
        if (id != null && settings.get(REMEMBER)) restore();
        refresh(false);
    }

    // The profile may already have saved entries when its ID arrives or persistence is re-enabled.
    private void restore() {
        var pending = book;
        book = CraftPlanBook.decode(tracker::label);
        book.include(pending);
        save();
    }

    private void save() {
        if (profile != null && settings.get(REMEMBER)) book.encode().forEach(tracker::setLabel);
    }

    private void read(Menu next) {
        if (Objects.equals(menu, next)) return;
        boolean wasActive = menu != null;
        menu = null;
        open = null;
        tiers = List.of();
        if (next != null && SupercraftReading.matches(next, TextPattern::compiled)) {
            menu = next;
            SupercraftReading.read(next, prices::idForName, TextPattern::compiled).ifPresent(r -> {
                open = CraftPlanBook.capture(next, r, clock.millis());
                boolean changed = book.save(open);
                save();
                if (changed) triggers.fire(SAVED, Map.of("item", r.item(), "ingredients", r.ingredients().size(),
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
        if (wasActive || menu != null) refresh(false);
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

    /** A click in the open recipe: plan it once, or stop. */
    private void toggle() {
        if (open == null) return;
        var item = open.recipe().item();
        PinList.toggle(settings.get(TARGETS), item.id().map(ShoppingListBook::targetKey).orElse(""), item.name())
                .ifPresentOrElse(next -> settings.set(TARGETS, next.text()),
                        () -> alerts.urgent("No room for more than " + PinList.MOST + " plans", 2));
    }

    private void refresh(boolean stockChange) {
        book.catalogue(this::known);
        var planner = new CraftPlanner(book, stock(book, open, inventory, values.get(SackStock.STOCK).orElse(null),
                clock.millis(), settings.get(LORE_MINUTES)), prices::idForName, prices::bazaarBuy,
                prices.valuation(), settings.get(COST));
        var plan = planner.plan(pins, settings.get(DEPTH).intValue());
        var list = plan.targets();
        targets.set(list.stream().filter(Target::resolved).count());
        targetsReady.set(list.stream().filter(Target::ready).count());
        targetsDone.set(list.stream().filter(Target::done).count());
        list.stream().filter(t -> !t.ready() && !t.done()).findFirst().map(Target::name)
                .ifPresentOrElse(nextTarget::set, nextTarget::clear);
        missingItems.set(CraftPlanCard.units(plan.missing()));
        plan.cost().coins().ifPresentOrElse(missingCost::set, missingCost::clear);
        lockedTargets.set(list.stream().filter(t -> !t.locks().isEmpty()).count());
        savedRecipes.set((long) book.size());
        craftedSession.set(kept.crafted);
        if (list.isEmpty()) card.clear();
        else card.set(CraftPlanCard.hud(plan, settings.get(HUD_ROWS).intValue()));
        panel = toggle = Element.EMPTY;
        bazaar.clear();
        if (open != null && settings.get(PANEL)) {
            var recipe = open.recipe();
            String name = recipe.item().name();
            var target = list.stream().filter(t -> t.name().equals(name)).findFirst().orElse(null);
            String unlock = recipe.locked() ? book.unlock(name).map(CraftPlanUnlocks.Unlock::label).orElse("") : "";
            toggle = Ui.line(ShoppingListBook.lists(settings.get(TARGETS), recipe.item().id().orElse(name), name)
                    ? "Stop planning" : "Plan this recipe");
            panel = CraftPlanCard.panel(target, planner.presets(recipe, amounts), unlock, plan.errors(), bazaar, toggle);
        }
        tips(plan);
        transitions(list, stockChange);
        previous = list;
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
                if (settings.get(DONE_ALERT) && !voice.told(news)) {
                    alerts.line(t.name() + " target reached", 3);
                    voice.tell(news);
                }
            }
        }
    }

    private void tips(Plan plan) {
        ids.clear();
        names.clear();
        icons.clear();
        if (!settings.get(TOOLTIP) || plan.targets().isEmpty()) return;
        for (var m : plan.missing()) {
            var forTargets = plan.targets().stream().filter(t -> t.missing().stream()
                    .anyMatch(leaf -> leaf.item().key().equals(m.item().key()))).toList();
            String extra = forTargets.size() > 1 ? " · +" + (forTargets.size() - 1) : "";
            var line = List.of(new TooltipLine("Craft plan: " + m.units() + " more · " + forTargets.getFirst().name()
                    + extra, TooltipLine.YELLOW));
            m.item().id().ifPresent(id -> ids.put(id, line));
            names.put(m.item().name(), line);
        }
        for (var tier : tiers) {
            plan.targets().stream().filter(Target::resolved)
                    .filter(t -> tier.rewards().stream().anyMatch(u -> u.covers(t.name()))).findFirst()
                    .ifPresent(t -> icons.put(tier.lore(), List.of(new TooltipLine("Unlocks target " + t.name(), TooltipLine.AQUA))));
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
