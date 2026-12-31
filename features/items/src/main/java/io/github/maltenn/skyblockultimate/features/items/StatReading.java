package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.FishingCaps;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.Set;

/**
 * What the player has of the stats that stop at a number ({@link StatCaps}), from the stats menu. It holds for the
 * armor, equipment and pet of that moment and only for a while. With anything else on it knows nothing.
 */
final class StatReading {
    /**
     * A line of "Stats &amp; Equipment" or a tile of "Your Stats Breakdown", with the stat's icon before or behind it.
     * Source: live recording 2026-12-14 (both menus); VERIFIED
     */
    static final TextPattern TOTAL = TextPattern.of("menu.items.capped_stat",
            "\\s*(?:[^\\s\\d+-]\\s+)?(?<name>Fishing Speed|Sea Creature Chance|Trophy Chance|Magic Find|Crit Chance|Attack Speed"
                    + "|Ferocity)\\s+(?<value>\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d{1,9}(?:\\.\\d+)?)%?[^\\s\\d]?\\s*",
            "Fishing Speed 76", " \uE00C Fishing Speed 76", "Sea Creature Chance 27.8%", "Sea Creature Chance 27.8",
            "Trophy Chance 25%", "Magic Find 68.9", "Crit Chance 144%", "Attack Speed 77.6%", "Ferocity 11.5");

    /** Potions and events end. */
    static final long MAX_AGE = 3_600_000;
    private static final Set<String> HAND = Set.of("SWORD", "LONGSWORD", "BOW", "GAUNTLET", "PICKAXE", "DRILL", "AXE",
            "SHOVEL", "FARMING TOOL", "FISHING ROD", "WAND", "VACUUM");
    private static final Set<String> FIGHTS = Set.of("SWORD", "LONGSWORD", "BOW");
    /** Seconds a bobber has to be out: a rod thrown in a fight is no fishing. */
    private static final int FISHES = 5;

    /** One look at the menu: the totals less what hand and armor gave, and the gear it holds for. */
    private record Look(Map<String, Double> rest, Map<String, Double> shown, List<SkyblockItem> pieces, Set<String> armor, Set<String> equipment, int unread, long at) {
    }

    /** What decides the stats of a piece. Counters such as a rod's kills rise with every catch and change none. */
    private record Same(String id, Optional<String> uuid, Optional<String> reforge, int stars, Map<String, Integer> enchantments,
                        Map<String, String> gems, List<String> slots, Map<String, Double> stats) {
        static List<Same> of(List<SkyblockItem> pieces) {
            return pieces.stream().map(item -> new Same(item.id(), item.uuid(), item.reforge(), item.stars(), item.enchantments(),
                    item.gems(), item.unlockedGemSlots(), DamageStats.full(item))).toList();
        }
    }

    private static final class State {
        private Look look;
        private SkyblockItem rod;
        private String pet;
        private String island = "";
        private FishingCaps caps = FishingCaps.KNOWN;
        private long version;
    }

    private static final Kept<State> STATES = new Kept<>(State::new);

    private final Values values;
    private final InstantSource clock;
    private final PlayerPosition player;
    private Map<Integer, SkyblockItem> worn = Map.of();
    private State state;
    /** The pet that is out, as far as anybody said since the warp. */
    private String named;
    private int out;

