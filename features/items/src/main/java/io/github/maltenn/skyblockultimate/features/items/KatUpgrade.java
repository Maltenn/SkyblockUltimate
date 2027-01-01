package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.SessionCard;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeMap;

/** What raising a pet's rarity at Kat costs, takes and is worth. */
@RegisterFeature(id = "items.kat_upgrade")
public final class KatUpgrade implements Feature {
    private static final String ID = "items.kat_upgrade";
    public static final Setting<Boolean> DONE = Setting.toggle(ID + ".done", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(ID + ".tooltip", true);
    public static final Setting<Boolean> SCORE = Setting.toggle(ID + ".score", true);
    public static final Setting<String> SCORE_TIME = Setting.choice(ID + ".score_time", "day", "hour", "day", "any");
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> PETS_PANEL = Setting.toggle(ID + ".pets_panel", false);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 6, 1, 12);

    /** Turning a page closes the menu for a moment. A longer gap is a new visit. */
    private static final Duration SAME_VISIT = Duration.ofSeconds(2);

    /** Finished pets already told about, until the player is back at Kat. */
    private static final Kept<Set<String>> TOLD = new Kept<>(HashSet::new);

    /** The best copy of every pet, from the pages of the Pets menu. */
    private static final Kept<PetScore> SCORES = new Kept<>(PetScore::new);

    /** The pet that waits at Kat. */
    static final ValueKey<String> WAITING = ValueKey.of("items.kat_waiting", String.class);
    /** True while the last pet was collected and her menu was not opened since: no text says that she took one. */
    static final ValueKey<Boolean> FREE = ValueKey.of("items.kat_free", Boolean.class);
    static final ValueKey<Long> PLAN_COINS = ValueKey.of("items.kat_plan_coins", Long.class);
    static final ValueKey<Long> PLAN_PETS = ValueKey.of("items.kat_plan_pets", Long.class);
    static final ValueKey<Long> MISSING = ValueKey.of("items.kat_score_missing", Long.class);
    private ValuePublisher<Long> planCoins;
    private ValuePublisher<Long> planPets;
    private ValuePublisher<Long> missing;
    private static final String SAVED = "kat";
    /** After two weeks it is no news any more. */
    private static final long FORGET = 14 * 86_400;

    private Trackers trackers;
    private Tracker tracker;
    private Tracker trackerForList;
    private ValuePublisher<String> waiting;
    private ValuePublisher<Boolean> free;
    private Recipes recipes;
    private Prices prices;
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private long version;
    private KatTable table;
    private List<SkyblockItem> carried = List.of();
    /** Pets with a next step on every page of the Pets menu seen in this visit. */
    private final Map<String, List<SkyblockItem>> pages = new TreeMap<>();
    private Instant closed = Instant.MIN;
    private Menu read;
    private List<SkyblockItem> here = List.of();
    private MenuItem icon;
    private PetScorePlan route;
    private Map<String, PetScore.Copy> planned;
    private CraftAccess.Inputs access;
    private long plannedVersion;
    private Valuation valuation;
    private int target;
    private List<MenuLine> iconLines = List.of();

    private MenuPanels panels;
    private final Map<Element, PanelPart> parts = new IdentityHashMap<>();
    private List<SkyblockItem> collection = List.of();
    private record Inputs(List<SkyblockItem> pets, long version, Valuation valuation, double claim,
                          Optional<SackStock> sacks, long rows, boolean enabled, String list) {}
    private Inputs inputs;
    private Element card;
    private boolean full;

    private record Cached(SkyblockItem item, Instant until, List<TooltipLine> lines) {}
    private Cached last;

