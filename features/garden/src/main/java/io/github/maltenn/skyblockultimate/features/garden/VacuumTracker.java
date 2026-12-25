package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Map;

@RegisterFeature(id = "garden.vacuum", islands = {"garden"})
public final class VacuumTracker implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("garden.vacuum.hud", true);
    public static final Setting<Long> GOAL = Setting.wholeNumber("garden.vacuum.goal", VacuumBag.LIMIT, 1, VacuumBag.LIMIT);
    public static final Setting<Boolean> ALERT = Setting.toggle("garden.vacuum.alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("garden.vacuum.sound", false).onlyIf(ALERT);

    public static final ValueKey<Long> PESTS = ValueKey.of("garden.vacuum_pests", Long.class);
    public static final ValueKey<Long> HAND_IN = ValueKey.of("garden.vacuum_hand_in", Long.class);
    public static final ValueKey<Boolean> READY = ValueKey.of("garden.vacuum_ready", Boolean.class);
    public static final ValueKey<Long> BONUS = ValueKey.of("garden.pest_bonus", Long.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("garden.pest_bonus_seconds", Long.class);
    private static final ValueKey<VacuumCard> CARD = ValueKey.of("garden.vacuum_card", VacuumCard.class);

    private final VacuumBag bag = new VacuumBag();
    private PestBonus bonus;
    private static final Kept<VacuumNotice> KEPT = new Kept<>(VacuumNotice::new);
    private VacuumNotice notice;
    private boolean profileKnown;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Subscription display;
    private ValuePublisher<Long> pests;
    private ValuePublisher<Long> handIn;
    private ValuePublisher<Boolean> ready;
    private ValuePublisher<Long> fortune;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<VacuumCard> card;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        KEPT.open(context);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        settings = context.service(Settings.class);
        settings.get(ALERT);
        settings.get(SOUND);
        pests = context.own(values.publish(PESTS));
        handIn = context.own(values.publish(HAND_IN));
        ready = context.own(values.publish(READY));
        fortune = context.own(values.publish(BONUS));
        seconds = context.own(values.publish(SECONDS));
        card = context.own(values.publish(CARD));

        reset();
        context.own(this::reset);
        profileKnown = values.get(SkyblockValues.PROFILE_ID).isPresent();
        context.own(values.observe(SkyblockValues.PROFILE_ID, next -> {
            // After a warp the bag is read before the profile id. Only the kept notice waits for the id.
            if (profileKnown) reset();
            else openNotice();
            profileKnown = next.isPresent();
        }));
        bag.held(values.get(SkyblockValues.HELD_ITEM));
        context.own(values.observe(SkyblockValues.HELD_ITEM, item -> {
            bag.held(item);
            refresh();
        }));
        context.on(InventorySnapshot.class, event -> {
            bag.inventory(event.slots());
            refresh();
        });
        GardenTab.watch(context, "Pests", widget -> updateBonus(PestBonus.read(widget.flatMap(w -> w.value("Bonus")))));
        context.own(settings.onChange(GOAL, ignored -> refresh()));
        context.scheduler().every(20, () -> {
            if (notice.pending()) checkNotice();
        });

        Hud hud = context.service(Hud.class);
        show(hud, settings.get(HUD));
        context.own(() -> show(hud, false));
        context.own(settings.onChange(HUD, enabled -> show(hud, enabled)));
    }

    private void reset() {
        bag.clear();
        bonus = PestBonus.UNKNOWN;
        fortune.clear();
        seconds.clear();
        openNotice();
    }

    private void openNotice() {
        notice = KEPT.of(values);
        notice.arrived(clock.millis());
        refresh();
    }

    private void show(Hud hud, boolean enabled) {
        if (display != null) display.close();
        display = enabled ? hud.add(widget()) : null;
    }

    static HudWidget widget() {
        return HudWidget.builder("garden.vacuum").hiddenByDefault().name("Vacuum").settings("garden.vacuum")
                .placement(Placement.below(Id.of("garden.pest_profit"), 4))
                .show(Show.WHEN_ACTIVE).activity(PESTS)
                .content(values -> values.get(CARD).map(c -> c.render(values)).orElse(Element.EMPTY))
                .preview(PESTS, 27L).preview(CARD, new VacuumCard(27, VacuumBag.LIMIT, false, PestBonus.INACTIVE))
                .build();
    }

    private void updateBonus(PestBonus next) {
        var previous = bonus.state();
        bonus = next;
        if (next.state() == PestBonus.State.UNKNOWN) fortune.clear();
        else fortune.set(next.fortune());
        if (next.state() == PestBonus.State.ACTIVE) seconds.set(next.seconds());
        else seconds.clear();
        refresh();
        if (previous == PestBonus.State.INACTIVE && next.state() == PestBonus.State.ACTIVE) {
            triggers.fire(Id.of("garden.pest_bonus_started"), Map.of("fortune", next.fortune(), "seconds", next.seconds()));
        } else if (previous == PestBonus.State.ACTIVE && next.state() == PestBonus.State.INACTIVE) {
            triggers.fire(Id.of("garden.pest_bonus_ended"), Map.of("pests", bag.pests().orElse(-1)));
            long waiting = bag.pests().orElse(0);
            // With a full bag the ready line follows by itself.
            if (waiting > 0 && !VacuumNotice.ready(waiting, next, settings.get(GOAL)) && settings.get(ALERT)) {
                alerts.line("Phillip's bonus is over · " + waiting + (waiting == 1 ? " pest" : " pests")
                        + " to hand in", 3);
            }
        }
    }

    private void refresh() {
        long goal = settings.get(GOAL);
        if (bag.pests().isEmpty()) {
            pests.clear();
            handIn.clear();
            ready.clear();
            card.clear();
        } else {
            long count = bag.pests().getAsLong();
            pests.set(count);
            handIn.set(VacuumBag.fortune(count));
            if (bonus.state() == PestBonus.State.UNKNOWN) ready.clear();
            else ready.set(VacuumNotice.ready(count, bonus, goal));
            card.set(new VacuumCard(count, goal, bag.away(), bonus));
        }
        checkNotice();
    }

    private void checkNotice() {
        if (!notice.check(bag.pests(), bonus, settings.get(GOAL), clock.millis())) return;
        long count = bag.pests().getAsLong();
        long amount = VacuumBag.fortune(count);
        triggers.fire(Id.of("garden.vacuum_ready"), Map.of("pests", count, "fortune", amount));
        if (settings.get(ALERT)) {
            alerts.line("Vacuum ready · +" + amount + " Fortune", 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }
}