    StatReading(FeatureContext context) {
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        state = STATES.open(context);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            state = STATES.of(values);
            // It can come before the profile is known, and comes no second time.
            if (named != null) pet(named);
            // The hand can be known before the id, and says nothing again until it changes.
            values.get(SkyblockValues.HELD_ITEM).filter(StatReading::rod).ifPresent(this::remember);
        }));
        context.own(values.observe(SkyblockValues.HELD_ITEM, held -> held.filter(StatReading::rod).ifPresent(this::remember)));
        values.get(SkyblockValues.HELD_ITEM).filter(StatReading::rod).ifPresent(this::remember);
        context.on(WornSnapshot.class, event -> {
            worn = event.slots();
            state.version++;
        });
        context.own(values.observe(WornFacts.Gear.KEY, gear -> state.version++));
        context.on(PetReading.class, pet -> pet(pet.dismissed() ? "" : pet.name()));
        context.on(MenuChanged.class, event -> {
            if (event.contentsArrived()) event.menu().ifPresent(this::read);
        });
        context.service(SkyblockState.class).menu().ifPresent(this::read);
        context.scheduler().every(20, this::second);
    }

    /** Changes with everything {@link #caps} depends on. */
    long version() {
        return state.look == null || expired() ? -1 - state.version : state.version;
    }

    private void remember(SkyblockItem rod) {
        if (rod.equals(state.rod)) return;
        state.rod = rod;
        state.version++;
    }

    String fishingIsland() {
        return state.island.isEmpty() ? island() : state.island;
    }

    FishingCaps fishingCaps() {
        return state.caps;
    }

    private List<SkyblockItem> pieces(SkyblockItem rod) {
        var items = new ArrayList<SkyblockItem>();
        if (rod != null) items.add(rod);
        items.addAll(new TreeMap<>(worn).values());
        values.get(WornFacts.Gear.KEY).ifPresent(gear -> items.addAll(gear.pieces()));
        return List.copyOf(items);
    }

    List<SkyblockItem> fishingGear() {
        return pieces(state.rod);
    }

    /** The actual menu, before the audit's allowance for temporary buffs. Never project a different rod. */
    StatCaps fishing(List<SkyblockItem> gear, String island) {
        if (state.look == null || expired() || state.rod == null || !Same.of(gear).equals(Same.of(state.look.pieces()))) return StatCaps.UNREAD;
        return StatCaps.of(state.look.shown(), state.caps.on(island));
    }

    private boolean expired() {
        return clock.millis() - state.look.at() > MAX_AGE;
    }

    /** Another pet changes nearly every stat. */
    private void pet(String name) {
        named = name;
        if (name.equals(state.pet)) return;
        if (state.pet != null) state.look = null;
        state.pet = name;
        state.version++;
    }

    private void second() {
        boolean fishing = values.get(SkyblockValues.HELD_ITEM).filter(StatReading::rod).isPresent() && player.bobber().isPresent();
        out = fishing ? out + 1 : 0;
        if (out != FISHES) return;
        String island = island();
        if (island.isEmpty() || island.equals(state.island)) return;
        state.island = island;
        state.version++;
    }

    private String island() {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
    }

    private void read(Menu menu) {
        if (!menu.type().equals("equipment_and_stats") && !DamageStats.BREAKDOWN.compiled().matcher(menu.title()).matches()) return;
        var held = values.get(SkyblockValues.HELD_ITEM);
        // Dungeons raise every stat, the Rift has its own, and a Terminator divides the Crit Chance.
        if (InFight.dungeon(values) || island().equals("the_rift")) return;
        var totals = new HashMap<String, Double>();
        var match = TOTAL.compiled().matcher("");
        for (var item : menu.items()) {
            if (match.reset(item.name()).matches()) put(totals, match.group("name"), match.group("value"));
            if (match.reset(item.name()).matches() && match.group("name").equals("Fishing Speed")) {
                FishingCaps.read(item.lore()).ifPresent(caps -> state.caps = caps);
            }
            if (!item.name().endsWith(" Stats")) continue;
            for (String line : item.lore()) if (match.reset(line).matches()) put(totals, match.group("name"), match.group("value"));
        }
        if (held.filter(item -> DamageGear.plain(item.id()).equals("TERMINATOR")).isPresent()) totals.remove("crit_chance");
        if (totals.isEmpty()) return;
        long now = clock.millis();
        var gear = DamageStats.sum(worn.values());
        held.filter(StatReading::inHand).ifPresent(item -> DamageStats.full(item)
                .forEach((stat, amount) -> gear.merge(stat, amount, Double::sum)));
        var rest = new HashMap<String, Double>();
        totals.forEach((stat, amount) -> rest.put(stat, amount - gear.getOrDefault(stat, 0.0) - passing(stat, now)));
        // A page of the breakdown shows a part of them: the others stay as they were read with the same gear.
        if (state.look != null && same(state.look) && !expired()) state.look.rest().forEach(rest::putIfAbsent);
        var pieces = pieces(held.filter(StatReading::rod).orElse(null));
        if (state.look != null && !expired() && Same.of(pieces).equals(Same.of(state.look.pieces()))) {
            state.look.shown().forEach(totals::putIfAbsent);
        }
        state.look = new Look(Map.copyOf(rest), Map.copyOf(totals), pieces, ids(worn.values()), equipment(), unread(), now);
        state.version++;
    }

    /** What a hotspot, and the weather while it can rain, may have added for minutes. */
    private double passing(String stat, long now) {
        return switch (stat) {
            case "fishing_speed" -> {
                long minute = now / 60_000 % 60;
                // Vanessa sells rain in the Park at any time.
                yield 15 + (minute >= 35 && minute < 55 ? 50 : island().equals("the_park") ? 25 : 0);
            }
            case "sea_creature_chance" -> 10;
            case "trophy_chance" -> 5;
            default -> 0;
        };
    }

    private static void put(Map<String, Double> stats, String name, String value) {
        stats.merge(DamageStats.key(name), Double.parseDouble(value.replace(",", "")), Math::max);
    }

    private static Set<String> ids(Iterable<SkyblockItem> items) {
        var ids = new HashSet<String>();
        for (var item : items) if (!item.id().isEmpty()) ids.add(item.id());
        return ids;
    }

    private Set<String> equipment() {
        return values.get(WornFacts.Gear.KEY).map(gear -> ids(gear.pieces())).orElse(Set.of());
    }

    private boolean same(Look look) {
        if (!look.armor().equals(ids(worn.values()))) return false;
        var now = equipment();
        // The menu that shows the stats names the equipment too, a moment later.
        return now.equals(look.equipment()) || now.containsAll(look.equipment())
                && now.size() - look.equipment().size() <= look.unread();
    }

    private int unread() {
        return values.get(WornFacts.Gear.KEY).map(WornFacts.Gear::unread).orElse(4);
    }

    private static boolean inHand(SkyblockItem item) {
        return HAND.contains(MissingUpgrades.type(item));
    }

    private static boolean rod(SkyblockItem item) {
        return MissingUpgrades.type(item).equals("FISHING ROD");
    }

    /** What still counts on a tool or weapon as if it were in the hand, and on a piece that is worn. */
    StatCaps caps(SkyblockItem item) {
        boolean hand = inHand(item);
        if (!hand && !ids(worn.values()).contains(item.id()) && !equipment().contains(item.id())) return StatCaps.NONE;
        if (state.look == null || expired() || !same(state.look)) return StatCaps.UNREAD;
        var have = new HashMap<>(state.look.rest());
        var gear = DamageStats.sum(worn.values());
        if (hand) DamageStats.full(item).forEach((stat, amount) -> gear.merge(stat, amount, Double::sum));
        else values.get(SkyblockValues.HELD_ITEM).filter(StatReading::inHand).ifPresent(held -> DamageStats.full(held)
                .forEach((stat, amount) -> gear.merge(stat, amount, Double::sum)));
        have.replaceAll((stat, amount) -> amount + gear.getOrDefault(stat, 0.0));
        double cap = state.island.isEmpty() ? state.caps.highest() : state.caps.on(state.island);
        var caps = StatCaps.of(have, cap);
        // A Terminator divides it by four and Overload uses what is above 100. Which weapon goes with a piece nobody knows.
        return FIGHTS.contains(MissingUpgrades.type(item)) && !DamageGear.plain(item.id()).equals("TERMINATOR")
                && !item.enchantments().containsKey("overload")
                ? caps : caps.without("crit_chance");
    }
}
