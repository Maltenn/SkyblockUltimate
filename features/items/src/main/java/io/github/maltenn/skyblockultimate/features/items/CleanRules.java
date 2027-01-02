package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeParts;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.DraconicAltar;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.items.CleanStock.Held;
import io.github.maltenn.skyblockultimate.features.items.CleanStock.Spot;
import io.github.maltenn.skyblockultimate.features.items.StoragePlaces.Kind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Function;

/**
 * What to do with one thing the player owns. A wrong "sell" costs gear, a wrong "keep" a slot: whatever leaves a doubt
 * is the player's call, and only what has a reason to go is in a group that adds up.
 */
final class CleanRules {
    enum Group {
        LIST("List on the Auction House"), BAZAAR("Sell on the Bazaar"), NPC("Sell to an NPC"),
        ALTAR("Sacrifice at the Draconic Altar"), DONATE("Donate to the Museum"),
        SALVAGE("Salvage"), CHECK("Your call"), KEEP("Keep");

        final String label;

        Group(String label) { this.label = label; }

        /** Has a reason to go. */
        boolean out() { return ordinal() < CHECK.ordinal(); }
        boolean coins() { return this == LIST || this == BAZAAR || this == NPC || this == ALTAR; }
    }

    /**
     * @param coins what is left of selling all of it, 0 when nobody can say
     * @param facts what the details add, label and value
     */
    record Verdict(Group group, String reason, double coins, List<String[]> facts) {
        private Verdict to(Group next, String why) { return new Verdict(next, why, coins, facts); }
    }

    /** The player's own word about an item. */
    enum Said { KEEP, SPARE }

    /**
     * What is known about the player.
     *
     * @param reserved why a thing is not up for sale: locked, in a kit, on a list. Empty for most
     * @param age since when it is known and when it was last held or worn
     * @param bag ids in the Accessory Bag, null while not all of it is known
     * @param needs null while no Museum page was read
     */
    record Known(Prices prices, ItemUpgrades upgrades, SaleFees fees, long minGain, SalvageVerdict.Rules salvage, long museumLimit,
                 MuseumNeeds needs, Set<String> bag, boolean coop, Function<Held, Optional<Said>> said,
                 Function<Held, Optional<String>> reserved, Function<Held, CleanDays.Age> age) {}

    /** Held or worn in this many days of playing: in use. */
    static final int RECENT = 30;
    /** Days of playing without a use, since it was first seen, that say a plain piece is not needed. */
    static final int WATCHED = 14;
    /** Buying it back may cost this much more, as a share of what it brings. */
    private static final double SPREAD = 0.25;
    private static final double SMALL_LOSS = 100_000;
    /** The lowest BIN this far over its usual price is one seller's hope. */
    private static final double JUMP = 1.5;
    private static final int LISTINGS = 3;
    /** Pieces of one armor that make it a set somebody keeps. */
    private static final int SET = 3;
    private static final List<String> ARMOR = List.of("_HELMET", "_CHESTPLATE", "_LEGGINGS", "_BOOTS");
    private static final Set<String> COLLECTED = Set.of("NEW_YEAR_CAKE", "RUNE", "UNIQUE_RUNE");
    /** For a season, an event or a mayor: not used today says nothing about them. */
    private static final List<String> SEASONAL = List.of("SPOOKY", "_CANDY", "_GIFT", "GRIFFIN", "ANCESTRAL_SPADE", "ARCHAIC_SPADE",
            "DEIFIC_SPADE", "DAEDALUS", "MINOS", "PARTY_HAT", "BALLOON_HAT", "NEW_YEAR", "CENTURY", "CARNIVAL",
            "GREAT_SPOOK", "PRIMAL_FEAR", "BINGO");

    private final Known known;
    private final boolean npc;
    private final Map<String, List<Held>> copies = new HashMap<>();
    private final Map<String, Set<String>> sets = new HashMap<>();
    /** By Museum id. */
    private final Map<String, List<Held>> pieces = new HashMap<>();

    CleanRules(Known known, List<Held> all) {
        this.known = known;
        npc = known.prices().valuation() == Valuation.NPC;
        for (var held : all) {
            if (held.item().isPresent() || held.in(Kind.CARRIED) || held.in(Kind.WARDROBE)) copies.computeIfAbsent(plainId(held), id -> new ArrayList<>()).add(held);
            armorSet(held).ifPresent(set -> sets.computeIfAbsent(set, id -> new HashSet<>()).add(plainId(held)));
            if (known.needs() != null) pieces.computeIfAbsent(known.needs().chains().base(held.id()), id -> new ArrayList<>()).add(held);
        }
    }

