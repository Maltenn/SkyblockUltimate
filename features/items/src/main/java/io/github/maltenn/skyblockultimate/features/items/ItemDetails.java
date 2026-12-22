package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.*;
import java.util.List;
import java.util.Optional;

@RegisterFeature(id = "items.details")
public final class ItemDetails implements Feature {
    private static final String PREFIX = "items.details.";
    public static final Setting<String> OBTAINED = Setting.choice(PREFIX + "obtained", "shift", "shift", "always", "off");
    public static final Setting<Boolean> DRILL = Setting.toggle(PREFIX + "drill", true);
    public static final Setting<Boolean> MIDAS = Setting.toggle(PREFIX + "midas", true);
    public static final Setting<Boolean> PET_CANDY = Setting.toggle(PREFIX + "pet_candy", true);
    public static final Setting<Boolean> EGG = Setting.toggle(PREFIX + "egg", true);

    public static final ValueKey<Long> AGE = ValueKey.of("items.held_age_days", Long.class);
    public static final ValueKey<Long> BLOCKS = ValueKey.of("items.held_egg_blocks", Long.class);
    public static final ValueKey<Long> NEXT = ValueKey.of("items.held_egg_to_next", Long.class);

    private record Result(Optional<LoreEdit> edit, List<TooltipLine> footer) {}
    private static final Result EMPTY = new Result(Optional.empty(), List.of());

    private Settings settings;
    private InstantSource clock;
    private final ZoneId zone = ZoneId.systemDefault();
    private LocalDate today;
    private long midnight, tomorrow;
    private SkyblockItem last;
    private boolean lastShift;
    private Result cached;
    private ValuePublisher<Long> age, blocks, next;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        last = null;
        var values = context.service(Values.class);
        age = context.own(values.publish(AGE));
        blocks = context.own(values.publish(BLOCKS));
        next = context.own(values.publish(NEXT));
        held(values.get(SkyblockValues.HELD_ITEM));
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::held));
        refreshAtMidnight(context, values);
        for (Setting<?> option : List.of(OBTAINED, DRILL, MIDAS, PET_CANDY, EGG)) {
            context.own(settings.onChange(option, ignored -> {
                last = null;
                held(values.get(SkyblockValues.HELD_ITEM));
            }));
        }
        var tips = context.service(Tooltips.class);
        context.own(tips.rewriteLore(context.featureId(), (item, shift) -> result(item, shift).edit()));
        context.own(tips.addWithShift(context.featureId(), (item, shift) -> result(item, shift).footer()));
    }

    // A dated stack may stay in the hand through midnight without a new inventory fact.
    private void refreshAtMidnight(FeatureContext context, Values values) {
        day();
        int ticks = (int) Math.max(1, (tomorrow - clock.millis() + 49) / 50);
        context.scheduler().after(ticks, () -> {
            held(values.get(SkyblockValues.HELD_ITEM));
            refreshAtMidnight(context, values);
        });
    }

    private LocalDate day() {
        long now = clock.millis();
        if (now < midnight || now >= tomorrow) {
            today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
            midnight = today.atStartOfDay(zone).toInstant().toEpochMilli();
            tomorrow = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
            last = null;
        }
        return today;
    }

    private void held(Optional<SkyblockItem> held) {
        SkyblockItem item = held.orElse(null);
        var date = item != null && item.attributes().containsKey("timestamp") && !settings.get(OBTAINED).equals("off")
                ? ObtainedDate.read(item, day(), zone) : Optional.<ObtainedDate>empty();
        if (date.isPresent()) age.set(date.get().days());
        else age.clear();
        var egg = item != null && settings.get(EGG) ? EggWalk.read(item) : EggWalk.EMPTY;
        if (egg.blocks() >= 0) blocks.set(egg.blocks());
        else blocks.clear();
        if (egg.remaining() >= 0) next.set(egg.remaining());
        else next.clear();
    }

    private Result result(SkyblockItem item, boolean shift) {
        if (item.attributes().containsKey("timestamp")) day();
        if (last != item || shift != lastShift) {
            cached = analyze(item, shift);
            last = item;
            lastShift = shift;
        }
        return cached;
    }

    private Result analyze(SkyblockItem item, boolean shift) {
        Optional<LoreEdit> edit = Optional.empty();
        List<TooltipLine> footer = List.of();
        if (item.id().equals("PREHISTORIC_EGG") && settings.get(EGG)) {
            var egg = EggWalk.read(item);
            edit = egg.edit();
            footer = egg.footer();
        } else if (item.attributes().containsKey("winning_bid") && MidasPaid.supports(item) && settings.get(MIDAS)) {
            var midas = MidasPaid.read(item);
            edit = midas.edit();
            footer = midas.footer();
        } else if (item.pet().isPresent() && settings.get(PET_CANDY)) {
            edit = PetCandy.edit(item);
        } else if (settings.get(DRILL)) {
            edit = DrillParts.edit(item, shift);
        }
        if (item.attributes().containsKey("timestamp") && !settings.get(OBTAINED).equals("off")) {
            var date = ObtainedDate.read(item, today, zone);
            if (date.isPresent()) {
                var line = new TooltipLine(date.get().text(), TooltipLine.GRAY);
                if (settings.get(OBTAINED).equals("shift")) line = line.asDetail();
                footer = footer.isEmpty() ? List.of(line) : List.of(footer.getFirst(), line);
            }
        }
        return edit.isEmpty() && footer.isEmpty() ? EMPTY : new Result(edit, footer);
    }

    /** Missing, fractional, negative or out-of-range custom data is never a count. */
    static long whole(SkyblockItem item, String key) {
        Number number = item.number(key).orElse(null);
        if (number == null) return -1;
        long value = number.longValue();
        return value >= 0 && number.doubleValue() < 0x1p63 && number.doubleValue() == value ? value : -1;
    }
}
