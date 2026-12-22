package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Where the Bazaar key goes for a hovered item. This only answers: the platform sends the one command,
 * for one press of the key by the player.
 */
@RegisterFeature(id = "items.bazaar_key")
public final class BazaarKey implements Feature {
    public static final Id ID = Id.of("items.bazaar_key");
    /** Search the auction house for an item the Bazaar does not sell. */
    public static final Setting<Boolean> AUCTION = Setting.toggle("items.bazaar_key.auction", true);
    private static final int MAX_NAME = 100;

    public enum Kind {
        /** {@code text} is one command without its slash. */
        COMMAND,
        /** This profile cannot buy: show how to make the item instead. {@code text} says why. */
        RECIPE,
        /** Nothing to open; {@code text} says why. */
        MESSAGE,
        /** Not an item. The key does nothing. */
        NONE
    }

    public record Jump(Kind kind, String text) {
        private static final Jump NONE = new Jump(Kind.NONE, "");
    }

    @Override
    public void activate(FeatureContext context) {
        // The platform owns the key and asks resolve() when it is pressed.
    }

    /**
     * @param profileMode Ironman, Stranded or Bingo, empty on a normal profile
     * @param island Hypixel's mode or our island id
     */
    public static Jump resolve(ItemKeyPressed event, Prices prices, String profileMode, String island, boolean auction) {
        String name = WikiTitles.clean(event);
        var order = OrderPatterns.NAME.compiled().matcher(name);
        if (event.item().isEmpty() && order.matches()) name = order.group("product");
        String id = event.item().map(SkyblockItem::id).orElse("");
        if (name.isEmpty() || id.equals("SKYBLOCK_MENU")) return Jump.NONE;

        String key;
        if (id.isEmpty() || id.equals("ATTRIBUTE_SHARD")) {
            key = prices.idForName(name).orElse("");
            // Buttons and headings are no items; a shard's data does not say which one it is.
            if (key.isEmpty() && id.isEmpty()) return Jump.NONE;
        } else {
            key = prices.priceKey(event.item().orElseThrow());
        }
        if (!profileMode.isBlank()) return new Jump(Kind.RECIPE, "No Bazaar on " + profileMode);
        String place = Islands.id(island);
        if (place.equals("dungeon") || place.equals("kuudras_hollow")) return new Jump(Kind.MESSAGE, "Not during a run");
        if (prices.bazaarSell(key).isPresent() || prices.bazaarBuy(key).isPresent()) {
            return command("bz ", id.equals("ENCHANTED_BOOK") ? enchant(event.item().orElseThrow(), name) : title(id, name, prices));
        }
        if (prices.lowestBin(key).isPresent() || prices.averageBin(key, 1).isPresent()) {
            return auction ? command("auctionsearch ", title(id, name, prices)) : new Jump(Kind.MESSAGE, "Not sold at the Bazaar");
        }
        return new Jump(Kind.MESSAGE, prices.bazaarUpdated().isEmpty() ? "Prices are still loading" : "No price for this item");
    }

    private static Jump command(String command, String name) {
        String safe = name.replaceAll("[\\p{Cc}\\p{Zl}\\p{Zp}\\u00a7;&/]", "").strip();
        return safe.isEmpty() || safe.length() > MAX_NAME ? Jump.NONE : new Jump(Kind.COMMAND, command + safe);
    }

    private static String title(String id, String name, Prices prices) {
        var pet = WikiTitles.PET.compiled().matcher(name);
        if (pet.matches()) return pet.group("pet");
        return id.isEmpty() || id.equals("PET") || id.equals("ATTRIBUTE_SHARD") ? name
                : prices.nameForId(id).filter(known -> !known.isBlank()).orElse(name);
    }

    /** The book's own lore line, which spells the enchantment as the Bazaar does; otherwise its id in words. */
    private static String enchant(SkyblockItem book, String name) {
        if (book.enchantments().size() != 1) return name;
        var only = book.enchantments().entrySet().iterator().next();
        String id = only.getKey().toLowerCase(Locale.ROOT);
        String plain = id.startsWith("ultimate_") ? id.substring(9) : id;
        String level = " " + Format.roman(only.getValue());
        for (String raw : book.lore()) {
            String line = raw.strip();
            if (!line.endsWith(level)) continue;
            String letters = letters(line.substring(0, line.length() - level.length()));
            if (letters.equals(letters(id)) || letters.equals(letters(plain))) return line;
        }
        return Arrays.stream(plain.split("_")).filter(word -> !word.isEmpty())
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" ")) + level;
    }

    private static String letters(String text) {
        var out = new StringBuilder();
        for (char c : text.toLowerCase(Locale.ROOT).toCharArray()) {
            if (Character.isLetterOrDigit(c)) out.append(c);
        }
        return out.toString();
    }
}
