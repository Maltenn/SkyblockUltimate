package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/** The pets George still wants for the last Taming levels, as his menu lists them. */
record GeorgeWanted(List<Pet> pets, boolean market) {
    static final GeorgeWanted NONE = new GeorgeWanted(List.of(), false);

    /**
     * @param coins the lowest price in that rarity, 0 when nobody sells one
     * @param below the price one rarity lower when that is cheaper, for a trip to Kat, else 0
     */
    record Pet(String name, String type, Rarity tier, boolean owned, long coins, long below) {
        String label() {
            return title(tier) + " " + name;
        }

        String key() {
            return type + ";" + tier.ordinal();
        }
    }

    private static String title(Rarity tier) {
        String name = tier.name();
        return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
    }

    /** The list stands in the lore of one button. Pets have an ability text of their own and are skipped. */
    static GeorgeWanted read(Menu menu, Collection<PetInfo> carried, Prices prices) {
        boolean market = prices.valuation() == Valuation.MARKET;
        for (var slot : menu.items()) {
            if (slot.skyblockId().isPresent()) continue;
            var pets = new ArrayList<Pet>();
            for (String line : slot.lore()) {
                var match = GeorgePatterns.WANTED.compiled().matcher(line);
                if (!match.matches()) continue;
                var tier = Rarity.parse(match.group("tier"));
                if (tier.isPresent()) pets.add(pet(match.group("pet").strip(), tier.get(), carried, prices, market));
            }
            if (!pets.isEmpty()) {
                pets.sort(Comparator.comparing(Pet::owned).reversed()
                        .thenComparing(p -> p.coins() == 0 ? Long.MAX_VALUE : p.coins()));
                return new GeorgeWanted(List.copyOf(pets), market);
            }
        }
        return NONE;
    }

    private static Pet pet(String name, Rarity tier, Collection<PetInfo> carried, Prices prices, boolean market) {
        String type = name.equalsIgnoreCase("T-Rex") ? "TYRANNOSAURUS"
                : name.toUpperCase(Locale.ROOT).replace(' ', '_');
        boolean owned = carried.stream().anyMatch(p -> p.type().equals(type) && p.tier() == tier);
        long coins = market ? coins(prices.lowestBin(type + ";" + tier.ordinal())) : 0;
        long below = market && tier.ordinal() > 0 ? coins(prices.lowestBin(type + ";" + (tier.ordinal() - 1))) : 0;
        return new Pet(name, type, tier, owned, coins, below > 0 && (coins == 0 || below < coins) ? below : 0);
    }

    private static long coins(OptionalDouble price) {
        return Math.round(price.orElse(0));
    }

    /** What the missing ones cost at once; those without a price are not in it. */
    long cost() {
        return pets.stream().filter(p -> !p.owned()).mapToLong(Pet::coins).sum();
    }

    private boolean partial() {
        return pets.stream().anyMatch(p -> !p.owned() && p.coins() == 0);
    }

    void show(List<Element> rows, Map<Element, PanelPart> parts) {
        if (pets.isEmpty()) return;
        long cost = cost();
        rows.add(Ui.header("For Taming 60", cost > 0 ? Ui.value((partial() ? "from " : "") + Format.coins(cost))
                : Element.EMPTY));
        for (Pet pet : pets) {
            String value = pet.owned() ? "Owned" : pet.coins() > 0 ? Format.coins(pet.coins()) : market ? "None sold" : "";
            Element row = Ui.row(pet.label(), value, pet.owned() ? Tone.SUCCESS : Tone.NEUTRAL);
            rows.add(row);
            if (pet.owned() || !market) continue;
            var lore = new ArrayList<String>();
            if (pet.below() > 0) {
                lore.add(title(Rarity.values()[pet.tier().ordinal() - 1]) + " costs " + Format.coins(pet.below()) + ", then Kat");
            }
            lore.add("Click to search auctions");
            parts.put(row, new PanelPart(Optional.of(new ItemTip("minecraft:player_head", pet.label(), List.copyOf(lore))),
                    Optional.of(new MenuButton("george_search", "Search auctions", "minecraft:player_head",
                            "ahs ] " + pet.name(), MenuButtons.State.NORMAL, false))));
        }
    }
}
