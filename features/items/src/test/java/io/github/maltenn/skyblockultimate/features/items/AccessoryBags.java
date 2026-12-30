package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.AccessoryBag.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.*;
import java.util.*;

/** Accessory Bags of players at different points of the game. */
final class AccessoryBags {
    record Player(AccessoryBook book, PlayerProgress progress, OptionalLong hotm) {}

    private AccessoryBags() {}

    static Map<String, Player> all(Prices prices, ItemUpgrades items, java.nio.file.Path folder) {
        var result = new LinkedHashMap<String, Player>();
        var none = new PlayerProgress(Map.of(), Set.of("Farming", "Mining", "Combat", "Foraging", "Fishing", "Rift"), Map.of("Zombie", 0, "Spider", 0, "Wolf", 0, "Enderman", 0, "Blaze", 0, "Vampire", 0));
        result.put("early", new Player(book(prices, items, List.of("ZOMBIE_TALISMAN", "SPEED_TALISMAN", "VACCINE_TALISMAN")), none, OptionalLong.of(0)));
        var some = new HashMap<String, PlayerProgress.Collection>();
        for (var c : List.of("Cobblestone", "Iron Ingot", "Gold Ingot", "Redstone Dust", "Rotten Flesh", "Bone", "Raw Cod", "Lapis Lazuli", "Emerald", "Ender Pearl", "Spider Eye", "String")) some.put(c, new PlayerProgress.Collection(7, 50000));
        result.put("middle", new Player(book(prices, items, List.of("ZOMBIE_RING", "SPEED_RING", "VACCINE_ARTIFACT", "FEATHER_RING", "SEA_CREATURE_TALISMAN",
                "WOLF_TALISMAN", "HASTE_RING", "INTIMIDATION_RING", "SPIDER_RING", "BAT_RING", "RED_CLAW_TALISMAN", "HUNTER_TALISMAN*", "SCAVENGER_TALISMAN*", "PIGGY_BANK", "MINE_TALISMAN", "FARMING_TALISMAN", "WOOD_TALISMAN", "SKELETON_TALISMAN", "FIRE_TALISMAN", "PERSONAL_COMPACTOR_4000")),
                new PlayerProgress(some, none.categories(), Map.of("Zombie", 5, "Spider", 4, "Wolf", 3, "Enderman", 1, "Blaze", 0)), OptionalLong.of(4)));
        result.put("late", recorded(prices, folder));
        result.put("unread", new Player(book(prices, items, List.of("ZOMBIE_RING")), PlayerProgress.NONE, OptionalLong.empty()));
        return result;
    }

    /** Six pages of a real bag with the collections read in the same session, from our live recording. */
    static Player recorded(Prices prices, java.nio.file.Path folder) {
        var game = ReplayHarness.withServices(folder, java.time.InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(ItemUpgrades.class, AccessoryAdviceTest.ITEMS);
        game.warp("mini1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        var book = new AccessoryBook();
        var progress = PlayerProgress.NONE;
        for (var timed : Recording.read(java.nio.file.Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz")).facts()) {
            if (!(timed.fact() instanceof Facts.MenuOpened) && !(timed.fact() instanceof Facts.MenuContents)) continue;
            game.accept(timed.fact());
            var seen = game.session().values().get(PlayerProgress.VALUE);
            if (seen.isPresent()) progress = seen.get();
            if (!(timed.fact() instanceof Facts.MenuContents contents)) continue;
            var menu = game.kernel().services().get(SkyblockState.class).menu().filter(open -> open.type().equals("accessory_bag"));
            if (menu.isEmpty()) continue;
            var stacks = contents.items().stream().filter(item -> item.skyblockId() != null)
                    .map(item -> new SkyblockItem(item.skyblockId(), Optional.empty(), item.name().plain(),
                            item.lore().stream().map(GameText::plain).toList(), 1, rarity(item.lore().stream().map(GameText::plain).toList()),
                            "ACCESSORY", item.name().plain().indexOf(0xE068) >= 0, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of())).toList();
            book.put(AccessoryBag.read(menu.get(), new MenuContents(menu, stacks), prices), timed.tick());
        }
        return new Player(book, progress, OptionalLong.of(7));
    }

    private static Optional<Rarity> rarity(List<String> lore) {
        for (var rarity : List.of(Rarity.MYTHIC, Rarity.LEGENDARY, Rarity.EPIC, Rarity.RARE, Rarity.UNCOMMON, Rarity.COMMON, Rarity.SPECIAL)) {
            if (lore.stream().anyMatch(line -> line.matches(".*\\b" + rarity.name() + "\\b.*(ACCESSORY|HATCESSORY).*"))) return Optional.of(rarity);
        }
        return Optional.empty();
    }

    /** One page with these, and a dye for every other family that Hypixel's list knows. */
    static AccessoryBook book(Prices prices, ItemUpgrades items, List<String> ids) {
        var chains = AccessoryChains.bundled();
        var owned = new ArrayList<Owned>();
        var seen = new HashSet<String>();
        int slot = 9;
        for (String raw : ids) {
            String id = raw.replace("*", "");
            seen.addAll(chains.family(id));
            var tier = items.facts(id).flatMap(CatalogFacts::tier).orElse(Rarity.COMMON);
            var rarity = raw.endsWith("*") ? Rarity.values()[tier.ordinal() + 1] : tier;
            owned.add(new Owned(slot++, id, Optional.of(rarity), raw.endsWith("*"), AccessoryPower.of(rarity, id).orElse(0), false, "Next tier"));
        }
        var missing = new ArrayList<Missing>();
        for (String id : new TreeSet<>(prices.itemNames().keySet())) {
            var facts = items.facts(id).orElse(null);
            if (facts == null || !facts.category().equals("ACCESSORY") || !seen.add(id)) continue;
            if (facts.origin().filter("RIFT"::equals).isPresent() && !facts.riftTransferable()) continue;
            if (!chains.previous(id).isEmpty() && Collections.disjoint(seen, Set.of())) continue;
            seen.addAll(chains.family(id));
            missing.add(new Missing(slot++, prices.nameForId(id).orElse(id), id, "", items.source(id).orElse("?")));
        }
        var book = new AccessoryBook();
        book.put(new Page(owned, missing, Optional.of(new Slots(ids.size(), 60)), 1, 1, ""), 1);
        return book;
    }
}
