package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Map;

/** World-local estimate. The Pest Profit ledger also works when that feature is disabled. */
@RegisterFeature(id = "garden.mantid", islands = {"garden"}, enabledByDefault = false)
public final class Mantid implements Feature {
    public static final Setting<Long> GROUP = Setting.wholeNumber("garden.mantid.group_seconds", 10, 1, 60);
    public static final Setting<Boolean> ALERT = Setting.toggle("garden.mantid.alert", true);
    public static final Setting<Long> LIMIT = Setting.wholeNumber("garden.mantid.alert_stacks", 5, 1, 20);
    public static final Setting<Boolean> SOUND = Setting.toggle("garden.mantid.sound", false).onlyIf(ALERT);
    public static final ValueKey<Long> STACKS = ValueKey.of("garden.mantid_stacks", Long.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("garden.mantid_next_seconds", Long.class);
    public static final ValueKey<Long> COUNT = ValueKey.of("garden.mantid_next_count", Long.class);
    private static final Id ENDING = Id.of("garden.mantid_ending");

    private final ArrayDeque<Long> ends = new ArrayDeque<>(20);
    private PestLedger ledger;
    private long farmUntil, warnAfter;
    private String profile;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private ValuePublisher<Long> stacks, next, count;

    @Override
    public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        clock = ctx.service(InstantSource.class);
        stacks = ctx.own(values.publish(STACKS));
        next = ctx.own(values.publish(NEXT));
        count = ctx.own(values.publish(COUNT));
        profile = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        reset();
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            // The first id comes a moment after landing. Kills until then belong to this profile.
            if (id.isEmpty() || id.get().equals(profile)) return;
            if (profile != null) reset();
            profile = id.get();
        }));
        ctx.on(BlockBroken.class, event -> {
            if (CropBlocks.crop(event.block()).isPresent()) farmUntil = clock.millis() + 60_000;
        });
        ctx.own(ctx.service(ChatPatterns.class).on(ctx.featureId(), PestLootPatterns.LOOT, line -> {
            long now = clock.millis();
            // Even a kill without armor owns its subsequent loot lines.
            if (!ledger.loot(line.group("pest"), line.group("item"), line.number("amount"), now).newKill()
                    || !wearing()) return;
            if (ends.size() == 20) ends.removeFirst();
            ends.addLast(now + 600_000);
            update(now);
        }));
        ctx.scheduler().every(20, () -> {
            if (!ends.isEmpty()) update(clock.millis());
        });
    }

    private void reset() {
        ledger = new PestLedger();
        ends.clear();
        farmUntil = warnAfter = 0;
        update(clock.millis());
    }

    private boolean wearing() {
        for (var slot : Fortune.ARMOR) {
            if (values.get(slot).flatMap(SkyblockItem::reforge).filter("mantid"::equals).isPresent()) return true;
        }
        return false;
    }

    private void update(long now) {
        while (!ends.isEmpty() && ends.getFirst() <= now) ends.removeFirst();
        stacks.set((long) ends.size());
        if (ends.isEmpty()) {
            next.clear();
            count.clear();
            return;
        }
        long first = ends.getFirst();
        long groupEnd = first + settings.get(GROUP) * 1000;
        long grouped = 0;
        long soon = 0;
        long lastSoon = 0;
        for (long end : ends) {
            if (end <= groupEnd) grouped++;
            if (end <= now + 30_000) {
                soon++;
                lastSoon = end;
            }
        }
        count.set(grouped);
        next.set((first - now + 999) / 1000);
        if (soon < settings.get(LIMIT) || now >= farmUntil || now < warnAfter || !wearing()) return;
        warnAfter = now + 300_000;
        triggers.fire(ENDING, Map.of("count", soon, "stacks", (long) ends.size()));
        if (settings.get(ALERT)) {
            long seconds = (lastSoon - now + 999) / 1000;
            alerts.line("Mantid · " + soon + (soon == 1 ? " stack ends" : " stacks end")
                    + " in " + seconds + "s", 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }
}
