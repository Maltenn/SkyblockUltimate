package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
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
    public static final Setting<Boolean> PANEL = Setting.toggle(ID + ".panel", true);
    public static final Setting<Boolean> PETS_PANEL = Setting.toggle(ID + ".pets_panel", false);
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 6, 1, 12);

    /** Turning a page closes the menu for a moment. A longer gap is a new visit. */
    private static final Duration SAME_VISIT = Duration.ofSeconds(2);

    /** Finished pets already told about, until the player is back at Kat. */
    private static final Kept<Set<String>> TOLD = new Kept<>(HashSet::new);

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
        context.on(InventorySnapshot.class, snapshot -> carried = upgradable(snapshot.slots().values()));
        TOLD.open(context);
        var alerts = context.service(Alerts.class);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), PetItemPatterns.DONE, call -> {
            String pet = call.group("pet");
            if (settings.get(DONE) && TOLD.of(values).add(pet)) alerts.line("Kat is done: " + pet, 5);
        }));
        context.own(chat.on(context.featureId(), PetItemPatterns.COLLECTED,
                answer -> TOLD.of(values).remove(answer.group("pet"))));
        context.on(MenuChanged.class, change -> {
            // The next pet goes in through her menu, and it may be one of the same kind.
            if (change.menu().filter(menu -> menu.type().equals("pet_sitter")).isPresent()) TOLD.of(values).clear();
            if (change.menu().isEmpty()) closed = clock.instant();
            else if (!change.menu().get().type().equals("pets")
                    || change.previous().isEmpty() && closed.plus(SAME_VISIT).isBefore(clock.instant())) pages.clear();
        });
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(),
                (item, shift) -> settings.get(TOOLTIP) ? tooltip(item) : List.of()));
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel));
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

    private Optional<KatPlan> plan(SkyblockItem item) {
        // The catalogue loads in the background.
        if (table == null || version != recipes.version()) {
            version = recipes.version();
            table = KatTable.of(recipes.byKind(RecipeKind.KAT_UPGRADE));
        }
        var pet = item.pet().orElseThrow();
        var taming = values.get(ExpShare.TAMING).map(OptionalLong::of).orElseGet(OptionalLong::empty);
        return table.from(pet).map(step -> KatPlan.of(pet, step, prices, values.get(SackStock.STOCK), taming));
    }

    private List<TooltipLine> tooltip(SkyblockItem item) {
        if (item.pet().isEmpty()) return List.of();
        Instant now = clock.instant();
        // Asked in every frame. Prices and sacks may be a second old.
        if (last == null || !last.item().equals(item) || !now.isBefore(last.until())) {
            last = new Cached(item, now.plusSeconds(1), hasNextStep(item)
                    ? plan(item).map(KatUpgrade::lines).orElse(List.of()) : List.of());
        }
        return last.lines();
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
        if (!menu.type().equals("pets") || !settings.get(PETS_PANEL)) return Element.EMPTY;
        var here = upgradable(contents.items());
        // A search shows any pets on any page: it is no page of the whole collection.
        if (menu.title().contains("\"")) return card(here);
        pages.put(menu.title(), here);
        return card(pages.values().stream().flatMap(List::stream).toList());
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
