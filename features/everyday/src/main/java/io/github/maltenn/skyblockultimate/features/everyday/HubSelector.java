package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.HubPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;

@RegisterFeature(id = "everyday.hub_selector")
public final class HubSelector implements Feature {
    public static final Setting<Long> QUIET = Setting.wholeNumber("everyday.hub_selector.quiet", 20, 0, 99);
    public static final Setting<Long> BUSY = Setting.wholeNumber("everyday.hub_selector.busy", 90, 1, 100);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var game = context.service(SkyblockState.class);
        context.own(context.service(SlotOverlays.class).addMenuSlots(context.featureId(), (item, menu) -> {
            if (!menu.type().equals("hub_selector")) return Optional.empty();
            return mark(item.lore(), game.compiled(HubPatterns.PLAYERS), game.compiled(HubPatterns.HERE),
                    settings.get(QUIET), settings.get(BUSY));
        }));
    }

    static Optional<SlotDecoration> mark(List<String> lore, Pattern players, Pattern here, long quiet, long busy) {
        boolean current = false;
        int count = -1;
        int capacity = 0;
        for (String line : lore) {
            if (here.matcher(line).matches()) current = true;
            var match = players.matcher(line);
            if (!match.matches()) continue;
            if (count >= 0) return Optional.empty();
            try {
                count = Integer.parseInt(match.group(1));
                capacity = Integer.parseInt(match.group(2));
            } catch (NumberFormatException invalid) {
                return Optional.empty();
            }
        }
        if (count < 0 || capacity <= 0 || count > capacity) return Optional.empty();
        long scaled = count * 100L;
        var tint = scaled >= busy * capacity ? OptionalInt.of(0x44FF5555)
                : scaled <= quiet * capacity ? OptionalInt.of(0x4455FF88) : OptionalInt.empty();
        return Optional.of(new SlotDecoration(Optional.of((current ? "*" : "") + count), 0xFFFFFF, tint));
    }
}