    private static String plainId(Held held) {
        return held.id().startsWith("STARRED_") ? held.id().substring("STARRED_".length()) : held.id();
    }

    /** By id: the wardrobe remembers no type. */
    private static Optional<String> armorSet(Held held) {
        String id = plainId(held);
        for (String part : ARMOR) if (id.endsWith(part)) return Optional.of(id.substring(0, id.length() - part.length()));
        return Optional.empty();
    }

    Verdict judge(Held held) {
        var said = known.said().apply(held);
        boolean spare = said.filter(Said.SPARE::equals).isPresent();
        String keep = said.filter(Said.KEEP::equals).isPresent() ? "You keep it" : inUse(held, spare);
        if (!keep.isEmpty()) return keep(held, keep);
        if (held.bound() || known.upgrades().soulbound(held.id()).isPresent()) {
            // Donating a bound piece costs nothing. Selling it is not possible.
            var donation = museum(held).filter(verdict -> spare || !worked(held) && doubt(held).isEmpty());
            if (donation.isPresent()) return donation.get();
            // The End guide confirms native co-op binding for Ender armor and equipment.
            // Never infer altar eligibility from a Soulbound line alone.
            if (DraconicAltar.enderGear(held.id()) && held.item().isPresent()
                    && known.upgrades().soulbound(held.id()).orElse(null) == ItemUpgrades.Binding.COOP) {
                var altar = altar(held, held.item().get(), spareReason(held, held.item().get(), spare), 0);
                if (altar.isPresent()) return altar.get();
            }
            return keep(held, "Soulbound");
        }
        if (held.id().equals(Kit.PET)) return pet(held, spare);
        String doubt = spare ? "" : doubt(held);
        // A book can have an id of its own and is still a Bazaar product.
        boolean product = GearFacts.kind(held.words()).isEmpty() && known.prices().bazaarSell(held.key()).isPresent();
        return held.gear() && !product ? gear(held, spare, doubt) : stack(held, spare, doubt);
    }

    private Verdict keep(Held held, String reason) {
        return new Verdict(Group.KEEP, reason, worth(held).orElse(0), List.of());
    }

    private OptionalDouble worth(Held held) {
        var each = held.item().map(item -> known.prices().worth(item)).orElseGet(() -> known.prices().worthOf(held.key()));
        var entry = held.spots().getFirst().entry();
        double extra = npc || entry == null || entry.upgrades() == null ? 0 : entry.upgrades().coins();
        return each.isPresent() || extra > 0 ? OptionalDouble.of((each.orElse(0) + extra) * held.count()) : each;
    }

    /** Why it is in use or promised to something, empty when it is not. */
    private String inUse(Held held, boolean spare) {
        var reserved = known.reserved().apply(held);
        if (reserved.isPresent()) return reserved.get();
        for (var spot : held.spots()) {
            if (spot.vault()) return "In your Personal Vault";
            if (spot.kind() == null) continue;
            switch (spot.kind()) {
                case WARDROBE -> { return "In " + spot.where().replace("Set ", "wardrobe set ").replace("Equipment", "equipment"); }
                case ACCESSORIES -> { return "In your Accessory Bag"; }
                case TOOLKIT, HUNTAXE -> { return "In use: " + spot.kind().label; }
                case CARRIED -> {
                    if (!spot.where().equals("Inventory")) return "Worn";
                    if (held.gear()) return "With you";
                }
                default -> { }
            }
        }
        if (spare) return "";
        var used = known.age().apply(held).used().filter(days -> days <= RECENT);
        return used.map(days -> days == 0 ? "Used today" : "Last used " + days + (days == 1 ? " day" : " days") + " of playing ago").orElse("");
    }

