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
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.Plural;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.features.world.CruxBook.Kind;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Authoritative accessory snapshots with temporary, player-attributed estimates. */
@RegisterFeature(id = "world.rift_crux", islands = {RiftTime.ISLAND})
public final class RiftCrux implements Feature {
    private static final String PREFIX = "world.rift_crux.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Long> HUD_ROWS = Setting.wholeNumber(PREFIX + "hud_rows", 4, 1, 8).onlyIf(HUD);
    public static final Setting<Boolean> ESTIMATE = Setting.toggle(PREFIX + "estimate", true);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);

    static final ValueKey<Double> OVERALL = ValueKey.of("world.crux_overall", Double.class);
    static final ValueKey<Long> KINDS = ValueKey.of("world.crux_kinds", Long.class);
    static final ValueKey<Long> MAXED = ValueKey.of("world.crux_maxed", Long.class);
    static final ValueKey<String> NEXT = ValueKey.of("world.crux_next", String.class);
    static final ValueKey<Long> NEXT_LEFT = ValueKey.of("world.crux_next_left", Long.class);
    static final ValueKey<Long> HERE_LEFT = ValueKey.of("world.crux_here_left", Long.class);
    static final Id TIER_UP = Id.of("world.crux_tier_up");
    static final Id LIKELY = Id.of("world.crux_tier_likely");
    static final Id COMPLETE = Id.of("world.crux_maxed");

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private CruxBook book;
    private String lastLore;
    private ValuePublisher<Double> overall;
    private ValuePublisher<Long> kinds, maxed, nextLeft, hereLeft;
    private ValuePublisher<String> next;
    private Subscription widget;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_rift_crux"));
        clock = context.service(InstantSource.class);
        overall = context.own(values.publish(OVERALL));
        kinds = context.own(values.publish(KINDS));
        maxed = context.own(values.publish(MAXED));
        next = context.own(values.publish(NEXT));
        nextLeft = context.own(values.publish(NEXT_LEFT));
        hereLeft = context.own(values.publish(HERE_LEFT));
        context.own(() -> { if (widget != null) widget.close(); });
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(settings.onChange(ESTIMATE, enabled -> {
            if (!enabled) book.resetEstimates();
            refresh();
        }));
        for (var setting : List.of(HUD, HUD_ROWS, ALERT, SOUND))
            context.own(settings.onChange(setting, ignored -> refresh()));
        context.own(context.service(Mobs.class).need());
        // Left clicks only: nothing we have shows Combat XP for Rift mobs.
        context.on(MobDied.class, this::death);
        context.on(InventorySnapshot.class, snapshot -> {
            for (var item : snapshot.slots().values())
                if (read(item.name(), item.id(), item.lore())) break;
        });
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    private void load() {
        Map<String, String> labels = new HashMap<>();
        for (String key : List.of("kinds", "areas", "synced"))
            tracker.label(key).ifPresent(text -> labels.put(key, text));
        book = CruxBook.restore(labels);
        lastLore = null;
        refresh();
    }

    private void save() {
        book.labels().forEach((key, value) -> {
            if (!tracker.label(key).orElse("").equals(value)) tracker.setLabel(key, value);
        });
    }

    private void read(Menu menu) {
        for (var item : menu.items())
            if (read(item.name(), item.skyblockId().orElse(""), item.lore())) break;
    }

    private boolean read(String name, String id, List<String> lore) {
        if (!CruxBook.candidate(name, id)) return false;
        String joined = String.join("\n", lore);
        if (joined.equals(lastLore)) return true;
        var fresh = CruxBook.read(name, id, lore);
        if (fresh.isEmpty()) return false;
        lastLore = joined;
        boolean first = book.size() == 0;
        boolean unfinished = book.maxed() < book.size();
        var update = book.update(fresh.get(), clock.millis());
        save();
        refresh();
        if (first) return true;
        var triggers = context.service(Triggers.class);
        var alerts = context.service(Alerts.class);
        for (var change : update.changes()) {
            triggers.fire(TIER_UP, Map.of("kind", change.kind(), "tier", (long) change.newTier(),
                    "left_next", CruxBook.left(book.kind(change.kind()))));
            if (settings.get(ALERT)) alerts.line("Crux: " + change.kind() + " tier " + change.newTier(), 3);
        }
        if (!update.changes().isEmpty() && settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        if (unfinished && update.allMaxed()) triggers.fire(COMPLETE, Map.of("kinds", (long) book.size()));
        return true;
    }

    private void death(MobDied death) {
        if (!death.hitByPlayerRecently() || !settings.get(ESTIMATE)) return;
        book.estimate(death.name()).ifPresent(before -> {
            if (book.learnArea(values.get(SkyblockValues.AREA).orElse(""), before.name())) save();
            refresh();
            if (CruxBook.left(before) > 0 && CruxBook.left(book.kind(before.name())) == 0) {
                context.service(Triggers.class).fire(LIKELY, Map.of("kind", before.name(), "tier", before.tier() + 1L));
                if (settings.get(ALERT)) context.service(Alerts.class).line(
                        "Crux: " + before.name() + " tier likely done, check the accessory", 3);
            }
        });
    }

    private Optional<Kind> here() {
        return values.get(SkyblockValues.AREA).flatMap(book::here);
    }

    private void publish() {
        if (book.size() == 0) {
            kinds.clear();
            maxed.clear();
            overall.clear();
        } else {
            kinds.set((long) book.size());
            maxed.set(book.maxed());
            overall.set(Math.round(book.overall() * 1000) / 10.0);
        }
        var closest = book.next(Optional.empty());
        closest.map(Kind::name).ifPresentOrElse(next::set, next::clear);
        closest.map(CruxBook::left).ifPresentOrElse(nextLeft::set, nextLeft::clear);
        here().map(CruxBook::left).ifPresentOrElse(hereLeft::set, hereLeft::clear);
    }

    private void refresh() {
        publish();
        if (widget != null) widget.close();
        widget = null;
        if (!settings.get(HUD) || values.get(SkyblockValues.ISLAND).filter(RiftTime.ISLAND::equals).isEmpty()) return;
        widget = context.service(Hud.class).add(HudWidget.builder("world.rift_crux").hiddenByDefault().name("Crux")
                .show(Show.WHEN_ACTIVE).activity(KINDS, MAXED, OVERALL, NEXT, NEXT_LEFT, HERE_LEFT)
                .content(this::card).preview(KINDS, 5L).preview(MAXED, 2L).preview(OVERALL, 62.0)
                .preview(NEXT, "Volt").preview(NEXT_LEFT, 8L).build());
    }

    private Element card(ValueReader reader) {
        long count = reader.get(KINDS).orElse(0L);
        if (count == 0) return Element.EMPTY;
        long finished = reader.get(MAXED).orElse(0L);
        Tone tone = count == finished ? Tone.SUCCESS : Tone.ACCENT;
        List<Element> rows = new ArrayList<>();
        here().filter(k -> !k.maxed()).ifPresent(k ->
                rows.add(Ui.row("Here: " + k.name(), CruxBook.left(k) + " " + Plural.of(CruxBook.left(k), "kill") + " left")));
        if (book.synced() >= 0 && clock.millis() - book.synced() >= 86_400_000)
            rows.add(Ui.hint("Read " + (clock.millis() - book.synced()) / 3_600_000 + "h ago"));
        if (book.size() == 0) rows.add(Ui.row("Volt 2", "42/50 kills"));
        book.sorted().stream().limit(settings.get(HUD_ROWS)).forEach(k -> rows.add(Ui.row(
                k.name() + " " + k.tier(), k.maxed() ? "Maxed" :
                        (k.estimated() > 0 ? "~" : "") + (k.current() + k.estimated()) + "/" + k.needed() + " kills",
                k.maxed() ? Tone.SUCCESS : Tone.NEUTRAL)));
        rows.add(Ui.meter(reader.get(OVERALL).orElse(0.0).floatValue() / 100, tone));
        return Ui.card(Ui.header("Crux", Ui.value(finished + "/" + count + " maxed", TimeText.plain(tone))), rows);
    }
}
