package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "world.mcgrubber")
public final class McGrubber implements Feature {
    public static final Setting<Boolean> HUD = Setting.toggle("world.mcgrubber.hud", true);
    public static final Setting<Long> OVERRIDE = Setting.wholeNumber("world.mcgrubber.override", -1, -1, 5);
    public static final Setting<Boolean> ALERT = Setting.toggle("world.mcgrubber.alert", false);
    public static final ValueKey<Long> STACKS = ValueKey.of("world.mcgrubber_stacks", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("world.mcgrubber_left", Long.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("world.mcgrubber_rift_seconds", Long.class);
    public static final ValueKey<Long> MOTES = ValueKey.of("world.mcgrubber_motes_percent", Long.class);
    private static final ValueKey<String> HINT = ValueKey.of("world.mcgrubber_hint", String.class);

    private FeatureContext context;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private McGrubberBook book;
    private ValuePublisher<Long> stacks, left, seconds, motes;
    private ValuePublisher<String> hint;
    private Subscription widget;
    private boolean waiting;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_mcgrubber"));
        stacks = context.own(values.publish(STACKS));
        left = context.own(values.publish(LEFT));
        seconds = context.own(values.publish(SECONDS));
        motes = context.own(values.publish(MOTES));
        hint = context.own(values.publish(HINT));
        start(false);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> start(id.isEmpty())));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) start(true);
        });
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        context.service(SkyblockState.class).menu().ifPresent(this::menu);
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), VerminPatterns.STACKS, match -> {
            if (!waiting && book.chat(Integer.parseInt(match.group("stacks")))) publish(true);
        }));
        context.own(chat.on(context.featureId(), MotesPatterns.ORB, match -> {
            // The orbs of Enigma's Crib give no time and do not grow with burgers.
            if (!waiting && inRift() && match.text().contains("Rift Time")
                    && book.orb(MotesPatterns.amount(match.group("amount")))) publish(true);
        }));
        context.own(values.observe(RiftMotes.BONUS, bonus -> bonus.ifPresent(this::bonus)));
        // A confirmed zero may equal the initial placeholder, so no value change fires.
        context.own(context.service(Triggers.class).listen(Id.of("world.motes_bonus_learned"), fields -> {
            if (!waiting && values.get(RiftMotes.BONUS).orElse(-1.0) == 0 && book.motes(0)) publish(true);
        }));
        values.get(RiftMotes.BONUS).ifPresent(this::bonus);
        context.own(settings.onChange(OVERRIDE, value -> {
            book.override(settings.get(OVERRIDE).intValue());
            publish(true);
            values.get(RiftMotes.BONUS).ifPresent(this::bonus);
        }));
        context.own(settings.onChange(HUD, ignored -> hud()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> hud()));
        context.own(() -> { if (widget != null) widget.close(); });
        hud();
    }

    private boolean inRift() {
        return values.get(SkyblockValues.ISLAND).filter(RiftTime.ISLAND::equals).isPresent();
    }

    private void start(boolean waiting) {
        this.waiting = waiting;
        Map<String, String> labels = new HashMap<>();
        if (!waiting) {
            for (String key : List.of("stacks", "source", "percent", "orb_seen"))
                tracker.label(key).ifPresent(value -> labels.put(key, value));
        }
        book = McGrubberBook.restore(labels);
        book.override(settings.get(OVERRIDE).intValue());
        publish(false);
    }

    private void bonus(double value) {
        // RiftMotes also publishes zero before it has learned a price.
        if (!waiting && value > 0 && book.motes(value)) publish(true);
    }

    private void menu(Menu menu) {
        if (waiting || !VerminPatterns.CONSUMABLES.compiled().matcher(menu.title()).matches()) return;
        for (var item : menu.items()) {
            if (item.skyblockId().filter("MCGRUBBER_BURGER"::equals).isEmpty()) continue;
            for (String line : item.lore()) {
                var match = VerminPatterns.PROGRESS.compiled().matcher(line);
                if (match.matches()) {
                    if (book.menu(Integer.parseInt(match.group("percent")))) publish(true);
                    return;
                }
            }
        }
    }

    private void publish(boolean notify) {
        long previous = values.get(STACKS).orElse(-1L);
        long current = book.stacks();
        hint.set(book.hint());
        if (current < 0) {
            stacks.clear();
            left.clear();
            seconds.clear();
            motes.clear();
            return;
        }
        stacks.set(current);
        left.set((long) book.left());
        seconds.set((long) book.riftSecondsGained());
        motes.set((long) book.motesPercent());
        if (!notify || waiting) return;
        book.labels().forEach(tracker::setLabel);
        if (previous == current) return;
        context.service(Triggers.class).fire(Id.of("world.mcgrubber_changed"),
                Map.of("stacks", current, "previous", previous, "source", book.source().name()));
        if (settings.get(ALERT)) context.service(Alerts.class).asked("McGrubber " + current + "/5", 3);
    }

    private void hud() {
        if (widget != null) widget.close();
        widget = settings.get(HUD) && inRift() ? context.service(Hud.class).add(
                HudWidget.builder("world.mcgrubber").hiddenByDefault().name("McGrubber").show(Show.WHEN_ACTIVE)
                        .activity(STACKS).happening(reader -> true)
                        .preview(STACKS, 3L).preview(HINT, "From Consumable Items")
                        .content(reader -> card(reader.get(STACKS).orElse(-1L), reader.get(HINT).orElse(""),
                                reader.get(HudWidget.EXPANDED).orElse(false)))
                        .build()) : null;
    }

    private static Element card(long count, String hint, boolean expanded) {
        if (count < 0) return Ui.card("McGrubber", Ui.hint(hint));
        Tone tone = count == 5 ? Tone.SUCCESS : Tone.ACCENT;
        long missing = 5 - count;
        return Ui.card("McGrubber", Ui.row("Burgers eaten", count + "/5", count == 5 ? tone : Tone.NEUTRAL),
                Ui.meter(count / 5f, tone),
                missing == 0 ? Element.EMPTY : Ui.row("Rift Time to gain", TimeText.clock(12 * missing)),
                missing == 0 ? Element.EMPTY : Ui.row("Motes to gain", 5 * missing + "%"),
                expanded ? Ui.hint(hint) : Element.EMPTY);
    }
}
