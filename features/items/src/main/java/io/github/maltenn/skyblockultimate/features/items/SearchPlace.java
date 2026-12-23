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

    private static final TitleMatch AUCTION_TITLE = new TitleMatch(SEARCH_TITLE);
    private static final TitleMatch BAZAAR_TITLE = new TitleMatch(SearchPatterns.BAZAAR_TITLE);
    private static final TitleMatch MUSEUM_TITLE = new TitleMatch(SearchPatterns.MUSEUM_TITLE);

    final String label;
    final Setting<String> recent;

    SearchPlace(String label, Setting<String> recent) {
        this.label = label;
        this.recent = recent;
    }

    static Optional<SearchPlace> of(Menu menu) {
        if (menu.type().equals("auction_house") || menu.type().equals("auctions_browser")
                || AUCTION_TITLE.test(menu.title())) return Optional.of(AUCTION);
        if (menu.type().equals("bazaar_category")
                || BAZAAR_TITLE.test(menu.title())) return Optional.of(BAZAAR);
        if (MUSEUM_TITLE.test(menu.title())) return Optional.of(MUSEUM);
        return Optional.empty();
    }
}
