package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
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
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Display only. Hypixel sends a snapshot of pest counts in the lore, while the tab list is live.
 * PlotGrid matches by number because the menu can show custom names. Reuses menu.garden.plot_pests,
 * menu.garden.plot and menu.garden.configure_plots. One slot can carry pests, a spray and your own place at once.
 */
@RegisterFeature(id = "garden.desk_pests", islands = {"garden"}, ownOnly = true)
public final class DeskPests implements Feature {
    private static final String PREFIX = "garden.desk_pests.";
    public static final Setting<Boolean> TINT = Setting.toggle(PREFIX + "tint", true);
    public static final Setting<Boolean> COUNT = Setting.toggle(PREFIX + "count", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> TAB_CHECK = Setting.toggle(PREFIX + "tab_check", true);
    public static final Setting<Boolean> SPRAYS = Setting.toggle(PREFIX + "sprays", true);
    public static final Setting<Boolean> HERE = Setting.toggle(PREFIX + "here", true);

    public static final ValueKey<Long> TOTAL = ValueKey.of("garden.desk_pest_total", Long.class);
    public static final ValueKey<Long> INFESTED = ValueKey.of("garden.desk_infested", Long.class);
    public static final ValueKey<String> TOP = ValueKey.of("garden.desk_top_plot", String.class);
    public static final ValueKey<Boolean> MISMATCH = ValueKey.of("garden.desk_pest_mismatch", Boolean.class);

    // Greenhouse red, stronger per pest
    private static final int ONE = 0x40F7768E;
    private static final int TWO = 0x70F7768E;
    private static final int MANY = 0xA0F7768E;
    private static final int AMBER = 0x80FFAC42;
    /** The edge of your own plot, as on the plot map. */
    private static final int BLUE = 0xFF7AA2F7;
    private static final int SPRAYED = 0x9ECE6A;
    private static final int PASTING = 0x5089DDFF;

    private Settings settings;
    private Values values;
    private Triggers triggers;
    private SlotOverlays slots;
    private InstantSource clock;
    private Id owner;
    private ValuePublisher<Long> total;
    private ValuePublisher<Long> infested;
    private ValuePublisher<String> top;
    private ValuePublisher<Boolean> mismatch;
    private Optional<Menu> open = Optional.empty();
    private Subscription marks;
    private MenuPanels panels;
    private Subscription panel;
    private boolean fired;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.PESTS.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        slots = context.service(SlotOverlays.class);
        clock = context.service(InstantSource.class);
        owner = context.featureId();
        total = context.own(values.publish(TOTAL));
        infested = context.own(values.publish(INFESTED));
        top = context.own(values.publish(TOP));
        mismatch = context.own(values.publish(MISMATCH));
        panels = context.service(MenuPanels.class);
        context.own((Subscription) this::clearMarks);
        context.on(MenuChanged.class, event -> update(event.menu(), event.opened()));
        for (var key : List.of(Pests.PLOTS, Pests.COOLDOWN, PestFinder.NEXT_PLOT, Sprays.RUNNING,
                SkyblockValues.AREA, PlotBorders.NAME)) {
            context.own(values.observe(key, ignored -> refresh()));
        }
        for (var setting : List.of(TINT, COUNT, PANEL, TAB_CHECK, SPRAYS, HERE)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        // The minutes left on a spray.
        context.scheduler().every(200, () -> {
            if (open.isPresent() && settings.get(SPRAYS) && values.get(Sprays.RUNNING).isPresent()) refresh();
        });
        update(context.service(SkyblockState.class).menu(), true);
    }

    private void update(Optional<Menu> menu, boolean opened) {
        if (opened || menu.isEmpty()) fired = false;
        open = menu;
        refresh();
    }

    private void refresh() {
        clearMarks();
        var snapshot = open.filter(menu -> PestFinder.CONFIGURE_MENU.test(menu.title()))
                .flatMap(menu -> DeskPestRead.read(menu, PlotCounts.parse(values.get(Pests.PLOTS).orElse(""))));
        if (snapshot.isEmpty()) {
            open = Optional.empty();
            total.clear();
            infested.clear();
            top.clear();
            mismatch.clear();
            return;
        }
        var read = snapshot.get();
        boolean check = settings.get(TAB_CHECK);
        registerMarks(open.orElseThrow(), read, check);
        long pests = read.total();
        long plots = read.infested().size();
        var label = read.top().map(DeskPestRead::label);
        boolean visible = pests > 0 || read.mismatch();
        if (settings.get(PANEL) && visible) {
            Element card = card(read, check);
            Menu current = open.orElseThrow();
            panel = panels.add(owner, contents -> current.equals(contents.menu().orElse(null)) ? card : Element.EMPTY);
        }
        total.set(pests);
        infested.set(plots);
        label.ifPresentOrElse(top::set, top::clear);
        mismatch.set(read.mismatch());
        if (!fired && visible) {
            fired = true;
            triggers.fire(Id.of("garden.desk_pests_seen"), Map.of("pests", pests, "plots", plots,
                    "top", label.orElse(""), "mismatch", read.mismatch()));
        }
    }

    private void clearMarks() {
        if (marks != null) marks.close();
        marks = null;
        if (panel != null) panel.close();
        panel = null;
    }

    // Slot answers are cached, so replace the provider whenever any input changes.
    private void registerMarks(Menu menu, DeskPestRead read, boolean check) {
        boolean tint = settings.get(TINT);
        boolean count = settings.get(COUNT);
        var sprays = settings.get(SPRAYS) ? values.get(Sprays.RUNNING).map(Sprays.Running::plots).orElse(Map.of())
                : Map.<String, SprayBook.Effect>of();
        String here = settings.get(HERE) ? PlotMap.here(values) : "";
        var now = clock.instant();
        var map = new HashMap<Integer, Optional<SlotDecoration>>();
        for (var plot : read.plots()) {
            Optional<String> text = Optional.empty();
            int rgb = TooltipLine.RED;
            var fill = OptionalInt.empty();
            if (plot.pests() > 0) {
                if (count) text = Optional.of(String.valueOf(plot.pests()));
                if (tint) fill = OptionalInt.of(plot.pests() == 1 ? ONE : plot.pests() == 2 ? TWO : MANY);
            } else if (check && read.tabOnly().contains(plot)) {
                rgb = TooltipLine.GOLD;
                if (count) text = Optional.of("!");
                if (tint) fill = OptionalInt.of(AMBER);
            } else if (plot.pasting() && tint) {
                fill = OptionalInt.of(PASTING);
            }
            var spray = sprays.getOrDefault(plot.name(), sprays.get(plot.number()));
            long left = spray == null ? 0 : spray.left(now);
            Optional<String> minutes = left > 0 ? Optional.of((left + 59) / 60 + "m") : Optional.empty();
            var edge = !here.isEmpty() && (here.equals(plot.name()) || here.equals(plot.number()))
                    ? OptionalInt.of(BLUE) : OptionalInt.empty();
            if (text.isEmpty() && fill.isEmpty() && minutes.isEmpty() && edge.isEmpty()) continue;
            map.put(plot.slot(), Optional.of(new SlotDecoration(text, rgb, fill, minutes, SPRAYED, edge)));
        }
        if (!map.isEmpty()) {
            marks = slots.addMenuSlots(owner, (item, current) -> menu.equals(current)
                    ? map.getOrDefault(item.slot(), Optional.empty()) : Optional.empty());
        }
    }

    private Element card(DeskPestRead read, boolean check) {
        var rows = new ArrayList<Element>();
        var next = values.get(PestFinder.NEXT_PLOT);
        for (var plot : read.infested()) {
            Tone tone = plot.pests() >= 3 ? Tone.WARNING : Tone.NEUTRAL;
            boolean first = next.filter(n -> n.equals(plot.number()) || n.equals(plot.name())).isPresent();
            rows.add(Ui.row("Plot " + DeskPestRead.label(plot), Span.of(String.valueOf(plot.pests()), tone.text()),
                    Span.of(first ? " · Next" : "", Tone.NEUTRAL.text())));
        }
        if (check) {
            for (var plot : read.tabOnly()) rows.add(Ui.row("Plot " + DeskPestRead.label(plot), "Not on this page", Tone.WARNING));
            if (read.mismatch()) rows.add(Ui.hint("The tab list differs, open this again"));
        }
        values.get(Pests.COOLDOWN).ifPresent(value -> rows.add(Ui.row("Pest cooldown", value, Tone.NEUTRAL)));
        return Ui.card(Ui.header("Pests", Ui.value(String.valueOf(read.total()), Tone.WARNING)), rows);
    }
}
