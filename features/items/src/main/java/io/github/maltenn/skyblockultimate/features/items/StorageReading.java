package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Comparator;

/**
 * Says what lies in the Ender Chest and the backpacks. Net worth, shopping lists and other features count on it, so it
 * does not end with the hover pictures of {@link StoragePreview}: the storage browser joins as well.
 * Everybody who joins opens the {@link StorageStore}, which reads the pages.
 */
final class StorageReading implements Feature {
    static final SharedReading<StorageReading> READING = new SharedReading<>(StorageReading::new);

    private Prices prices;
    private StorageStore store;
    private ValuePublisher<Long> known;
    private ValuePublisher<Long> free;
    private ValuePublisher<Double> base;
    private ValuePublisher<StorageStock> stock;

    private StorageReading() {}

    @Override
    public void activate(FeatureContext context) {
        prices = context.service(Prices.class);
        Values values = context.service(Values.class);
        known = context.own(values.publish(StoragePreview.KNOWN));
        free = context.own(values.publish(StoragePreview.FREE));
        base = context.own(values.publish(StoragePreview.BASE));
        stock = context.own(values.publish(StorageStock.STOCK));
        context.on(PricesUpdated.class, event -> publish());
        store = StorageStore.follow(context, this::publish);
        publish();
    }

    private void publish() {
        if (!store.ready()) {
            known.clear();
            free.clear();
            base.clear();
            stock.clear();
            return;
        }
        // Rift Storage and the vault hold other things than the storage these values describe, so they are left out.
        // Who asks what the player owns gets the vault too.
        var pages = store.pages().stream().filter(page -> page.id().kind().storage()).toList();
        known.set((long) pages.size());
        free.set(pages.stream().mapToLong(StoragePage::free).sum());
        base.set(pages.stream().mapToDouble(page -> page.value(prices::worthOf).coins()).sum());
        stock.set(new StorageStock(store.pages().stream().filter(page -> page.id().kind() != StorageLayout.Kind.RIFT)
                .sorted(Comparator.comparing(page -> page.id().key()))
                .map(StoragePage::stock).toList()));
    }
}
