package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

final class GeorgeOffer {
    private static final TitleMatch TITLE = new TitleMatch(GeorgePatterns.TITLE);
    record Read(String petKey, long coins) {
    }

    private GeorgeOffer() {
    }

    static boolean matches(Menu menu) {
        return TITLE.test(menu.title());
    }

    static Optional<Read> read(MenuContents contents) {
        var menu = contents.menu().filter(GeorgeOffer::matches);
        if (menu.isEmpty()) return Optional.empty();
        SkyblockItem offered = null;
        Set<Long> amounts = new HashSet<>();
        for (var item : contents.items()) {
            if (item.pet().isPresent()) {
                if (offered != null) return Optional.empty();
                offered = item;
            } else {
                collect(amounts, item.name(), item.lore());
            }
        }
        if (offered == null) return Optional.empty();
        // ItemBridge omits plain menu buttons. Their text still exists in the menu snapshot.
        for (var slot : menu.get().items()) {
            if (slot.skyblockId().isEmpty()) collect(amounts, slot.name(), slot.lore());
        }
        if (amounts.size() != 1) return Optional.empty();
        long coins = amounts.iterator().next();
        var pet = offered.pet().orElseThrow();
        if (!GeorgeBook.valid(coins) || pet.type().isBlank() || pet.tier().ordinal() > 5) return Optional.empty();
        return Optional.of(new Read(pet.type() + ";" + pet.tier().ordinal(), coins));
    }

    private static void collect(Set<Long> amounts, String name, List<String> lore) {
        collect(amounts, name);
        for (String line : lore) collect(amounts, line);
    }

    private static void collect(Set<Long> amounts, String line) {
        var match = GeorgePatterns.OFFER.compiled().matcher(line);
        if (!match.matches()) return;
        String number = match.group("coins").replace(",", "");
        int places = switch (Character.toLowerCase(number.charAt(number.length() - 1))) {
            case 'k' -> 3;
            case 'm' -> 6;
            default -> 0;
        };
        if (places > 0) number = number.substring(0, number.length() - 1);
        try {
            amounts.add(new BigDecimal(number).movePointRight(places).longValueExact());
        } catch (ArithmeticException | NumberFormatException ignored) {
            amounts.add(0L); // Invalidate the entire read, even alongside a plausible amount.
        }
    }
}
