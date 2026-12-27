package io.github.maltenn.skyblockultimate.features.items;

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
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.Tooltips.MenuLine;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.Prices;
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
import java.util.HashSet;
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
    private static final String SAVED = "kat";
    /** After two weeks it is no news any more. */
    private static final long FORGET = 14 * 86_400;

    private Tracker tracker;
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
    private Instant iconUntil = Instant.MIN;
    private List<MenuLine> iconLines = List.of();

    private record Cached(SkyblockItem item, Instant until, List<TooltipLine> lines) {}
    private Cached last;

    @Override
    public void activate(FeatureContext context) {
        recipes = context.service(Recipes.class);
        prices = context.service(Prices.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        table = null;
        last = null;
        carried = List.of();
        pages.clear();
        read = null;
        icon = null;
        context.on(InventorySnapshot.class, snapshot -> carried = upgradable(snapshot.slots().values()));
        TOLD.open(context);
        SCORES.open(context);
        var session = SessionCard.of(context);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        waiting = context.own(values.publish(WAITING));
        free = context.own(values.publish(FREE));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> publish()));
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
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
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
    private static boolean hasNextStep(SkyblockItem item) {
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

    /** What is left to the next Magic Find, and a cheap way there. */
    private List<MenuLine> score(MenuItem item) {
        Instant now = clock.instant();
        if (item == icon && now.isBefore(iconUntil)) return iconLines;
        icon = item;
        iconUntil = now.plusSeconds(1);
        iconLines = List.of();
        var reward = PetScore.reward(item);
        if (reward == null || reward.next() == 0) return iconLines;
        var found = new ArrayList<MenuLine>();
        found.add(new MenuLine(reward.after(), new TooltipLine((reward.next() - reward.score()) + " more to reach +"
                + reward.find() + " Magic Find", TooltipLine.YELLOW)));
        var score = SCORES.of(values);
        if (score.known()) {
            cheapest(score).ifPresent(way -> found.add(new MenuLine(reward.after(),
                    new TooltipLine("Cheap way: " + way.text(), TooltipLine.GREEN))));
        } else if (score.pagesLeft()) {
            found.add(new MenuLine(reward.after(), new TooltipLine("Turn every page for a cheap way", TooltipLine.GRAY)));
        }
        return iconLines = List.copyOf(found);
    }

    /** @param rough whether a material has no price */
    private record Way(String what, double coins, int gain, boolean rough) {
        String text() {
            return what + " · " + Format.coins(Math.round(coins)) + (rough ? " + items" : "") + " · +" + gain + " score";
        }
    }

    /** Fewest coins for a point: a step at Kat, or a pet of a kind she raises from the Auction House. */
    private Optional<Way> cheapest(PetScore score) {
        var ways = new ArrayList<Way>();
        pages.values().stream().flatMap(List::stream).forEach(item -> plan(item).filter(plan -> !plan.blocked()).ifPresent(plan -> {
            int gain = gain(plan, score.best(plan.type()));
            if (gain > 0) ways.add(new Way(Part.name(plan.type()) + " to " + plan.tier() + " at Kat",
                    plan.cost().orElse(plan.coins()), gain, plan.cost().isEmpty() && !plan.needs().isEmpty()));
        }));
        if (prices.valuation() != Valuation.NPC) {
            var pets = new HashSet<String>();
            table().steps().forEach((from, step) -> {
                pets.add(from);
                pets.add(step.to());
            });
            for (String pet : pets) {
                int split = pet.lastIndexOf(';');
                var tier = Rarity.values()[Integer.parseInt(pet.substring(split + 1))];
                String type = pet.substring(0, split);
                int gain = PetScore.points(type, tier, 1) - score.best(type);
                double price = gain > 0 ? prices.lowestBin(pet).orElse(0) : 0;
                if (price > 0) ways.add(new Way("buy " + Part.name(tier.name()) + " " + Part.name(type), price, gain, false));
            }
        }
        return ways.stream().min(Comparator.comparing(Way::rough).thenComparingDouble(way -> way.coins() / way.gain())
                .thenComparing(Way::what));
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
        if (plan.taming().isPresent()) {
            lines.add(new TooltipLine("Needs Taming " + plan.taming().getAsLong(), TooltipLine.RED));
        }
        if (plan.levelAfter() < plan.level()) {
            lines.add(new TooltipLine("Level " + plan.level() + " becomes " + plan.levelAfter(), TooltipLine.GRAY));
        }
        if (plan.profit().isPresent()) {
            boolean gain = plan.profit().getAsDouble() > 0;
            String text = "Upgrade, then sell: " + plan.gain();
            if (gain && plan.time().toDays() > 1) text += " (" + Format.coins(Math.round(plan.perDay())) + " a day)";
            lines.add(new TooltipLine(text, gain ? TooltipLine.GREEN : TooltipLine.RED));
        }
        return lines.stream().map(TooltipLine::asDetail).toList();
    }

    private record Row(SkyblockItem item, KatPlan plan) {
        Element render() {
            String label = Part.name(plan.type()) + " → " + plan.tier();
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
                SCORES.of(values).read(menu, contents.items());
            }
        }
        if (!settings.get(PETS_PANEL)) return Element.EMPTY;
        return card(search ? here : pages.values().stream().flatMap(List::stream).toList());
    }

    private Element card(List<SkyblockItem> pets) {
        var seen = new HashSet<KatPlan>();
        var rows = new ArrayList<Row>();
        for (var item : pets) {
            // Two pets of one kind and level are one row.
            plan(item).filter(seen::add).ifPresent(plan -> rows.add(new Row(item, plan)));
        }
        if (rows.isEmpty()) return Element.EMPTY;
        rows.sort(Comparator.comparing(Row::plan, KatPlan.BEST));
        long limit = settings.get(ROWS);
        var shown = new ArrayList<Element>();
        rows.stream().limit(limit).map(Row::render).forEach(shown::add);
        if (rows.size() > limit) shown.add(Ui.hint("+" + (rows.size() - limit) + " more"));
        return Ui.card(Ui.header("Kat"), shown);
    }
}
