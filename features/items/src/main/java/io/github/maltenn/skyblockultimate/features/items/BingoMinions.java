package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

/**
 * On a Bingo profile, the new minion tier the player can craft right now from inventory and sacks. It has no card of its
 * own: the Bingo card ({@code everyday.bingo}) shows it, and a player's own widget can.
 */
@RegisterFeature(id = "items.bingo_minions")
public final class BingoMinions implements Feature {
    public static final Setting<Boolean> SACKS = Setting.toggle("items.bingo_minions.sacks", true);
    static final ValueKey<String> NEXT = ValueKey.of("items.bingo_minion", String.class);
    static final ValueKey<Long> COUNT = ValueKey.of("items.bingo_minion_crafts", Long.class);
    static final String HAD = "had";
    /** Their first tier comes from a slayer or a quest, not from materials alone. */
    private static final Set<String> LOCKED = Set.of("REVENANT_GENERATOR", "TARANTULA_GENERATOR", "VOIDLING_GENERATOR",
            "INFERNO_GENERATOR", "VAMPIRE_GENERATOR", "SVEN_GENERATOR");

    private Values values;
    private Settings settings;
    private Prices prices;
    private Recipes recipes;
    private Trackers trackers;
    private Tracker tracker;
    private ValuePublisher<String> next;
    private ValuePublisher<Long> count;
    private InventorySnapshot inventory;
    private CraftedMinions crafted;
    /** Minion tiers this profile carried once, for tiers crafted since the Crafted Minions menu was last open. */
    private final Set<String> had = new HashSet<>();
    private boolean dirty;
    private long catalogue;

    @Override public void activate(FeatureContext context) {
        ProgressReading.READING.join(context);
        values = context.service(Values.class);
        context.own(values.observe(PlayerProgress.VALUE, ignored -> dirty = true));
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        recipes = context.service(Recipes.class);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(context.featureId());
        next = context.own(values.publish(NEXT));
        count = context.own(values.publish(COUNT));
        settings.get(SACKS);
        context.own(settings.onChange(SACKS, ignored -> dirty = true));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // After a warp the inventory is read before the id: only a profile that went away takes it along.
            if (id.isEmpty()) inventory = null;
            reset();
        }));
        context.own(values.observe(SkyblockValues.PROFILE_MODE, ignored -> dirty = true));
        context.own(values.observe(SackStock.STOCK, ignored -> dirty = true));
        context.own(values.observe(MinionHelper.UNIQUE, ignored -> {
            crafted = null;
            dirty = true;
        }));
        // The total stands on every page, so the pages after the first do not change the number above.
        context.on(MenuChanged.class, event -> {
            if (event.contentsArrived() && event.menu().filter(m -> SupercraftReading.matches(m,
                    TextPattern::compiled)).isPresent()) dirty = true;
            if (event.menu().filter(menu -> menu.type().equals("crafted_minions")).isEmpty()) return;
            crafted = null;
            dirty = true;
        });
        context.on(InventorySnapshot.class, event -> {
            inventory = event;
            dirty = true;
        });
        inventory = null;
        reset();
        context.scheduler().every(40, this::refresh);
    }

    private void reset() {
        crafted = null;
        had.clear();
        dirty = true;
    }

    private void refresh() {
        if (!dirty && catalogue == recipes.version()) return;
        dirty = false;
        catalogue = recipes.version();
        if (inventory == null || values.get(SkyblockValues.PROFILE_ID).isEmpty()
                || values.get(SkyblockValues.PROFILE_MODE).filter("Bingo"::equalsIgnoreCase).isEmpty()) {
            next.clear();
            count.clear();
            return;
        }
        if (had.isEmpty()) tracker.label(HAD).filter(s -> !s.isBlank()).ifPresent(s -> had.addAll(List.of(s.split(","))));
        if (crafted == null) crafted = new MinionBook(trackers.tracker(Id.of("items.minion_helper"))).crafted();
        var stock = MinionStock.of(prices, settings.get(SACKS) ? values.get(SackStock.STOCK).orElse(null) : null,
                match -> inventory.slots().values().stream().anyMatch(match));
        var access = new CraftAccess(values, trackers, crafted, stock);
        var found = new ArrayList<MinionUpgrades.Upgrade>();
        var upgrades = new MinionUpgrades(recipes, prices, "insta_buy", stock);
        boolean seen = false;
        for (var minion : MinionTable.names()) {
            int carried = 0;
            for (int tier = 1; tier <= minion.tiers(); tier++) {
                if (stock.get(minion.key(tier)) == 0) continue;
                carried = tier;
                seen |= had.add(minion.key(tier));
            }
            int tier = carried + 1;
            if (tier > minion.tiers() || known(minion, tier)) continue;
            if (!started(minion, tier, stock)) continue;
            String key = minion.key(tier);
            if (access.locked(key)) continue;
            if (carried == 0 && LOCKED.contains(minion.id()) && !access.proven(key)
                    && (access.needs(key).isEmpty() || AccessoryNeed.worst(access.needs(key)) != AccessoryNeed.State.MET)) continue;
            upgrades.upgrade(minion.name(), tier).filter(u -> u.ready() && u.where().isEmpty()).ifPresent(found::add);
        }
        if (seen) tracker.setLabel(HAD, String.join(",", new TreeSet<>(had)));
        if (found.isEmpty()) {
            next.clear();
            count.clear();
            return;
        }
        // A new tier of a minion in the hand costs no slot, and names keep the order still.
        found.sort(Comparator.comparingInt((MinionUpgrades.Upgrade u) -> -u.tier()).thenComparing(MinionUpgrades.Upgrade::minion));
        var first = found.getFirst();
        String check = access.check(CraftAccess.key(first.minion(), first.tier()));
        next.set(first.minion() + " " + Format.roman(first.tier())
                + (check.isEmpty() ? "" : " (" + check + ")") + (found.size() > 1 ? " +" + (found.size() - 1) : ""));
        count.set((long) found.size());
    }

    /** Crafted before: a higher tier proves the lower ones. */
    private boolean known(MinionTable.Minion minion, int tier) {
        for (int t = tier; t <= minion.tiers(); t++) if (had.contains(minion.key(t))) return true;
        var icon = crafted.icons().get(minion.name());
        return icon != null && icon.highest() >= tier;
    }

    /** Cheap look before a plan is made: at least one ingredient is there. */
    private boolean started(MinionTable.Minion minion, int tier, MinionStock stock) {
        if (stock.get(minion.product()) > 0) return true;
        String below = minion.key(tier - 1);
        for (var recipe : recipes.producing(minion.key(tier))) {
            for (var input : recipe.inputs()) if (!input.key().equals(below) && stock.get(input.key()) > 0) return true;
        }
        return false;
    }
}