    /** What makes a thing more than its price, for this player or for a collector. Empty for most. */
    private String doubt(Held held) {
        var item = held.item().orElse(held.words());
        String id = held.id(), type = item.type();
        if (COLLECTED.contains(id) || type.contains("COSMETIC") || type.endsWith("DYE") || type.endsWith("MEMENTO")
                || item.attribute("edition").isPresent()) return "A collector's item";
        if (color(item)) return "Unusual color";
        if (item.attribute("dye_item").isPresent() || item.attribute("skin").isPresent()) return "Dyed or with a skin";
        for (String part : SEASONAL) if (id.contains(part)) return "For an event";
        if (id.contains("_GENERATOR_")) return "A minion you could place";
        if (known.coop() && held.spots().stream().anyMatch(Spot::chest)) return "May be a partner's";
        return "";
    }

    private boolean color(SkyblockItem item) {
        var rgb = item.number("dyed_color");
        return rgb.isPresent() && ColorVerdict.classify(item.id(), rgb.get().intValue() & 0xFFFFFF, item.attribute("dye_item").isPresent(),
                known.upgrades().defaultColor(item.id()), Optional.empty(), known.upgrades()::defaultColor).unusual();
    }

    private Verdict pet(Held held, boolean spare) {
        // A chest can identify a trained pet by level. Its held item is still unknown.
        var entry = held.spots().getFirst().entry();
        String key = entry == null ? held.key() : entry.copyKey();
        var bin = npc ? OptionalDouble.empty() : known.prices().lowestBin(key);
        double coins = bin.isEmpty() ? 0 : known.fees().afterBin(bin.getAsDouble()) * held.count();
        var facts = bin.isEmpty() ? List.<String[]>of() : List.<String[]>of(fact(key.equals(held.key()) ? "Lowest BIN, any level" : "Lowest BIN at this level", bin.getAsDouble()));
        return new Verdict(spare && coins > 0 ? Group.LIST : npc ? Group.KEEP : Group.CHECK,
                spare ? "You don't need it" : "A pet: price by its level", coins, facts);
    }

    // Gear: weapons, armor, equipment, accessories, tools and whatever else has an id of its own.

    private Verdict gear(Held held, boolean spare, String doubt) {
        var entry = held.spots().getFirst().entry();
        if (entry != null && entry.upgrades() != null) {
            if (npc || !known.upgrades().auctionable(held.id()).orElse(true)) return keep(held, "Can't be auctioned");
            // A resale estimate does not preserve attributes, salvage or Museum eligibility.
            var bin = known.prices().lowestBin(held.key());
            var upgrades = entry.upgrades();
            var facts = new ArrayList<String[]>();
            bin.ifPresent(value -> facts.add(fact("Lowest BIN", value)));
            if (upgrades.coins() > 0) facts.add(fact("Upgrades", upgrades.coins()));
            String why = !doubt.isEmpty() ? doubt : bin.isEmpty() || upgrades.missing() > 0
                    ? "Missing prices" : upgrades.coins() > 0 ? "Upgraded" : "Check this copy";
            double coins = bin.isEmpty() ? 0 : known.fees().afterBin(bin.getAsDouble() + upgrades.coins()) * held.count();
            return new Verdict(Group.CHECK, why, coins, List.copyOf(facts));
        }
        if (held.item().isEmpty()) return unread(held);
        var item = held.item().get();
        var sale = sale(held, item);
        if (!spare && doubt.isEmpty()) doubt = personal(held, item);
        if (!doubt.isEmpty()) return sale.to(npc ? Group.KEEP : Group.CHECK, doubt);
        var museum = museum(held);
        if (museum.isPresent()) return museum.get();
        String why = spareReason(held, item, spare);
        if (sale.group() != Group.CHECK) {
            var altar = altar(held, item, why, sale.coins());
            if (altar.isPresent()) return altar.get();
        }
        var salvage = salvage(item, npc || sale.coins() <= 0 ? sale.coins() : Math.max(sale.coins(), usual(item)), sale.coins(), why);
        if (salvage.isPresent()) return salvage.get();
        if (npc) return sale.to(Group.KEEP, "Can't be bought back");
        if (sale.coins() <= 0) return sale;
        if (sale.group() != Group.LIST) return spare && sale.group() == Group.CHECK ? sale.to(Group.LIST, "Check the price: " + sale.reason()) : sale;
        if (why.isEmpty()) return sale.to(Group.CHECK, "No use seen yet");
        if (known.needs() == null || !known.needs().wants(item)) return sale.to(Group.LIST, why);
        var facts = new ArrayList<>(sale.facts());
        facts.add(new String[] {"Museum", "Missing there. Donated, it can't be sold"});
        return new Verdict(Group.LIST, why, sale.coins(), facts);
    }

