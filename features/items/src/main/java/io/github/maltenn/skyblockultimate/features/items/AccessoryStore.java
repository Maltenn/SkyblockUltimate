package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

/**
 * The Accessory Bag as it was last seen, kept per profile, and the {@linkplain AccessorySteps steps} to more Accessory
 * Power that follow from it, the prices and what the player has unlocked. The accessory helper, its page and whoever
 * else counts Accessory Power join it, so it does not end with one of them. The steps are only worked out when asked for.
 */
final class AccessoryStore implements Feature, AccessoryPage.Source {
    static final SharedReading<AccessoryStore> READING = new SharedReading<>(AccessoryStore::new);
    /** Named after the feature that first kept the bag. */
    static final Id TRACKER = Id.of("items.accessories");
    static final ValueKey<Long> AP = ValueKey.of("accessory.magical_power", Long.class);
    private static final ValueKey<Long> MOUNTAIN = ValueKey.of("mining.hotm_tier", Long.class);

    private Values values;
    private Settings settings;
    private Prices prices;
    private Recipes recipes;
    private ItemUpgrades items;
    private InstantSource clock;
    private Tracker tracker;
    private ValuePublisher<KeptItems> kept;
    private AccessoryBook book = new AccessoryBook();
    private String profile;
    private MenuContents last;
    private int page;
    private AccessorySteps steps;
    private long version;
    private long recipesSeen;
    private Valuation mode;

    private AccessoryStore() {}

    static Optional<AccessoryStore> of(Values values) { return READING.running(values).filter(store -> store.items != null); }

    @Override
    public void activate(FeatureContext context) {
        items = ItemValue.upgrades(context);
        if (items == null) return; // Replay environments may omit the platform catalogue.
        ProgressReading.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        recipes = context.service(Recipes.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        kept = context.own(values.publish(KeptItems.ACCESSORIES));
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent() && profile == null) identify(null);
        });
        context.on(ServerChanged.class, event -> last = null);
        context.on(PricesUpdated.class, event -> changed());
        context.own(settings.onChange(Accessories.RECOMB, on -> changed()));
        for (var key : List.of(PlayerProgress.VALUE, MOUNTAIN, BazaarTax.PERCENT, AuctionFees.CLAIM_PERCENT)) {
            context.own(values.observe(key, value -> changed()));
        }
        // Asked for its reading alone: the card beside the bag belongs to the accessory helper.
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents -> {
            read(contents);
            return Element.EMPTY;
        }));
    }

    private void changed() {
        steps = null;
        version++;
    }

    private void identify(String id) {
        var pending = book;
        book = id == null ? new AccessoryBook() : AccessoryBook.restore(tracker);
        if (profile == null && id != null && !pending.pages.isEmpty()) {
            for (var read : pending.pages.values()) book.put(read, pending.readAt);
            book.save(tracker);
        }
        profile = id;
        last = null;
        publish();
    }

    /** Reads the page on screen, once for the same contents. Its number, or 0 when it is no page of the bag. */
    int read(MenuContents contents) {
        var menu = contents.menu().filter(open -> open.type().equals("accessory_bag"));
        if (menu.isEmpty()) {
            last = null;
            return page = 0;
        }
        if (contents.equals(last)) return page;
        last = contents;
        var read = AccessoryBag.read(menu.get(), contents, prices);
        if (read.owned().isEmpty() && read.missing().isEmpty() && read.slots().isEmpty()) return page = 0;
        page = read.page();
        book.put(read, clock.instant().getEpochSecond());
        if (profile != null) book.save(tracker);
        publish();
        return page;
    }

    private void publish() {
        if (profile == null || book.pages.isEmpty()) kept.clear();
        else kept.set(KeptItems.of(book));
        changed();
    }

    @Override public AccessoryBook book() { return book; }
    String profile() { return profile; }

    /** Changes with the bag, the prices and what is unlocked. */
    @Override
    public long version() {
        if (mode != prices.valuation() || recipesSeen != recipes.version()) {
            mode = prices.valuation();
            recipesSeen = recipes.version();
            changed();
        }
        return version;
    }

    @Override
    public AccessorySteps steps() {
        version();
        if (steps == null && !book.pages.isEmpty()) {
            var mountain = values.get(MOUNTAIN).map(OptionalLong::of).orElseGet(OptionalLong::empty);
            var routes = new AccessoryRoutes(prices, recipes, items, values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE),
                    mountain, BazaarTax.points(values), AuctionFees.claimRate(values));
            steps = new AccessorySteps(book, routes, prices, items, settings.get(Accessories.RECOMB));
        }
        return steps;
    }
}
