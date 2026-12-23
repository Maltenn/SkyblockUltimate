package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "foraging.frog_mask", islands = {"the_park", "foraging_1"})
public final class FrogMask implements Feature {
    public static final Setting<Boolean> ALERT = Setting.toggle("foraging.frog_mask.alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("foraging.frog_mask.sound", false);
    public static final Setting<Long> REPEAT_MINUTES = Setting.wholeNumber("foraging.frog_mask.repeat_minutes", 0, 0, 20);
    public static final Setting<Boolean> ROW = Setting.toggle("foraging.frog_mask.row", true);
    public static final ValueKey<String> REGION = ValueKey.of("foraging.frog_mask_region", String.class);
    public static final ValueKey<Boolean> ACTIVE = ValueKey.of("foraging.frog_mask_active", Boolean.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("foraging.frog_mask_left", Long.class);
    static final ValueKey<Boolean> SHOW_ROW = ValueKey.of("foraging.frog_mask_row", Boolean.class);
    private static final Id WRONG = Id.of("foraging.frog_mask_wrong");
    private static final Set<String> TREES = Set.of("Birch Park", "Spruce Woods", "Dark Thicket",
            "Savanna Woodland", "Jungle Island");

    private static final Kept<Day> DAYS = new Kept<>(Day::new);
    private static final class Day {
        final Map<String, Long> warned = new HashMap<>();
        long index = Long.MIN_VALUE;
        String lastRegion;
        boolean waiting;
    }

    private Day day;
    private Values values;
    private Settings settings;
    private SkyblockState state;
    private InstantSource clock;
    private Triggers triggers;
    private Alerts alerts;
    private ValuePublisher<String> region;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Long> left;
    private String target, area;
    private long previous = Long.MIN_VALUE;

    @Override public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        region = context.own(values.publish(REGION));
        active = context.own(values.publish(ACTIVE));
        left = context.own(values.publish(LEFT));
        var row = context.own(values.publish(SHOW_ROW));
        row.set(settings.get(ROW));
        context.own(settings.onChange(ROW, row::set));
        day = DAYS.open(context);
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            day = DAYS.of(values);
            reset();
        }));
        context.own(values.observe(SkyblockValues.AREA, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ARMOR_HELMET, ignored -> helmet()));
        context.on(BlockBroken.class, this::chop);
        context.scheduler().every(20, () -> {
            if (target != null) refresh();
        });
        helmet();
    }

    private void helmet() {
        target = values.get(SkyblockValues.ARMOR_HELMET).filter(item -> item.id().equals("FROG_MASK"))
                .map(this::read).orElse(null);
        reset();
    }

    private String read(SkyblockItem mask) {
        var pattern = state.compiled(FrogMaskPatterns.REGION);
        for (String line : mask.lore()) {
            var match = pattern.matcher(line.strip());
            if (!match.matches()) continue;
            String name = match.group("region");
            if (!TREES.contains(name)) state.reportUnparsed(FrogMaskPatterns.REGION.key().value(), line);
            return name;
        }
        return null;
    }

    private void reset() {
        previous = Long.MIN_VALUE;
        area = values.get(SkyblockValues.AREA).orElse("");
        refresh();
    }

    private boolean refresh() {
        if (target == null) {
            region.clear();
            active.clear();
            left.clear();
            return false;
        }
        var now = clock.instant();
        long today = SkyblockCalendar.dayIndex(now);
        if (today != day.index) {
            day.waiting = day.lastRegion != null;
            day.index = today;
            day.warned.clear();
            previous = Long.MIN_VALUE;
        }
        long seconds = SkyblockCalendar.startOfDay(today + 1).getEpochSecond() - now.getEpochSecond();
        left.set(seconds);
        // Lore can lag behind midnight, even across a server change.
        if (day.waiting && target.equals(day.lastRegion) && seconds > SkyblockCalendar.DAY_SECONDS - 15) {
            region.clear();
            active.clear();
            return false;
        }
        day.waiting = false;
        day.lastRegion = target;
        region.set(target);
        active.set(target.equals(area));
        return true;
    }

    private void chop(BlockBroken block) {
        if (target == null || !TREES.contains(target) || !TREES.contains(area) || target.equals(area)) return;
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        if (!AxeTrees.kind(island, block.block()).orElse("").equals("park") || !refresh()) return;
        long now = block.atMillis();
        long last = previous;
        previous = now;
        if (last == Long.MIN_VALUE || now < last || now - last > 10_000) return;

        Long warned = day.warned.get(area);
        long repeat = settings.get(REPEAT_MINUTES);
        if (warned != null && (repeat == 0 || now - warned < repeat * 60_000)) return;
        day.warned.put(area, now);
        triggers.fire(WRONG, Map.of("region", target, "area", area));
        if (settings.get(ALERT)) alerts.line("Frog Mask · " + target + " today", 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }
}
