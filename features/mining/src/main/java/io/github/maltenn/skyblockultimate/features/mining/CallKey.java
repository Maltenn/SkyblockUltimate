package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Who is worth a call right now: Queen Mismyla while a commission waits to be handed in, Fred while
 * something in the Forge is ready or his last answer was lost to a bad signal. Only contacts seen in the
 * player's own Abiphone count. This publishes a name; the player's command key does the calling
 * ({@code /sbu key set 1 call {mining.call}}).
 */
@RegisterFeature(id = "mining.call")
public final class CallKey implements Feature {
    private static final String ID = "mining.call";
    static final String MISMYLA = "mismyla";
    static final String FRED = "fred";
    private static final Map<String, String> CONTACTS = Map.of("Queen Mismyla", MISMYLA, "Fred", FRED);
    private static final long REDIAL_MILLIS = 60_000;

    public static final Setting<Boolean> HINT = Setting.toggle(ID + ".hint", true);
    public static final Setting<Boolean> REDIAL = Setting.toggle(ID + ".redial", true);
    public static final Setting<Long> NEAR = Setting.wholeNumber(ID + ".near", 40, 0, 300);

    public static final ValueKey<String> CALL = ValueKey.of(ID, String.class);
    public static final ValueKey<String> WHY = ValueKey.of(ID + "_why", String.class);
    /** Calling Mismyla beats walking to whoever takes commissions here. */
    static final ValueKey<Boolean> HAND_IN = ValueKey.of(ID + "_hand_in", Boolean.class);
    /** Fred can be called for what the Forge has ready. */
    static final ValueKey<Boolean> FORGE = ValueKey.of(ID + "_forge", Boolean.class);

    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Tracker tracker;
    private Set<String> known = Set.of();
    private boolean pigeon;
    private long redialUntil;
    private ValuePublisher<String> call, why;
    private ValuePublisher<Boolean> handIn, forge;

    @Override
    public void activate(FeatureContext context) {
        CommissionTab.READING.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        var alerts = context.service(Alerts.class);
        call = context.own(values.publish(CALL));
        why = context.own(values.publish(WHY));
        handIn = context.own(values.publish(HAND_IN));
        forge = context.own(values.publish(FORGE));
        pigeon = false;
        redialUntil = 0;
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        for (ValueKey<?> key : List.of(SkyblockValues.ISLAND, Commissions.DONE, Forge.READY,
                CommissionRoute.HAND_IN_DISTANCE)) {
            context.own(values.observe(key, ignored -> refresh()));
        }
        for (Setting<?> setting : List.of(HINT, REDIAL, NEAR)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        context.service(SkyblockState.class).menu().ifPresent(this::menu);
        context.on(InventorySnapshot.class, inventory -> {
            boolean carried = false;
            for (int slot = 0; slot < 36 && !carried; slot++) {
                var stack = inventory.slots().get(slot);
                carried = stack != null && "ROYAL_PIGEON".equals(stack.id());
            }
            if (carried == pigeon) return;
            pigeon = carried;
            refresh();
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), CallPatterns.BAD_SIGNAL, ignored -> {
            // He answered, so he is a contact.
            learn(Set.of(FRED));
            if (!settings.get(REDIAL)) return;
            redialUntil = clock.millis() + REDIAL_MILLIS;
            refresh();
            if (values.get(CALL).isPresent()) alerts.line("Bad signal · /call fred again", 4);
        }));
        context.scheduler().every(20, () -> {
            if (redialUntil != 0 && clock.millis() >= redialUntil) {
                redialUntil = 0;
                refresh();
            }
        });
    }

    private void load() {
        known = new TreeSet<>(List.of(tracker.label("contacts").orElse("").split(",")));
        known.retainAll(CONTACTS.values());
        refresh();
    }

    private void learn(Set<String> contacts) {
        if (!known.addAll(contacts)) return;
        tracker.setLabel("contacts", String.join(",", known));
        refresh();
    }

    private void menu(Menu menu) {
        if (!menu.type().equals("contacts")) {
            // The call went through, or the player moved on.
            if (redialUntil != 0) {
                redialUntil = 0;
                refresh();
            }
            return;
        }
        var seen = new TreeSet<String>();
        for (var item : menu.items()) {
            String contact = CONTACTS.get(item.name().strip());
            if (contact != null && item.lore().stream()
                    .anyMatch(line -> CallPatterns.CALLABLE.compiled().matcher(line.strip()).matches())) {
                seen.add(contact);
            }
        }
        learn(seen);
    }

    private void refresh() {
        String mode = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        boolean here = !mode.isEmpty() && !mode.equals("glacite_mineshafts") && !busy(mode);
        boolean mismyla = here && known.contains(MISMYLA);
        boolean fred = here && known.contains(FRED);
        boolean hint = settings.get(HINT);
        handIn.set(mismyla && hint && !pigeon
                && values.get(CommissionRoute.HAND_IN_DISTANCE).filter(d -> d <= settings.get(NEAR)).isEmpty());
        forge.set(fred && hint);
        if (fred && redialUntil != 0 && settings.get(REDIAL)) {
            offer(FRED, "Bad signal");
        } else if (mismyla && values.get(Commissions.DONE).orElse(0L) > 0) {
            offer(MISMYLA, "Commission done");
        } else if (fred && values.get(Forge.READY).orElse(0L) > 0) {
            offer(FRED, "Forge ready");
        } else {
            call.clear();
            why.clear();
        }
    }

    private void offer(String contact, String reason) {
        call.set(contact);
        why.set(reason);
    }

    /** Where nobody leaves the fight for a call or the Forge. */
    private static boolean busy(String island) {
        return island.equals("dungeon") || island.equals("kuudras_hollow");
    }

    static boolean busy(Values values) {
        return values.get(SkyblockValues.ISLAND).map(Islands::id).filter(CallKey::busy).isPresent();
    }
}
