package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.AuctionComparePatterns.SEARCH_TITLE;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.Optional;

/** The menus whose search sign takes an item name. */
enum SearchPlace {
    AUCTION("Auctions", AuctionSearch.RECENT),
    BAZAAR("Bazaar", AuctionSearch.RECENT_BAZAAR),
    MUSEUM("Museum", AuctionSearch.RECENT_MUSEUM);

    final String label;
    final Setting<String> recent;

    SearchPlace(String label, Setting<String> recent) {
        this.label = label;
        this.recent = recent;
    }

    static Optional<SearchPlace> of(Menu menu) {
        if (menu.type().equals("auction_house") || menu.type().equals("auctions_browser")
                || SEARCH_TITLE.compiled().matcher(menu.title()).matches()) return Optional.of(AUCTION);
        if (menu.type().equals("bazaar_category")
                || SearchPatterns.BAZAAR_TITLE.compiled().matcher(menu.title()).matches()) return Optional.of(BAZAAR);
        if (SearchPatterns.MUSEUM_TITLE.compiled().matcher(menu.title()).matches()) return Optional.of(MUSEUM);
        return Optional.empty();
    }
}