    private String spareReason(Held held, SkyblockItem item, boolean spare) {
        if (spare) return "You don't need it";
        if (twice(held, item)) return "You have another one";
        long watched = known.age().apply(held).watched();
        return watched >= WATCHED ? "Not used in " + watched + " days of playing" : "";
    }

    /** A spare flag alone cannot waive protections for an irreversible sacrifice. */
    private Optional<Verdict> altar(Held held, SkyblockItem item, String why, double listing) {
        if (npc || why.isEmpty() || DraconicAltar.essence(item.id()) == 0 || held.count() != 1
                || item.attribute("donated_museum").isPresent() || !item.unlockedGemSlots().isEmpty()
                || item.reforge().isPresent() || !item.enchantments().isEmpty()
                || !inUse(held, false).isEmpty() || !doubt(held).isEmpty() || !personal(held, item).isEmpty()
                || known.needs() != null && known.needs().wants(item)) return Optional.empty();
        // Only the small pieces have an NPC fallback when no listing is known.
        if (listing <= 0 && !DraconicAltar.small(item.id())) return Optional.empty();
        double sale = Math.max(listing, known.prices().npcSell(item.id()).orElse(0));
        double coins = DraconicAltar.proceeds(item.id(), known.prices(), known.fees());
        if (!Double.isFinite(sale) || sale <= 0 || coins <= sale) return Optional.empty();
        return Optional.of(new Verdict(Group.ALTAR, why, coins, List.of(
                fact("Dragon Essence after tax", coins), fact("Sold instead", sale))));
    }

    /** Its lowest BIN could be far too low: what was put into it is not known. So it stays the player's call. */
    private Verdict unread(Held held) {
        boolean chest = held.spots().stream().anyMatch(Spot::chest);
        var bin = npc ? OptionalDouble.empty() : known.prices().lowestBin(held.key());
        return new Verdict(npc ? Group.KEEP : Group.CHECK, chest ? "Reopen the chest to check upgrades"
                : "Open " + held.spots().getFirst().place().label() + " once more",
                bin.isEmpty() ? 0 : known.fees().afterBin(bin.getAsDouble()) * held.count(),
                bin.isEmpty() ? List.of() : List.<String[]>of(fact("Lowest BIN, any copy", bin.getAsDouble())));
    }

    /** The sale by itself: LIST with a firm price, CHECK with a weak one, KEEP when it cannot be sold. */
    private Verdict sale(Held held, SkyblockItem item) {
        if (npc) return new Verdict(Group.KEEP, "", worth(held).orElse(0), List.of());
        if (known.upgrades().auctionable(held.id()).filter(can -> !can).isPresent()) {
            return new Verdict(Group.KEEP, "Can't be auctioned", 0, List.of());
        }
        var price = ListingPrice.of(item, known.prices(), known.upgrades());
        if (price.ask().isEmpty()) return new Verdict(Group.KEEP, "No price known", 0, List.of());
        double ask = price.ask().getAsDouble();
        var facts = new ArrayList<String[]>();
        ListingPrice.words(price.key()).ifPresent(words -> facts.add(new String[] {"Like yours", words}));
        facts.add(fact("Lowest BIN", price.lowest().orElse(ask)));
        if (price.basis() != ListingPrice.Basis.LOWEST) facts.add(fact("With its upgrades", ask));
        String plain = known.prices().exactKey(item);
        var usual = usual(price.key()).or(() -> usual(plain));
        usual.ifPresent(coins -> facts.add(fact("Usual price", coins)));
        double left = known.fees().afterBin(ask);
        facts.add(fact("You keep", left));
        int listed = known.prices().cleanBin(plain).map(Prices.CleanBin::listings).orElse(0);
        String weak = usual.isEmpty() && listed < LISTINGS ? "Hardly any for sale"
                : usual(price.key()).filter(coins -> ask > coins * JUMP && price.basis() == ListingPrice.Basis.LOWEST).isPresent()
                        ? "Price far above usual" : usual.filter(coins -> coins > ask * JUMP).isPresent() ? "Price far below usual" : "";
        return new Verdict(weak.isEmpty() ? Group.LIST : Group.CHECK, weak, left * held.count(), List.copyOf(facts));
    }

