package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "dungeons.croesus")
public final class Croesus implements Feature {
    public static final ValueKey<Long> UNCLAIMED = ValueKey.of("dungeon.croesus_unclaimed", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.croesus_capacity_left", Long.class);
    public static final ValueKey<Long> EXPIRY = ValueKey.of("dungeon.croesus_next_expiry_seconds", Long.class);
    public static final Setting<Long> THRESHOLD = Setting.wholeNumber("dungeons.croesus.threshold", 50, 1, 60);
    private CroesusPages pages;
    private CroesusPages.Counts counts;
    private InstantSource clock;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> unclaimed;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> expiry;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        unclaimed = context.own(values.publish(UNCLAIMED));
        left = context.own(values.publish(LEFT));
        expiry = context.own(values.publish(EXPIRY));
        clock = context.service(InstantSource.class);
        pages = new CroesusPages(context.service(Trackers.class).tracker(context.featureId()));
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Prices prices = context.service(Prices.class);
        var rewards = new KuudraRewards(prices);
        context.own(context.service(SlotOverlays.class).addIcons(context.featureId(),
                (name, lore, menu) -> decorate(name, lore, menu, rewards)));
        context.on(PricesUpdated.class, ignored -> rewards.clear());
        context.on(MenuChanged.class, ignored -> rewards.clear());
        context.on(MenuChanged.class, event -> event.menu().filter(Croesus::storage).ifPresent(menu -> {
            pages.observe(menu, now());
            refresh(false);
        }));
        context.own(triggers.listen(Id.of("dungeon.run_finished"), fields -> {
            if (counts != null && now() >= counts.refreshAt()) refresh(false);
            pages.finished(now());
            refresh(true);
        }));
        context.own(values.observe(SkyblockValues.ISLAND, island -> refresh(island.orElse("").equals("dungeon_hub"))));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> refresh(inHub(values))));
        refresh(inHub(values));
        context.scheduler().every(20, () -> {
            long time = now();
            if (time >= counts.refreshAt()) refresh(false);
            else if (counts.unclaimed() > 0) expiry.set(counts.next() - time);
        });
    }

    private static boolean inHub(Values values) {
        return values.get(SkyblockValues.ISLAND).orElse("").equals("dungeon_hub");
    }

    private long now() {
        return clock.instant().getEpochSecond();
    }

    private void refresh(boolean checkpoint) {
        long time = now();
        counts = pages.counts(time);
        unclaimed.set(counts.unclaimed());
        left.set(CroesusPages.LIMIT - counts.stored());
        if (counts.unclaimed() > 0) expiry.set(counts.next() - time);
        else expiry.clear();
        if (pages.warn(counts.stored(), settings.get(THRESHOLD), checkpoint)) {
            triggers.fire(Id.of("dungeon.croesus_near_full"),
                    Map.of("stored", counts.stored(), "unclaimed", counts.unclaimed()));
            alerts.chat("Croesus: " + counts.stored() + "/60 runs stored, " + counts.unclaimed() + " unclaimed.");
        }
    }

    private static boolean storage(Menu menu) {
        return menu.type().equals("croesus") || menu.type().equals("vesuvius");
    }

    static SlotDecoration decorate(ChestProfitLedger.Result row, ChestProfitLedger.Ranking ranking, boolean tint) {
        var highlight = java.util.OptionalInt.empty();
        if (tint && ranking.best() == row) highlight = java.util.OptionalInt.of(0x403adf86);
        else if (tint && ranking.second() == row) highlight = java.util.OptionalInt.of(0x28ffcf55);
        return new SlotDecoration(Optional.of(ChestProfitCard.profit(row)), 0xffffff, highlight);
    }

    static Optional<SlotDecoration> decorate(String name, List<String> lore, Menu menu, Prices prices) {
        return decorate(name, lore, menu, new KuudraRewards(prices));
    }

    private static Optional<SlotDecoration> decorate(String name, List<String> lore, Menu menu, KuudraRewards rewards) {
        if (storage(menu)) return CroesusLore.run(name, lore).map(CroesusLore.Run::decoration);
        if (!menu.type().equals("kuudra_rewards")) return Optional.empty();
        return rewards.mark(lore, menu);
    }
}
