package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/** Displays only what Ted's menus have supplied on this profile. */
@RegisterFeature(id = "garden.harvest_feast")
public final class HarvestFeast implements Feature {
    public static final Setting<Boolean> ANYWHERE = Setting.toggle("garden.harvest_feast.anywhere", false);
    public static final Setting<Long> ROWS = Setting.wholeNumber("garden.harvest_feast.rows", 4, 1, 8);
    static final ValueKey<String> CROPS = ValueKey.of("garden.feast_crops", String.class);
    static final ValueKey<String> NEXT = ValueKey.of("garden.feast_next", String.class);
    static final ValueKey<Boolean> OUTDATED = ValueKey.of("garden.feast_outdated", Boolean.class);
    static final ValueKey<Panel> PANEL = ValueKey.of("garden.feast_panel", Panel.class);

    private record Panel(List<String> current, String left, List<String> upcoming) {}

    private ValuePublisher<String> crops;
    private ValuePublisher<String> next;
    private ValuePublisher<Boolean> outdated;
    private ValuePublisher<Panel> panel;
    private final FeastBook book = new FeastBook();
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private InstantSource clock;
    private Triggers triggers;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        clock = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        crops = context.own(values.publish(CROPS));
        next = context.own(values.publish(NEXT));
        outdated = context.own(values.publish(OUTDATED));
        panel = context.own(values.publish(PANEL));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> refresh()));
        context.own(settings.onChange(ANYWHERE, ignored -> refresh()));
        context.own(settings.onChange(ROWS, ignored -> refresh()));
        context.scheduler().every(20, this::refresh);
        context.own(context.service(Hud.class).add(HudWidget.builder("garden.harvest_feast")
                .name("hud.garden.harvest_feast").hiddenByDefault().placement(Placement.below(Id.of("garden.hud"), 6))
                .show(Show.WHEN_ACTIVE).activity(PANEL)
                .content(v -> v.get(PANEL).map(HarvestFeast::card).orElse(Element.EMPTY))
                .preview(PANEL, new Panel(List.of("Melon", "Carrot", "Potato", "Cactus"),
                        "3h 20m", List.of("Wheat in 3h 20m"))).build()));
        load();
    }

    private void load() {
        var current = tracker.label("current").stream().flatMap(s -> List.of(s.split(",")).stream())
                .filter(FeastRead.ICONS::containsKey).toList();
        Map<String, OptionalLong> times = new HashMap<>();
        for (String name : FeastRead.ICONS.keySet()) {
            long stored = (long) tracker.total(CropBlocks.key(name));
            if (stored != 0) times.put(name, stored < 0 ? OptionalLong.empty() : OptionalLong.of(stored));
        }
        book.restore(current, (long) tracker.total("main_at"), times, (long) tracker.total("all_at"));
        refresh();
    }

    private void read(Menu menu) {
        long now = clock.instant().getEpochSecond();
        if (FeastRead.isMain(menu)) {
            var current = FeastRead.current(menu);
            if (current.size() != 4) return;
            book.readMain(current, now);
        } else if (FeastRead.isAll(menu)) {
            var delays = FeastRead.next(menu);
            if (delays.isEmpty()) return;
            book.readAll(delays, now);
        } else return;

        tracker.setLabel("current", String.join(",", book.current()));
        tracker.replace("main_at", book.mainAt());
        tracker.replace("all_at", book.allAt());
        // Zero removes an absent crop, -1 records explicit out-of-season lore.
        for (String name : FeastRead.ICONS.keySet()) {
            var time = book.nextSeason().get(name);
            tracker.replace(CropBlocks.key(name), time == null ? 0 : time.orElse(-1));
        }
        refresh();
        triggers.fire(Id.of("garden.feast_read"), Map.of("crops", values.get(CROPS).orElse("")));
    }

    private void refresh() {
        long now = clock.instant().getEpochSecond();
        boolean stale = book.outdated(now);
        List<String> current = stale ? List.of() : book.current();
        List<String> upcoming = stale ? List.of() : book.upcoming(now, settings.get(ROWS));
        String names = String.join(", ", current);
        String first = upcoming.isEmpty() ? null : upcoming.getFirst();
        if (!names.equals(values.get(CROPS).orElse(null))) crops.set(names);
        if (!java.util.Objects.equals(first, values.get(NEXT).orElse(null))) {
            if (first == null) next.clear();
            else next.set(first);
        }
        if (values.get(OUTDATED).orElse(!stale) != stale) outdated.set(stale);
        // Nothing read yet, or only old data: no card, so the Garden HUD stays clear.
        if ((current.isEmpty() && upcoming.isEmpty())
                || !settings.get(ANYWHERE) && !values.get(SkyblockValues.ISLAND).orElse("").equals("garden")) {
            if (values.get(PANEL).isPresent()) panel.clear();
            return;
        }
        String left = current.isEmpty() || upcoming.isEmpty() ? "" : FeastBook.countdown(book.endsAt().orElseThrow() - now);
        var view = new Panel(current, left, upcoming);
        if (!view.equals(values.get(PANEL).orElse(null))) panel.set(view);
    }

    private static Element card(Panel p) {
        List<Element> rows = new ArrayList<>();
        if (!p.current.isEmpty()) {
            rows.add(CropIcons.row("In season", p.current, null));
        }
        for (String line : p.upcoming) {
            int split = line.indexOf(" in ");
            String crop = line.substring(0, split);
            rows.add(Ui.itemRow(FeastRead.ICONS.get(crop), crop, line.substring(split + 1)));
        }
        Element left = p.current.isEmpty() ? Element.EMPTY
                : Ui.value(p.left.isEmpty() ? "Now" : p.left + " left", Tone.SUCCESS);
        return Ui.card(Ui.header("Harvest Feast", left), rows);
    }
}