    private Optional<Double> usual(String key) {
        var usual = known.prices().averageBin(key, 3);
        if (usual.isEmpty()) usual = known.prices().averageBin(key, 1);
        return usual.isPresent() && usual.getAsDouble() > 0 ? Optional.of(usual.getAsDouble()) : Optional.empty();
    }

    /** What copies like it mostly cost, 0 when nobody knows. */
    private double usual(SkyblockItem item) {
        return usual(known.prices().upgradedKey(item)).or(() -> usual(known.prices().exactKey(item))).orElse(0.0);
    }

    /** What speaks for a use nobody has seen: upgrades, a job, a set. */
    private String personal(Held held, SkyblockItem item) {
        String kind = GearFacts.kind(item);
        if (kind.equals("accessory")) return accessory(held, item);
        String upgrades = upgrades(item);
        if (!upgrades.isEmpty()) return upgrades;
        if (kind.isEmpty()) return "Not clear what you use it for";
        // The best roll or a shiny one: SalvageVerdict knows what makes a drop special.
        var drop = SalvageVerdict.judge(item, OptionalDouble.empty(), known.salvage());
        if (drop.isPresent() && drop.get().kind() == SalvageVerdict.Kind.KEEP) return capital(drop.get().reason());
        if (twice(held, item)) return "";
        String job = ReforgeJobs.job(item);
        if (!job.isEmpty() && !job.equals("damage")) return "For " + job;
        var stats = ReforgeJobs.own(item);
        if (stats.containsKey("Magic Find") || stats.containsKey("Pet Luck")) return "Has Magic Find";
        if (armorSet(held).filter(set -> sets.get(set).size() >= SET).isPresent()) return "Part of a set you have";
        return "";
    }

    private String accessory(Held held, SkyblockItem item) {
        if (known.bag() == null) return "Open your Accessory Bag first";
        var chains = AccessoryChains.bundled();
        boolean covered = known.bag().contains(held.id()) || chains.higher(held.id()).stream().anyMatch(known.bag()::contains);
        if (!covered) return "Not in your Accessory Bag";
        return upgrades(item);
    }

    /** What somebody put into it, in a few words. A fresh dungeon drop has a reforge and books up to V of its own. */
    private String upgrades(SkyblockItem item) {
        boolean fresh = SalvageVerdict.gear(item) && item.attribute("baseStatBoostPercentage").isPresent();
        if (item.stars() > 0) return "Upgraded: " + item.stars() + (item.stars() == 1 ? " star" : " stars");
        if (item.recombobulated()) return "Upgraded: recombobulated";
        if (item.hotPotatoBooks() > 0 || item.artOfWar() || !item.gems().isEmpty() || item.enchantments().entrySet().stream()
                .anyMatch(e -> !fresh || e.getValue() > 5 || e.getKey().startsWith("ultimate_"))
                || !fresh && item.reforge().isPresent()
                || UpgradeParts.of(item, known.prices()).parts().stream().anyMatch(part -> !part.group().equals("reforge"))) return "Upgraded";
        return "";
    }

    private boolean worked(Held held) {
        return held.item().map(item -> !upgrades(item).isEmpty()).orElse(true);
    }

    /**
     * Whether a better or equal copy stays. Never for weapons: two of them are a swap. Of equal ones the first stays.
     * Only among copies whose upgrades are known.
     */
    private boolean twice(Held held, SkyblockItem item) {
        String kind = GearFacts.kind(item);
        if (kind.isEmpty() || kind.equals("sword") || kind.equals("bow") || !upgrades(item).isEmpty()) return false;
        boolean before = true;
        for (var other : copies.getOrDefault(plainId(held), List.of())) {
            if (other == held) {
                before = false;
                continue;
            }
            if (known.said().apply(other).filter(Said.SPARE::equals).isPresent()) continue;
            if (before || worked(other) || !inUse(other, false).isEmpty()) return true;
        }
        return false;
    }

