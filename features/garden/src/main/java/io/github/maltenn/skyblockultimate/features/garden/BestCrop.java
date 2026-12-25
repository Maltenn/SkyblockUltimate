package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@RegisterFeature(id = "garden.best_crop", islands = {"garden"}, ownOnly = true)
public final class BestCrop implements Feature {
    private static final String PREFIX = "garden.best_crop.";
    private static final String MENU = "crop_milestones";
    public static final Setting<String> MODE = Setting.choice(PREFIX + "mode", "garden_xp", "garden_xp", "next_tier");
    public static final Setting<Long> LOOKAHEAD = Setting.wholeNumber(PREFIX + "lookahead", 1, 1, 5);
    public static final Setting<Long> TOP = Setting.wholeNumber(PREFIX + "top", 3, 1, 13);
    public static final Setting<Boolean> SHOW_CURRENT = Setting.toggle(PREFIX + "show_current", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> INCLUDE_ESTIMATED = Setting.toggle(PREFIX + "include_estimated", true).more();

    static final ValueKey<String> BEST = ValueKey.of("garden.best_crop", String.class);
    static final ValueKey<Long> ETA = ValueKey.of("garden.best_crop_eta", Long.class);
    static final ValueKey<Long> XP = ValueKey.of("garden.best_crop_xp_per_hour", Long.class);
    static final ValueKey<Boolean> ESTIMATED = ValueKey.of("garden.best_crop_estimated", Boolean.class);
    static final ValueKey<Long> RANK = ValueKey.of("garden.best_crop_rank", Long.class);
    private static final Id CHANGED = Id.of("garden.best_crop.changed");

    // A change below first place must invalidate the cached HUD as well.
    private record Display(List<CropRanking.Pick> picks, boolean xp, int top, boolean showCurrent) {}
    private static final ValueKey<Display> DISPLAY = ValueKey.of("garden.best_crop.rows", Display.class);

    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Triggers triggers;
    private ValuePublisher<String> best;
    private ValuePublisher<Long> eta;
    private ValuePublisher<Long> xp;
    private ValuePublisher<Boolean> estimated;
    private ValuePublisher<Long> rank;
    private ValuePublisher<Display> display;
    private String profile;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.CONTEST.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("garden.milestones"));
        triggers = context.service(Triggers.class);
        best = context.own(values.publish(BEST));
        eta = context.own(values.publish(ETA));
        xp = context.own(values.publish(XP));
        estimated = context.own(values.publish(ESTIMATED));
        rank = context.own(values.publish(RANK));
        display = context.own(values.publish(DISPLAY));
        profile = "";
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> refresh()));
        context.own(values.observe(FarmingRate.LEFT, ignored -> refresh()));
        context.own(values.observe(FarmingRate.TIER, ignored -> refresh()));
        context.own(values.observe(FarmingRate.CROP, ignored -> refresh()));
        // FarmingRate reads all the rows first, even when no crop is being farmed.
        context.on(MenuChanged.class, EventPriority.LATE, event -> {
            if (event.menu().filter(menu -> MENU.equals(menu.type())).isPresent()) {
                refresh();
            }
        });
        context.on(TabWidgetChanged.class, EventPriority.LATE, event -> {
            if (event.name().equals("Crop Milestones")) {
                refresh();
            }
        });
        context.scheduler().every(100, this::refresh);
        context.own(settings.onChange(MODE, ignored -> refresh()));
        context.own(settings.onChange(LOOKAHEAD, ignored -> refresh()));
        context.own(settings.onChange(INCLUDE_ESTIMATED, ignored -> refresh()));
        context.own(settings.onChange(TOP, ignored -> refresh()));
        context.own(settings.onChange(SHOW_CURRENT, ignored -> refresh()));
        refresh();

        Hud hud = context.service(Hud.class);
        MenuPanels panels = context.service(MenuPanels.class);
        toggle(context, HUD, () -> hud.add(widget()));
        toggle(context, PANEL, () -> panels.add(context.featureId(), contents ->
                contents.menu().filter(menu -> MENU.equals(menu.type())).isPresent()
                        ? card(values, true) : Element.EMPTY));
    }

    private void toggle(FeatureContext context, Setting<Boolean> key, Supplier<Subscription> add) {
        class Registration implements Subscription {
            private Subscription active = () -> {};

            void update(boolean enabled) {
                active.close();
                active = enabled ? add.get() : () -> {};
            }

            @Override
            public void close() {
                active.close();
            }
        }
        var registration = context.own(new Registration());
        registration.update(settings.get(key));
        context.own(settings.onChange(key, registration::update));
    }

    private void refresh() {
        String currentProfile = values.get(SkyblockValues.PROFILE_ID).orElse("");
        String previous = currentProfile.equals(profile) ? values.get(BEST).orElse("") : "";
        profile = currentProfile;
        var saved = CropMilestones.read(tracker);
        String mode = settings.get(MODE);
        var picks = CropRanking.rank(saved.counts(), saved.rates(), mode, settings.get(LOOKAHEAD).intValue(),
                settings.get(INCLUDE_ESTIMATED));
        if (picks.isEmpty()) {
            best.clear();
            eta.clear();
            xp.clear();
            estimated.clear();
            rank.clear();
            if (saved.counts().isEmpty() || saved.counts().entrySet().stream().anyMatch(e ->
                    e.getValue() < MilestoneTable.CROPS.get(e.getKey()).total(MilestoneTable.MAX))) {
                display.clear();
                return;
            }
        }
        display.set(new Display(picks, mode.equals("garden_xp"), settings.get(TOP).intValue(), settings.get(SHOW_CURRENT)));
        if (picks.isEmpty()) {
            return;
        }
        var leader = picks.getFirst();
        best.set(leader.crop());
        eta.set(leader.seconds());
        xp.set(leader.xpPerHour());
        estimated.set(leader.estimated());
        String current = values.get(FarmingRate.CROP).orElse("");
        int index = picks.stream().map(CropRanking.Pick::crop).toList().indexOf(current);
        if (index < 0) {
            rank.clear();
        } else {
            rank.set(index + 1L);
        }
        if (!previous.isEmpty() && !previous.equals(leader.crop())) {
            triggers.fire(CHANGED, Map.of("crop", leader.crop(), "previous", previous));
        }
    }

    private static boolean happening(ValueReader reader) {
        return reader.get(FarmingRate.CROP).isPresent() || reader.get(SkyblockValues.MENU).filter(MENU::equals).isPresent();
    }

    static HudWidget widget() {
        var sample = CropRanking.rank(Map.of("Wheat", 55L, "Carrot", 0L), Map.of("Wheat", 7200L), "garden_xp", 1);
        return HudWidget.builder("garden.best_crop").hiddenByDefault()
                .placement(Placement.below(Id.of("garden.hud"), 4))
                .content(reader -> happening(reader) ? card(reader, false) : Element.EMPTY)
                .happening(BestCrop::happening)
                .preview(FarmingRate.CROP, "Wheat")
                .preview(DISPLAY, new Display(sample, true, 3, true))
                .build();
    }

    private static Element card(ValueReader reader, boolean panel) {
        var data = reader.get(DISPLAY).orElse(null);
        if (data == null) {
            return Element.EMPTY;
        }
        String current = reader.get(FarmingRate.CROP).orElse("");
        String contest = reader.get(ContestWatch.CROPS).orElse("");
        List<Element> rows = new ArrayList<>();
        for (var pick : data.picks()) {
            boolean farming = pick.crop().equals(current);
            if (panel || rows.size() < data.top() || (data.showCurrent() && farming)) {
                rows.add(row(pick, data.xp(), panel, farming, contest.contains(pick.crop())));
            }
        }
        if (rows.isEmpty()) {
            rows.add(Ui.hint("All crops maxed"));
        }
        if (panel) {
            return Ui.card(Ui.header(data.xp() ? "Garden XP/h · next tier" : "Time to next tier"), rows);
        }
        // Keep the configured picks together under the HUD's two-line folding limit.
        return Ui.card(Ui.header("Best crop"), List.of(Element.column(Ui.ROW_GAP, rows)));
    }

    private static Element row(CropRanking.Pick pick, boolean xp, boolean panel, boolean farming, boolean contest) {
        String icon = FarmingRate.TOOLS.values().stream().filter(c -> c.name().equals(pick.crop()))
                .map(FarmingRate.Crop::icon).findFirst().orElse("");
        String text = "Tier " + pick.target() + " in " + (pick.estimated() ? "~" : "")
                + SkyblockCalendar.countdown(Duration.ofSeconds(pick.seconds()));
        if (panel) {
            // The card's title names both numbers, and the crop's slot shows its tier.
            text = (pick.estimated() ? "~" : "") + (xp ? GardenHud.compact(pick.xpPerHour()) + " · " : "")
                    + SkyblockCalendar.countdown(Duration.ofSeconds(pick.seconds()));
        } else if (xp) {
            text += " · " + (pick.estimated() ? "~" : "") + GardenHud.compact(pick.xpPerHour()) + " XP/h";
        }
        Tone tone = farming ? Tone.ACCENT : Tone.NEUTRAL;
        Span detail = Span.of(text, tone.text());
        Span next = Span.of(contest ? " · Contest" : "", Tone.NEUTRAL.text());
        return icon.isEmpty() ? Ui.row(pick.crop(), detail, next) : Ui.itemRow(icon, pick.crop(), detail, next);
    }
}
