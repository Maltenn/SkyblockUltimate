package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.ItemLocks;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Stops only the player's own click locally. One more click within 3 seconds goes through.
 * Nothing is sent or clicked for the player.
 */
@RegisterFeature(id = "foraging.huntrap_guard")
public final class HuntrapGuard implements Feature, ItemGuard.Guard {
    public static final Setting<String> ALLOW = Setting.text("foraging.huntrap_guard.allow", "");
    public static final ValueKey<Long> BLOCKED = ValueKey.of("foraging.huntrap_blocked", Long.class);
    public static final ValueKey<String> LAST = ValueKey.of("foraging.huntrap_last", String.class);
    public static final Id STOPPED = Id.of("foraging.huntrap_stopped");
    public static final Id CONFIRMED = Id.of("foraging.huntrap_confirmed");

    private SkyblockState state;
    private Triggers triggers;
    private Set<String> allowed;
    private ValuePublisher<Long> blocked;
    private ValuePublisher<String> last;
    /** "This session" runs until the game closes, and every warp starts the feature again. */
    private static final AcrossWarps<long[]> COUNTS = new AcrossWarps<>(() -> new long[1]);
    private long[] count;

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        blocked = context.own(values.publish(BLOCKED));
        last = context.own(values.publish(LAST));
        count = COUNTS.of(values);
        blocked.set(count[0]);
        readAllowList(settings.get(ALLOW));
        context.own(settings.onChange(ALLOW, this::readAllowList));
        context.own(context.service(ItemGuard.class).add(context.featureId(), this));
    }

    private void readAllowList(String text) {
        allowed = ItemLocks.parse(text.toUpperCase(Locale.ROOT));
        for (String entry : text.split(",")) {
            if (!entry.isBlank()) {
                allowed.add(entry.strip().toLowerCase(Locale.ROOT));
            }
        }
    }

    @Override
    public Optional<String> reason(SkyblockItem item, Action action) {
        if (action != Action.MENU || state.menu().filter(menu -> TrapRead.toolkit(menu.title())).isEmpty()
                || !TrapRead.empty(item.lore()) || allowed.contains(item.id().toUpperCase(Locale.ROOT))
                || allowed.contains(item.name().toLowerCase(Locale.ROOT))) {
            return Optional.empty();
        }
        return Optional.of("empty trap");
    }

    @Override
    public Runnable blocked(List<SkyblockItem> items, Action action) {
        SkyblockItem item = items.getFirst();
        String trap = item.name();
        String id = ItemGuard.MENU_ICON_ID.equals(item.id()) ? "" : item.id();
        String tier = TrapRead.tier(id).orElse("");
        blocked.set(++count[0]);
        last.set(trap);
        triggers.fire(STOPPED, Map.of("trap", trap, "id", id, "tier", tier, "count", count[0]));
        return () -> triggers.fire(CONFIRMED, Map.of("trap", trap, "id", id, "tier", tier));
    }
}
