package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.link.Links.Link;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

final class HistoryUrls {
    private HistoryUrls() {}

    record Target(String name, String id) {
        Link link() {
            String path = id.isEmpty()
                    ? "api/mod/open/" + URLEncoder.encode(name, StandardCharsets.UTF_8).replace("+", "%20")
                    : "item/" + id;
            return new Link("Coflnet", URI.create("https://sky.coflnet.com/" + path));
        }
    }

    static Optional<Target> resolve(ItemKeyPressed event, String priceKey) {
        if (event.item().isEmpty() && event.name().isEmpty() && event.menuTitle().isPresent()) {
            var match = AuctionComparePatterns.SEARCH_TITLE.compiled().matcher(event.menuTitle().get());
            if (!match.matches()) return Optional.empty();
            String term = match.group("term").replace("\"", "").strip();
            return term.isEmpty() ? Optional.empty() : Optional.of(new Target(term, ""));
        }
        var wiki = WikiTitles.resolve(event, ignored -> Optional.empty());
        if (wiki.isEmpty()) return Optional.empty();
        String name = wiki.get().query();
        var pet = WikiTitles.PET.compiled().matcher(name);
        boolean petIcon = pet.matches();
        if (petIcon) name = pet.group("pet");
        String id = event.item().map(SkyblockItem::id).orElse("").toUpperCase(Locale.ROOT);
        if (id.equals("ENCHANTED_BOOK") && event.item().orElseThrow().enchantments().size() != 1) {
            return Optional.empty();
        }
        var data = event.item().flatMap(SkyblockItem::pet);
        String key = data.map(info -> "PET_" + info.type()).orElseGet(() -> switch (id) {
            case "", "PET", "POTION", "RUNE", "UNIQUE_RUNE" -> "";
            default -> petIcon ? "" : priceKey;
        }).toUpperCase(Locale.ROOT);
        return Optional.of(new Target(name, key.matches("[A-Z0-9_]+") ? key : ""));
    }
}