    @Override
    public void activate(FeatureContext context) {
        recipes = context.service(Recipes.class);
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        panels = context.service(MenuPanels.class);
        full = false;
        parts.clear();
        table = null;
        last = null;
        collection = List.of();
        carried = List.of();
        pages.clear();
        read = null;
        icon = null;
        context.on(InventorySnapshot.class, snapshot -> carried = upgradable(snapshot.slots().values()));
        TOLD.open(context);
        SCORES.open(context);
        var session = SessionCard.of(context);
        trackerForList = UpgradeList.tracker(context);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(context.featureId());
        ProgressReading.READING.join(context);
        waiting = context.own(values.publish(WAITING));
        free = context.own(values.publish(FREE));
        planCoins = context.own(values.publish(PLAN_COINS));
        planPets = context.own(values.publish(PLAN_PETS));
        missing = context.own(values.publish(MISSING));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            publish();
            pages.clear();
            read = null;
            resetPlan();
        }));
        context.own(values.observe(PlayerProgress.VALUE, ignored -> resetPlan()));
        context.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> resetPlan()));
        context.on(PricesUpdated.class, ignored -> resetPlan());
        context.own(values.observe(ExpShare.TAMING, ignored -> resetPlan()));
        // A manual removal and re-entry can leave identical text but no longer belong to Kat.
        context.own(settings.onChange(ShoppingList.ITEMS, ignored -> {
            inputs = null;
            full = false;
        }));
        context.own(settings.onChange(SCORE_TIME, ignored -> resetPlan()));
        context.own(settings.onChange(SCORE, ignored -> resetPlan()));
        resetPlan();
        publish();
        var alerts = context.service(Alerts.class);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), PetItemPatterns.DONE, call -> {
            String pet = call.group("pet");
            remember("done\t" + pet);
            // She says it herself in chat. After a fight that line is long gone, so then it is told once more.
            if (settings.get(DONE) && TOLD.of(values).add(pet)) session.unlessCarried(context.scheduler(),
                    SessionCard.KAT, () -> alerts.hold("done/" + pet, "Kat is done: " + pet, false));
        }));
        context.own(chat.on(context.featureId(), PetItemPatterns.COLLECTED, answer -> {
            TOLD.of(values).remove(answer.group("pet"));
            alerts.settled("done/" + answer.group("pet"));
            remember("free\t");
        }));
        context.on(MenuChanged.class, change -> {
            if (route != null) refreshPlan(SCORES.of(values));
            // The next pet goes in through her menu, and it may be one of the same kind.
            if (change.menu().filter(menu -> menu.type().equals("pet_sitter")).isPresent()) {
                TOLD.of(values).clear();
                alerts.settled("done");
                remember(null);
            }
            if (change.menu().isEmpty()) closed = clock.instant();
            else if (!change.menu().get().type().equals("pets")
                    || change.previous().isEmpty() && closed.plus(SAME_VISIT).isBefore(clock.instant())) {
                pages.clear();
                read = null;
            }
        });
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(),
                (item, shift) -> settings.get(TOOLTIP) ? tooltip(item) : List.of()));
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) ->
                menu.type().equals("pets") && item.name().equals(PetScore.ICON) && settings.get(SCORE)
                        ? score(item) : List.of()));
        context.own(panels.add(context.featureId(), this::panel, element -> Optional.ofNullable(parts.get(element))));
    }

    /** What is known of her: {@code done} and a pet, {@code free} after it was collected, or nothing. */
    private void remember(String state) {
        if (state == null) tracker.removeLabel(SAVED);
        else tracker.setLabel(SAVED, clock.instant().getEpochSecond() + "\t" + state);
        publish();
    }

    private void publish() {
        String[] saved = tracker.label(SAVED).orElse("").split("\t", 3);
        boolean known = saved.length == 3 && SavedNumbers.whole(saved[0])
                .filter(at -> clock.instant().getEpochSecond() - at < FORGET).isPresent();
        if (known && saved[1].equals("done")) waiting.set(saved[2]);
        else waiting.clear();
        if (known && saved[1].equals("free")) free.set(true);
        else free.clear();
    }

    private static List<SkyblockItem> upgradable(Collection<SkyblockItem> items) {
        List<SkyblockItem> found = List.of();
        for (var item : items) {
            if (!hasNextStep(item)) continue;
            if (found.isEmpty()) found = new ArrayList<>();
            found.add(item);
        }
        return found;
    }

    /** Hypixel says on the pet whether Kat takes it. The table alone would offer steps that are gone. */
    static boolean hasNextStep(SkyblockItem item) {
        if (item.pet().isEmpty()) return false;
        for (String line : item.lore()) {
            // A word first: a matcher for every line of 36 pets costs too much.
            if (line.contains("Kat") && PetItemPatterns.KAT.compiled().matcher(line.strip()).matches()) return true;
        }
        return false;
    }

    private KatTable table() {
        // The catalogue loads in the background.
        if (table == null || version != recipes.version()) {
            version = recipes.version();
            table = KatTable.of(recipes.byKind(RecipeKind.KAT_UPGRADE));
        }
        return table;
    }

    private Optional<KatPlan> plan(SkyblockItem item) {
        var pet = item.pet().orElseThrow();
        var taming = values.get(ExpShare.TAMING).map(OptionalLong::of).orElseGet(OptionalLong::empty);
        return table().from(pet).map(step -> KatPlan.of(pet, step, prices, values.get(SackStock.STOCK), taming,
                AuctionFees.claimRate(values)));
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (item.pet().isEmpty()) return List.of();
        Instant now = clock.instant();
        // Asked in every frame. Prices and sacks may be a second old.
        if (last == null || !last.item().equals(item) || !now.isBefore(last.until())) {
            last = new Cached(item, now.plusSeconds(1), hasNextStep(item)
                    ? plan(item).map(plan -> withScore(item, plan)).orElse(List.of()) : List.of());
        }
        return last.lines();
    }

    private List<TooltipLine> withScore(SkyblockItem item, KatPlan plan) {
        var lines = lines(plan);
        var score = SCORES.of(values);
        if (plan.boosted() || !settings.get(SCORE) || !score.known()) return lines;
        // In the inventory the pet may be the best of its kind and no longer in the menu.
        int gain = gain(plan, Math.max(score.best(plan.type()), PetScore.points(item.pet().orElseThrow())));
        if (gain <= 0) return lines;
        var all = new ArrayList<>(lines);
        all.add(new TooltipLine("+" + gain + " Pet Score", TooltipLine.GREEN).asDetail());
        return List.copyOf(all);
    }

    private static int gain(KatPlan plan, int before) {
        return PetScore.points(plan.type(), plan.to(), plan.levelAfter()) - before;
    }

    private void resetPlan() {
        inputs = null;
        full = false;
        last = null;
        route = null;
        icon = null;
        refreshPlan(SCORES.of(values));
    }

    private void refreshPlan(PetScore score) {
        var reward = score.reward();
        if (!settings.get(SCORE) || !score.known() || reward == null || reward.next() == 0) {
            route = null;
            missing.clear();
            planCoins.clear();
            planPets.clear();
            return;
        }
        int gap = reward.next() - reward.score();
        var known = CraftAccess.Inputs.read(values);
        if (route != null && planned == score.copies() && target == gap && plannedVersion == recipes.version()
                && valuation == prices.valuation() && known.equals(access)) return;
        planned = score.copies();
        target = gap;
        plannedVersion = recipes.version();
        valuation = prices.valuation();
        access = known;
        icon = null;
        long limit = switch (settings.get(SCORE_TIME)) {
            case "hour" -> 3600;
            case "day" -> 86_400;
            default -> Long.MAX_VALUE;
        };
        route = PetScorePlan.find(score, gap, new PetRoute.Search(prices, recipes, table(), known.build(trackers),
                values.get(ExpShare.TAMING).orElse(Long.MAX_VALUE), limit));
        missing.set((long) gap);
        if (route.complete()) {
            planCoins.set(Math.round(route.coins()));
            planPets.set((long) route.actions().size());
        } else {
            planCoins.clear();
            planPets.clear();
        }
    }

    private List<MenuLine> score(MenuItem item) {
        var score = SCORES.of(values);
        if (item == icon && (route == null || plannedVersion == recipes.version()
                && valuation == prices.valuation() && CraftAccess.Inputs.read(values).equals(access))) return iconLines;
        var reward = PetScore.reward(item);
        if (reward == null || reward.next() == 0) return List.of();
        var found = new ArrayList<MenuLine>();
        found.add(new MenuLine(reward.after(), new TooltipLine((reward.next() - reward.score()) + " more to reach +"
                + reward.find() + " Magic Find", TooltipLine.YELLOW)));
        if (score.known() && reward.equals(score.reward())) {
            refreshPlan(score);
            if (route.complete()) found.add(new MenuLine(reward.after(), new TooltipLine(route.summary(), TooltipLine.GREEN)));
            for (var action : route.actions().stream().limit(3).toList()) {
                String text = route.complete() ? action.text() : "Cheap way: " + action.text() + " score";
                found.add(new MenuLine(reward.after(), new TooltipLine(text, TooltipLine.GREEN)));
            }
        } else if (score.pagesLeft()) {
            found.add(new MenuLine(reward.after(), new TooltipLine("Turn every page for a cheap way", TooltipLine.GRAY)));
        }
        icon = item;
        return iconLines = List.copyOf(found);
    }

    static List<TooltipLine> lines(KatPlan plan) {
        if (plan.boosted()) {
            return List.of(new TooltipLine("Kat: take Tier Boost off first", TooltipLine.YELLOW).asDetail());
        }
        var lines = new ArrayList<TooltipLine>();
        String price = plan.coins() > 0 ? Format.coins(plan.coins()) + " coins" : "no coins";
        lines.add(new TooltipLine("Kat: " + plan.tier() + " for " + price + " · " + plan.duration(), TooltipLine.GOLD));
        for (var need : plan.needs()) {
            String text = "+ " + need.count() + " " + need.name();
            if (need.stored().orElse(0) > 0) {
                text += need.covered() ? " · in sacks" : " · " + need.stored().getAsLong() + " in sacks";
            }
            lines.add(new TooltipLine(text, need.covered() ? TooltipLine.GREEN : TooltipLine.GRAY));
        }
        if (!plan.needs().isEmpty()) plan.cost().ifPresent(total ->
                lines.add(new TooltipLine("With items: " + Format.coins(Math.round(total)), TooltipLine.GOLD)));
        if (plan.taming().isPresent()) {
            lines.add(new TooltipLine("Needs Taming " + plan.taming().getAsLong(), TooltipLine.RED));
        }
        if (plan.levelAfter() < plan.level()) {
            lines.add(new TooltipLine("Level " + plan.level() + " becomes " + plan.levelAfter(), TooltipLine.GRAY));
        }
        if (plan.alternative().isPresent()) {
            String label = plan.level() == 1 ? "Buy one instead" : "Buy one instead (level 1)";
            lines.add(new TooltipLine(label + ": " + (plan.rough() ? "~" : "")
                    + Format.coins(Math.round(plan.alternative().getAsDouble())), TooltipLine.GREEN));
        } else if (plan.profit().isPresent()) {
            boolean gain = plan.profit().getAsDouble() > 0;
            String text = "Upgrade, then sell: " + plan.gain();
            if (gain && plan.time().toDays() > 1) text += " (" + Format.coins(Math.round(plan.perDay())) + " a day)";
            lines.add(new TooltipLine(text, gain ? TooltipLine.GREEN : TooltipLine.RED));
        }
        return lines.stream().map(TooltipLine::asDetail).toList();
    }

    private record Row(SkyblockItem item, KatPlan plan) {
        /** Without the level: a pet gains levels while its materials are collected, and they stay the same. */
        String key() {
            return plan.type() + "/" + plan.to();
        }

        Map<String, Long> materials() {
            var amounts = new LinkedHashMap<String, Long>();
            for (var need : plan.needs()) amounts.merge(need.id(), need.count(), Math::addExact);
            return amounts;
        }

        Element detail(boolean buyable, boolean listed) {
            var body = new ArrayList<Element>();
            body.add(Ui.row("Kat", Format.coins(plan.coins()) + " coins · " + plan.duration()));
            for (var need : plan.needs()) {
                String stored = need.stored().isPresent() ? " · " + ShoppingListCard.count(need.stored().getAsLong()) + " in sacks" : "";
                body.add(Ui.itemRow(need.id(), need.name(), "×" + ShoppingListCard.count(need.count()) + stored));
            }
            if (buyable) body.add(Ui.hint(listed ? "Click: take off the shopping list" : "Click: add to the shopping list"));
            return Ui.card(Ui.header(item.iconId(), Part.name(plan.type()) + " → " + plan.tier(), Element.EMPTY), body);
        }

        Element render(boolean listed) {
            String label = Part.name(plan.type()) + " → " + plan.tier() + (listed ? " ✓" : "");
            if (plan.boosted()) return Ui.itemRow(item.iconId(), label, "Tier Boost on", Tone.WARNING);
            if (plan.taming().isPresent()) {
                return Ui.itemRow(item.iconId(), label, "Taming " + plan.taming().getAsLong(), Tone.WARNING);
            }
            if (plan.profit().orElse(0) > 0) {
                return Ui.itemRow(item.iconId(), label, plan.gain() + " · " + plan.duration(), Tone.SUCCESS);
            }
            String cost = plan.cost().isPresent() ? Format.coins(Math.round(plan.cost().getAsDouble()))
                    : Format.coins(plan.coins()) + (plan.needs().isEmpty() ? "" : " + items");
            return Ui.itemRow(item.iconId(), label, cost + " · " + plan.duration());
        }
    }

    private Element panel(MenuContents contents) {
        Menu menu = contents.menu().orElse(null);
        if (menu == null) return Element.EMPTY;
        if (menu.type().equals("pet_sitter")) {
            // She takes pets from the inventory.
            return settings.get(PANEL) ? card(carried) : Element.EMPTY;
        }
        if (!menu.type().equals("pets")) return Element.EMPTY;
        // A search shows any pets on any page: it is no page of the whole collection.
        boolean search = menu.title().contains("\"");
        if (menu != read) {
            read = menu;
            icon = null;
            here = upgradable(contents.items());
            if (!search) {
                pages.put(menu.title(), here);
                collection = List.of();
                var score = SCORES.of(values);
                score.read(menu, contents.items());
                last = null;
                refreshPlan(score);
            }
        }
        if (!settings.get(PETS_PANEL)) return Element.EMPTY;
        if (!search && collection.isEmpty()) collection = pages.values().stream().flatMap(List::stream).toList();
        return card(search ? here : collection);
    }

    private Element card(List<SkyblockItem> pets) {
        boolean enabled = settings.get(UpgradeList.ENABLED);
        var current = new Inputs(pets, recipes.version(), prices.valuation(), AuctionFees.claimRate(values),
                values.get(SackStock.STOCK), settings.get(ROWS), enabled, enabled ? settings.get(ShoppingList.ITEMS) : "");
        if (current.equals(inputs)) return card;
        if (inputs != null) full = false;
        inputs = current;
        parts.clear();
        card = draw(pets);
        return card;
    }

    private Element draw(List<SkyblockItem> pets) {
        var seen = new HashSet<KatPlan>();
        var rows = new ArrayList<Row>();
        for (var item : pets) {
            // Two pets of one kind and level are one row.
            plan(item).filter(seen::add).ifPresent(plan -> rows.add(new Row(item, plan)));
        }
        if (rows.isEmpty()) return Element.EMPTY;
        rows.sort(Comparator.comparing(Row::plan, KatPlan.BEST));
        int limit = Ui.shown(rows.size(), (int) inputs.rows());
        var shown = new ArrayList<Element>();
        var allocation = new UpgradeList(trackerForList, prices, inputs.list());
        var equal = new HashMap<String, Integer>();
        for (var row : rows.subList(0, limit)) {
            var needs = row.materials();
            boolean buyable = inputs.enabled() && !row.plan().blocked() && !needs.isEmpty();
            // Two pets of one kind and rarity are the first and the second of it, each with a share of its own.
            String key = buyable ? row.key() + "/" + equal.merge(row.key(), 1, Integer::sum) : "";
            boolean listed = buyable && allocation.listed(key, needs);
            Element line = row.render(listed);
            shown.add(line);
            if (row.plan().blocked()) continue;
            Optional<Runnable> click = buyable ? Optional.of(() -> {
                if (!settings.get(UpgradeList.ENABLED) || !parts.containsKey(line) || inputs == null
                        || !settings.get(ShoppingList.ITEMS).equals(inputs.list())) return;
                full = !allocation.buy(settings, key, needs, listed);
                inputs = null;
                panels.refresh();
            }) : Optional.empty();
            parts.put(line, new PanelPart(Optional.empty(), Optional.empty(), click,
                    Optional.of(shift -> row.detail(buyable, listed))));
        }
        if (full && inputs.enabled()) shown.add(Ui.hint(UpgradeList.FULL));
        if (rows.size() > limit) shown.add(Ui.hint("+" + (rows.size() - limit) + " more"));
        return Ui.card(Ui.header("Kat"), shown);
    }
}
