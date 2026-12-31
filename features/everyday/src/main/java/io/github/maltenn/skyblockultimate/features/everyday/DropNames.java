package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.PetSkills;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/** The full name of a book or pet, and the key it is priced under. */
final class DropNames {
    static final String BOOK = "Enchanted Book";
    private static final String KEY = "ENCHANTMENT_";
    private static final List<String> ROMAN = List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    private DropNames() {}

    static boolean unnamedBook(String item) {
        return item.equalsIgnoreCase(BOOK);
    }

    /** {@code Smite VI} from {@code Enchanted Book (Smite VI)}. */
    static Optional<String> bookTitle(String item) {
        return item.startsWith(BOOK + " (") && item.endsWith(")")
                ? Optional.of(item.substring(BOOK.length() + 2, item.length() - 1).strip()) : Optional.empty();
    }

    /** {@code Smite VI} from {@code ENCHANTMENT_SMITE_6}. */
    static Optional<String> titleOf(String priceKey) {
        int split = priceKey.lastIndexOf('_');
        if (!priceKey.startsWith(KEY) || split <= KEY.length()) return Optional.empty();
        String name = priceKey.substring(KEY.length(), split);
        int level;
        try {
            level = Integer.parseInt(priceKey.substring(split + 1));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        String roman = level >= 1 && level <= ROMAN.size() ? ROMAN.get(level - 1) : Integer.toString(level);
        return Optional.of(ProductNames.enchantmentName(name).replace(" Of ", " of ") + " " + roman);
    }

    /** The key with a price for this drop, or the item's own id. */
    static Optional<String> priceKey(DropLine line, Prices prices) {
        var book = bookTitle(line.item());
        if (book.isPresent()) {
            int split = book.get().lastIndexOf(' ');
            if (split < 0) return Optional.empty();
            String level = book.get().substring(split + 1);
            int roman = ROMAN.indexOf(level);
            String number = "_" + (roman < 0 ? level : Integer.toString(roman + 1));
            String enchant = ProductNames.enchantment(book.get().substring(0, split)).toUpperCase(Locale.ROOT) + number;
            return priced(prices, KEY + enchant, KEY + "ULTIMATE_" + enchant);
        }
        if (line.pet() && line.petRarity().isPresent()) {
            var pet = priced(prices, PetSkills.typeOf(line.petName()) + ";" + line.petRarity().get().ordinal());
            if (pet.isPresent()) return pet;
        }
        return prices.idForName(line.item());
    }

    /** What the drop looks like: an id for the item pictures. */
    static String picture(DropLine line, Optional<String> priceKey) {
        if (line.pet()) return "PET:" + PetSkills.typeOf(line.petName());
        if (line.item().startsWith(BOOK) || bookTitle(line.item()).isPresent()) return "minecraft:enchanted_book";
        return priceKey.orElseGet(() -> id(line.item()));
    }

    private static Optional<String> priced(Prices prices, String... keys) {
        return Stream.of(keys).filter(key -> prices.worthOf(key).isPresent()).findFirst();
    }

    private static String id(String name) {
        return name.toUpperCase(Locale.ROOT).replace("'", "").replaceAll("[^A-Z0-9]+", "_");
    }
}
