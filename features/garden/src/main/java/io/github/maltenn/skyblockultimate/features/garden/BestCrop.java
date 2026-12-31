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
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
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
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

@RegisterFeature(id = "garden.best_crop", islands = {"garden"}, ownOnly = true)
public final class BestCrop implements Feature {
    private static final String PREFIX = "garden.best_crop.";
    private static final String MENU = "crop_milestones";
    public static final Setting<String> MODE = Setting.choice(PREFIX + "mode", "garden_xp",
            "garden_xp", "next_tier", "coins");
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
    static final ValueKey<Long> COINS = ValueKey.of("garden.best_crop_coins_per_hour", Long.class);
    private static final Id CHANGED = Id.of("garden.best_crop.changed");

    // A change below first place must invalidate the cached HUD as well.
    private record Display(List<CropRanking.Pick> picks, boolean xp, int top, boolean showCurrent,
                           List<CropCoins.Row> coins, String average) {}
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
    private ValuePublisher<Long> coins;
    private ValuePublisher<Display> display;
    private Prices prices;
    private Tracker income;
    /** The header of the panel, which changes the order when clicked. */
    private Element header = Element.EMPTY;
    private Map<Integer, List<Tooltips.MenuLine>> toMax = Map.of();
    private String profile;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.CONTEST.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("garden.milestones"));
        triggers = context.service(Triggers.class);
        prices = context.service(Prices.class);
        income = context.service(Trackers.class).tracker(Id.of("garden.income"));
        coins = context.own(values.publish(COINS));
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
            var open = event.menu().filter(menu -> MENU.equals(menu.type()));
            toMax = open.map(menu -> toMax(menu, CropMilestones.read(tracker))).orElse(Map.of());
            if (open.isPresent()) {
                refresh();
            }
        });
        context.on(TabWidgetChanged.class, EventPriority.LATE, event -> {
            if (event.name().equals("Crop Milestones")) {
                refresh();
            }
        });
        context.scheduler().every(100, this::refresh);
        context.on(PricesUpdated.class, ignored -> refresh());
        context.own(values.observe(FarmingRate.SOURCE, ignored -> refresh()));
        context.own(context.service(Tooltips.class).addMenu(context.featureId(), (menu, item) ->
                toMax.isEmpty() || !MENU.equals(menu.type()) ? List.of() : toMax.getOrDefault(item.slot(), List.of())));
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
                        ? panel() : Element.EMPTY, this::part));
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
        String average = average(saved.counts());
        var pace = CropPace.of(values, saved.rates());
        var earned = mode.equals("coins") ? CropCoins.rank(saved.rates(), income, prices,
                values.get(FarmingRate.SOURCE).orElse("insta_sell"), settings.get(INCLUDE_ESTIMATED), pace) : List.<CropCoins.Row>of();
        // Without a single price the order by tier stands in for the one by coins.
        var picks = !earned.isEmpty() ? List.<CropRanking.Pick>of() : CropRanking.rank(saved.counts(), saved.rates(),
                mode.equals("coins") ? "next_tier" : mode, settings.get(LOOKAHEAD).intValue(),
                settings.get(INCLUDE_ESTIMATED), pace);
        if (!earned.isEmpty()) {
            eta.clear();
            xp.clear();
            coins.set(earned.getFirst().perHour());
            display.set(new Display(picks, false, settings.get(TOP).intValue(), settings.get(SHOW_CURRENT), earned, average));
            leader(earned.getFirst().crop(), earned.getFirst().estimated(), previous,
                    earned.stream().map(CropCoins.Row::crop).toList());
            return;
        }
        coins.clear();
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
        display.set(new Display(picks, mode.equals("garden_xp"), settings.get(TOP).intValue(), settings.get(SHOW_CURRENT),
                List.of(), average));
        if (picks.isEmpty()) {
            return;
        }
        var leader = picks.getFirst();
        eta.set(leader.seconds());
        xp.set(leader.xpPerHour());
        leader(leader.crop(), leader.estimated(), previous, picks.stream().map(CropRanking.Pick::crop).toList());
    }

    private void leader(String crop, boolean guess, String previous, List<String> order) {
        best.set(crop);
        estimated.set(guess);
        String current = values.get(FarmingRate.CROP).orElse("");
        int index = order.indexOf(current);
        if (index < 0) {
            rank.clear();
        } else {
            rank.set(index + 1L);
        }
        if (!previous.isEmpty() && !previous.equals(crop)) {
            triggers.fire(CHANGED, Map.of("crop", crop, "previous", previous));
        }
    }

    private void nextOrder() {
        settings.set(MODE, switch (settings.get(MODE)) {
            case "garden_xp" -> "next_tier";
            case "next_tier" -> "coins";
            default -> "garden_xp";
        });
    }

    /** The mean of all crops, once every one of them is known. */
    static String average(Map<String, Long> counts) {
        if (!counts.keySet().containsAll(MilestoneTable.CROPS.keySet())) return "";
        return String.format(Locale.ROOT, "%.1f", MilestoneTable.CROPS.entrySet().stream()
                .mapToInt(e -> e.getValue().progress(counts.get(e.getKey())).tier()).average().orElse(0));
    }

    /** What is left to the last tier, under each crop of the menu. */
    static Map<Integer, List<Tooltips.MenuLine>> toMax(Menu menu, CropMilestones.Saved saved) {
        Map<Integer, List<Tooltips.MenuLine>> lines = new HashMap<>();
        for (var item : menu.items()) {
            String crop = CropMilestones.crop(item.name()).orElse(null);
            Long count = crop == null ? null : saved.counts().get(crop);
            if (count == null || item.lore().isEmpty()) continue;
            long left = MilestoneTable.CROPS.get(crop).total(MilestoneTable.MAX) - count;
            if (left <= 0) continue;
            long rate = saved.rates().getOrDefault(crop, 0L);
            String text = String.format(Locale.ROOT, "To tier %d: %,d crops", MilestoneTable.MAX, left)
                    + (rate > 0 ? " · " + SkyblockCalendar.countdown(Duration.ofSeconds(
                    (long) Math.ceil(left * 3600.0 / rate))) + " of farming" : "");
            lines.put(item.slot(), List.of(new Tooltips.MenuLine(item.lore().size() - 1,
                    new TooltipLine(text, TooltipLine.GRAY))));
        }
        return Map.copyOf(lines);
    }

    private static boolean happening(ValueReader reader) {
        return reader.get(FarmingRate.CROP).isPresent() || reader.get(SkyblockValues.MENU).filter(MENU::equals).isPresent();
    }

    static HudWidget widget() {
        var sample = CropRanking.rank(Map.of("Wheat", 55L, "Carrot", 0L), Map.of("Wheat", 7200L), "garden_xp", 1);
        return HudWidget.builder("garden.best_crop").hiddenByDefault()
                .placement(Placement.below(Id.of("garden.hud"), 4))
                .content(reader -> happening(reader) ? card(reader) : Element.EMPTY)
                .happening(BestCrop::happening)
                .preview(FarmingRate.CROP, "Wheat")
                .preview(DISPLAY, new Display(sample, true, 3, true, List.of(), ""))
                .build();
    }

    /** The XP of each crop's line, for the pointer. */
    private final Map<Element, PanelPart> perHour = new IdentityHashMap<>();

    private Optional<PanelPart> part(Element element) {
        return element == header ? Optional.of(PanelPart.local(this::nextOrder)) : Optional.ofNullable(perHour.get(element));
    }

    private Element panel() {
        perHour.clear();
        var data = values.get(DISPLAY).orElse(null);
        if (data == null) return Element.EMPTY;
        header = Ui.header(!data.coins().isEmpty() ? "Coins/h" : "Time to next tier");
        List<Element> rows = rows(values, data, true);
        for (int i = 0; i < data.picks().size(); i++) {
            var pick = data.picks().get(i);
            if (pick.xpPerHour() <= 0) continue;
            Element card = Ui.card(Ui.header(pick.crop()), List.of(Ui.row("Garden XP/h",
                    (pick.estimated() ? "~" : "") + GardenHud.compact(pick.xpPerHour()))));
            perHour.put(rows.get(i), PanelPart.card(shift -> card));
        }
        shorten(rows, data);
        if (!data.average().isEmpty()) rows.add(Ui.row("Average tier", data.average()));
        if (data.xp() && !data.picks().isEmpty()) rows.add(Ui.hint("Most Garden XP/h first"));
        rows.add(Ui.hint("Click the title to re-sort"));
        return Ui.card(header, rows);
    }

    /** Leaves the best few and the crop on the field: the rest is what the menu itself shows. */
    private void shorten(List<Element> rows, Display data) {
        int all = rows.size();
        if (all <= PANEL_ROWS + 1) return;
        String farming = values.get(FarmingRate.CROP).orElse("");
        for (int i = all - 1; i >= PANEL_ROWS; i--) {
            String crop = data.coins().isEmpty() ? data.picks().get(i).crop() : data.coins().get(i - data.picks().size()).crop();
            if (!crop.equals(farming)) rows.remove(i);
        }
        rows.add(Ui.hint("+" + (all - rows.size()) + " more"));
    }

    private static final int PANEL_ROWS = 5;

    private static Element card(ValueReader reader) {
        var data = reader.get(DISPLAY).orElse(null);
        if (data == null) {
            return Element.EMPTY;
        }
        // Keep the configured picks together under the HUD's two-line folding limit.
        return Ui.card(Ui.header("Best crop"), List.of(Element.column(Ui.ROW_GAP, rows(reader, data, false))));
    }

    private static List<Element> rows(ValueReader reader, Display data, boolean panel) {
        String current = reader.get(FarmingRate.CROP).orElse("");
        String contest = reader.get(ContestWatch.CROPS).orElse("");
        List<Element> rows = new ArrayList<>();
        for (var pick : data.picks()) {
            boolean farming = pick.crop().equals(current);
            if (panel || rows.size() < data.top() || (data.showCurrent() && farming)) {
                rows.add(row(pick, data.xp(), panel, farming, contest.contains(pick.crop())));
            }
        }
        for (var earned : data.coins()) {
            boolean farming = earned.crop().equals(current);
            if (panel || rows.size() < data.top() || (data.showCurrent() && farming)) {
                rows.add(line(earned.crop(), (earned.estimated() ? "~" : "") + GardenHud.compact(earned.perHour())
                        + (panel ? "" : " coins/h"), farming, contest.contains(earned.crop())));
            }
        }
        if (rows.isEmpty()) {
            rows.add(Ui.hint("All crops maxed"));
        }
        return rows;
    }

    private static Element row(CropRanking.Pick pick, boolean xp, boolean panel, boolean farming, boolean contest) {
        String about = pick.estimated() ? "~" : "";
        String time = SkyblockCalendar.countdown(Duration.ofSeconds(pick.seconds()));
        // On the panel the title names the number, the crop's slot shows its tier and the pointer its XP.
        String text = panel ? about + time
                : "Tier " + pick.target() + " in " + about + time
                        + (xp ? " · " + about + GardenHud.compact(pick.xpPerHour()) + " XP/h" : "");
        return line(pick.crop(), text, farming, contest);
    }

    private static Element line(String crop, String text, boolean farming, boolean contest) {
        String icon = FarmingRate.TOOLS.values().stream().filter(c -> c.name().equals(crop))
                .map(FarmingRate.Crop::icon).findFirst().orElse(crop.equals("Moonflower") ? "blue_orchid" : "");
        Span detail = farming ? Ui.keySpan(text) : Span.of(text, Tone.NEUTRAL.text());
        Span next = Span.of(contest ? " · Contest" : "", Tone.NEUTRAL.text());
        return icon.isEmpty() ? Ui.row(crop, detail, next) : Ui.itemRow(icon, crop, detail, next);
    }
}
