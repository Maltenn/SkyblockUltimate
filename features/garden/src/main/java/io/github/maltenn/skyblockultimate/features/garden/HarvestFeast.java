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
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.ElectionUpdated;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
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
import java.util.Objects;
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

    static final ValueKey<Boolean> ON = ValueKey.of("garden.feast_on", Boolean.class);
    static final ValueKey<Boolean> GRAND = ValueKey.of("garden.feast_grand", Boolean.class);
    static final ValueKey<Boolean> IN_SEASON = ValueKey.of("garden.feast_crop_counts", Boolean.class);
    static final ValueKey<Long> SEASONING = ValueKey.of("garden.feast_seasoning", Long.class);
    private static final Id STEP = Id.of("garden.feast_step");

    /**
     * @param ends time left of the feast itself, empty outside of one
     * @param known whether Ted's crops are known, else {@code current} holds those seen dropping
     */
    private record Panel(String title, String ends, boolean known, List<String> current, String left,
                         List<String> upcoming, long seasoning) {}

    private ValuePublisher<String> crops;
    private ValuePublisher<String> next;
    private ValuePublisher<Boolean> outdated;
    private ValuePublisher<Boolean> on;
    private ValuePublisher<Boolean> grand;
    private ValuePublisher<Boolean> inSeason;
    private ValuePublisher<Long> seasoning;
    private ValuePublisher<Panel> panel;
    private Election election;
    /** Crops whose own ingredient dropped this SkyBlock month, before Ted told anything. */
    private List<String> seen = List.of();
    private long seenUntil;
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
        on = context.own(values.publish(ON));
        grand = context.own(values.publish(GRAND));
        inSeason = context.own(values.publish(IN_SEASON));
        seasoning = context.own(values.publish(SEASONING));
        panel = context.own(values.publish(PANEL));
        election = context.service(Election.class);
        context.on(ElectionUpdated.class, ignored -> refresh());
        context.own(context.service(ChatPatterns.class).on(context.featureId(), RareCropPatterns.CROP, this::dropped));
        context.own(values.observe(FarmingRate.CROP, ignored -> refresh()));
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
                .preview(PANEL, new Panel("Harvest Feast", "24h 00m", true,
                        List.of("Melon", "Carrot", "Potato", "Cactus"), "3h 20m", List.of("Wheat in 3h 20m"), 34)).build()));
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
        seenUntil = (long) tracker.total("seen_until");
        seen = tracker.label("seen").stream().flatMap(s -> List.of(s.split(",")).stream())
                .filter(FeastRead.ICONS::containsKey).toList();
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

    /** An ingredient names a crop of the season. Seasoning goes into the stew by itself, one a drop. */
    private void dropped(TextMatch line) {
        String item = line.group("item").strip();
        long now = clock.instant().getEpochSecond();
        var feast = FeastSeason.at(clock.instant(), election.snapshot());
        if (item.equals("Seasoning") && feast.isPresent()) {
            long before = counted(feast.get());
            tracker.replace("seasoning_feast", feast.get().start());
            tracker.replace("seasoning", before + 1);
            if (FeastSeason.step(before) == before + 1) triggers.fire(STEP, Map.of("seasoning", before + 1));
        }
        var held = values.get(SkyblockValues.HELD_ITEM);
        FeastSeason.cropOf(item).filter(crop -> PestDrops.feastPest(item, held).isEmpty()).ifPresent(crop -> {
            if (now >= seenUntil) seen = List.of();
            if (seen.contains(crop)) return;
            var next = new ArrayList<>(seen);
            next.add(crop);
            seen = List.copyOf(next);
            seenUntil = FeastBook.nextMonth(now);
            tracker.setLabel("seen", String.join(",", seen));
            tracker.replace("seen_until", seenUntil);
        });
        refresh();
    }

    private long counted(FeastSeason feast) {
        return (long) tracker.total("seasoning_feast") == feast.start() ? (long) tracker.total("seasoning") : 0;
    }

    private void refresh() {
        long now = clock.instant().getEpochSecond();
        book.roll(now);
        var feast = FeastSeason.at(clock.instant(), election.snapshot());
        boolean stale = book.outdated(now);
        List<String> current = stale ? List.of() : book.current();
        List<String> upcoming = stale ? List.of() : book.upcoming(now, settings.get(ROWS));
        String names = String.join(", ", current);
        String first = upcoming.isEmpty() ? null : upcoming.getFirst();
        update(CROPS, crops, names);
        update(NEXT, next, first);
        update(OUTDATED, outdated, stale);
        update(ON, on, feast.isPresent());
        update(GRAND, grand, feast.filter(FeastSeason::grand).isPresent());
        long stew = feast.map(this::counted).orElse(0L);
        update(SEASONING, seasoning, feast.isPresent() ? stew : null);
        List<String> dropping = now < seenUntil ? seen : List.of();
        String farmed = values.get(FarmingRate.CROP).map(FeastRead::crop).orElse("");
        update(IN_SEASON, inSeason, farmed.isEmpty() ? null : current.contains(farmed) || dropping.contains(farmed) ? Boolean.TRUE
                : current.isEmpty() ? null : Boolean.FALSE);
        boolean known = !current.isEmpty();
        // Outside a feast only what Ted told is worth a card. In one, the calendar is known without him.
        if ((!known && upcoming.isEmpty() && (feast.isEmpty() || farmed.isEmpty() && dropping.isEmpty()))
                || !settings.get(ANYWHERE) && !values.get(SkyblockValues.ISLAND).orElse("").equals("garden")) {
            if (values.get(PANEL).isPresent()) panel.clear();
            return;
        }
        String left = known ? FeastBook.countdown(book.changesAt().orElseThrow() - now) : "";
        update(PANEL, panel, new Panel(feast.map(FeastSeason::title).orElse("Harvest Feast"),
                feast.map(f -> FeastBook.countdown(f.end() - now)).orElse(""), known || feast.isEmpty(),
                known ? current : dropping, left, upcoming, stew));
    }

    private <T> void update(ValueKey<T> key, ValuePublisher<T> publisher, T value) {
        if (Objects.equals(values.get(key).orElse(null), value)) return;
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private static Element card(Panel p) {
        List<Element> rows = new ArrayList<>();
        if (!p.ends.isEmpty()) rows.add(Ui.row("Ends in", p.ends));
        if (!p.current.isEmpty()) {
            rows.add(CropIcons.row("In season", p.current, null));
        }
        if (!p.known) rows.add(Ui.hint("Ask Ted for the crops"));
        for (String line : p.upcoming) {
            int split = line.indexOf(" in ");
            String crop = line.substring(0, split);
            rows.add(Ui.itemRow(FeastRead.ICONS.get(crop), crop, line.substring(split + 1)));
        }
        if (p.seasoning > 0) {
            long step = FeastSeason.step(p.seasoning);
            rows.add(Ui.row("Seasoning", p.seasoning + (step == 0 ? "" : "/" + step)));
        }
        Element left = p.current.isEmpty() || p.left.isEmpty() ? Element.EMPTY : Ui.value(p.left + " left");
        return Ui.card(Ui.header(p.title, left), rows);
    }
}