    /** @param value what it is worth when nobody asks an odd price, {@code coins} what a sale leaves now */
    private Optional<Verdict> salvage(SkyblockItem item, double value, double coins, String why) {
        if (!known.upgrades().salvageable(item.id())) return Optional.empty();
        // A drop without a price is no cheap drop. Without a market of their own, what others pay still tells a rare one.
        var worth = npc ? known.prices().value(item) : value > 0 ? OptionalDouble.of(value) : OptionalDouble.empty();
        if (npc && worth.isPresent()) worth = OptionalDouble.of(Math.max(worth.getAsDouble(), usual(item)));
        boolean drop = item.attribute("baseStatBoostPercentage").isPresent();
        if (!drop && why.isEmpty()) return Optional.empty();
        return SalvageVerdict.judge(item, worth, known.salvage()).filter(verdict -> verdict.kind() == SalvageVerdict.Kind.SAFE)
                .map(verdict -> npc && why.isEmpty() ? new Verdict(Group.CHECK, "A plain drop, no use seen yet", 0, List.of())
                        : new Verdict(Group.SALVAGE, why.isEmpty() ? "A plain drop" : why, 0, coins > 0 && !npc
                        ? List.<String[]>of(fact("Sold you keep", coins)) : List.of()));
    }

    /** Donating makes a piece soulbound, so what it would sell for is given up. */
    private Optional<Verdict> museum(Held held) {
        if (known.needs() == null || held.item().isEmpty() || !known.needs().wants(held.item().get())) return Optional.empty();
        var chains = known.needs().chains();
        String base = chains.base(held.id());
        // It takes one: another copy that can go there as well does.
        var one = pieces.getOrDefault(base, List.of()).stream().filter(this::spareCopy).min(Comparator.comparing((Held copy) -> !bound(copy)));
        if (one.isPresent() && one.get() != held) return Optional.empty();
        for (String key : chains.keys(held.id())) {
            var entry = chains.entries.get(key);
            if (entry.special() || entry.xp() <= 0 || !known.needs().pieces().contains(base)) continue;
            // A set goes in as a whole.
            var set = new ArrayList<Held>();
            for (String piece : entry.pieces()) (piece.equals(base) ? Optional.of(held) : free(piece)).ifPresent(set::add);
            if (set.size() < entry.pieces().size()) continue;
            boolean whole = set.size() > 1;
            double resale = 0;
            boolean priced = true;
            for (var piece : set) {
                double each = resale(piece);
                priced &= each >= 0;
                resale += Math.max(0, each);
            }
            if (known.museumLimit() > 0 && resale >= known.museumLimit()) continue;
            var facts = new ArrayList<String[]>();
            facts.add(new String[] {"Museum", "+" + entry.xp() + " XP" + (whole ? " for the set" : "")});
            if (!priced) return Optional.of(new Verdict(Group.CHECK, "Museum misses it, price not known", 0, facts));
            if (resale > 0) facts.add(fact(whole ? "The set sold" : "Sold you get", resale));
            return Optional.of(new Verdict(Group.DONATE, "Missing in your Museum", 0, facts));
        }
        return Optional.empty();
    }

    private boolean bound(Held held) { return held.bound() || known.upgrades().soulbound(held.id()).isPresent(); }

    /** What a piece would sell for, 0 when nobody can buy it, below 0 when it could be sold but has no price. */
    private double resale(Held held) {
        if (npc || bound(held) || !known.upgrades().auctionable(held.id()).orElse(true)) return 0;
        var item = held.item().orElseThrow();
        double coins = MuseumTooltip.resale(item, known.prices(), known.upgrades());
        return coins > 0 ? Math.max(coins, usual(item)) : -1;
    }

    /** Not in use, not kept, nothing put into it and nothing special about it. */
    private boolean idle(Held held) {
        boolean spare = known.said().apply(held).filter(Said.SPARE::equals).isPresent();
        return held.item().isPresent() && (spare || !worked(held) && doubt(held).isEmpty()) && inUse(held, spare).isEmpty()
                && known.said().apply(held).filter(Said.KEEP::equals).isEmpty();
    }

    /** Whether {@link #judge} comes as far as the Museum with it. */
    private boolean spareCopy(Held held) {
        return idle(held) && (bound(held) || known.said().apply(held).isPresent() || personal(held, held.item().orElseThrow()).isEmpty());
    }

    /** A piece of a set that is there to give away with the others, a bound one first. */
    private Optional<Held> free(String piece) {
        return pieces.getOrDefault(piece, List.of()).stream().filter(this::idle).min(Comparator.comparing((Held copy) -> !bound(copy)));
    }

    // Stacks: materials, books, consumables.

    private Verdict stack(Held held, boolean spare, String doubt) {
        var prices = known.prices();
        long count = held.count();
        if (!spare && (held.id().equals("ATTRIBUTE_SHARD") || held.key().startsWith("SHARD_") || held.in(Kind.HUNTING_BOX))) {
            doubt = "For attributes and fusions";
        }
        if (!spare && KitSort.belongs(held.words())) return keep(held, "You use it up");
        var each = prices.npcSell(held.id());
        if (npc) {
            boolean junk = SalvageVerdict.junk(held.words()) && doubt.isEmpty();
            double coins = each.orElse(0) * count;
            return coins > 0 && (spare || junk) ? new Verdict(Group.NPC, spare ? "You don't need it" : "Dungeon loot", coins, List.<String[]>of(fact("NPC pays", coins)))
                    : new Verdict(Group.KEEP, "Can't be bought back", coins, List.of());
        }
        var sell = prices.bazaarSell(held.key());
        if (sell.isEmpty()) return unlisted(held, spare, doubt, each);
        var buy = prices.bazaarBuy(held.key());
        var book = prices.bazaarBook(held.key());
        boolean moves = book.map(b -> b.instantBuysWeek() >= Math.max(10, count)).orElse(true);
        double tax = known.fees().bazaar();
        var quote = SellQuote.quote(moves ? buy : OptionalDouble.empty(), sell, each, count, tax, known.minGain());
        double now = sell.getAsDouble() * (1 - tax) * count;
        double coins = quote.map(SellQuote::total).orElse(now);
        String best = quote.map(SellQuote::best).orElse(SellQuote.INSTANT);
        var facts = new ArrayList<String[]>();
        facts.add(fact("Instant sell", now));
        quote.ifPresent(q -> {
            if (q.offer().isPresent()) facts.add(fact("Sell offer", q.offer().getAsDouble()));
            if (q.npc().isPresent()) facts.add(fact("NPC", q.npc().getAsDouble()));
        });
        var group = best.equals(SellQuote.NPC) ? Group.NPC : Group.BAZAAR;
        var sale = new Verdict(group, spare ? "You don't need it" : best.equals(SellQuote.OFFER) ? "As a sell offer"
                : best.equals(SellQuote.NPC) ? "An NPC pays more" : "Instant sell", coins, List.copyOf(facts));
        if (!doubt.isEmpty()) return sale.to(Group.CHECK, doubt);
        if (spare) return sale;
        double loss = buy.orElse(0) * count - coins;
        if (loss > SMALL_LOSS && loss > coins * SPREAD) return sale.to(Group.CHECK, "Buying it back costs " + Format.coins(loss) + " more");
        if (book.isPresent() && book.get().instantSellsWeek() + book.get().instantBuysWeek() < count) return sale.to(Group.CHECK, "Few buyers for so many");
        return sale;
    }

    private Verdict unlisted(Held held, boolean spare, String doubt, OptionalDouble each) {
        boolean junk = SalvageVerdict.junk(held.words());
        double npcCoins = each.orElse(0) * held.count();
        var bin = known.prices().lowestBin(held.key());
        // Without its lore it may be gear, and nobody knows with what on it.
        if (bin.isPresent() && held.words().lore().isEmpty() && !held.in(Kind.SACKS)) return unread(held);
        if (bin.isPresent() && known.upgrades().auctionable(held.id()).orElse(true)) {
            double coins = known.fees().afterBin(bin.getAsDouble()) * held.count();
            return new Verdict(spare ? Group.LIST : Group.CHECK, spare ? "You don't need it" : doubt.isEmpty() ? "Only on the Auction House" : doubt,
                    coins, List.<String[]>of(fact("Lowest BIN", bin.getAsDouble())));
        }
        if (npcCoins <= 0) return new Verdict(Group.KEEP, "No price known", 0, List.of());
        return new Verdict(spare || junk && doubt.isEmpty() ? Group.NPC : Group.CHECK, spare ? "You don't need it" : !doubt.isEmpty() ? doubt
                : junk ? "Dungeon loot" : "Only an NPC buys it", npcCoins, List.<String[]>of(fact("NPC pays", npcCoins)));
    }

    private static String[] fact(String label, double coins) {
        return new String[] {label, Format.coins(coins)};
    }

    private static String capital(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
