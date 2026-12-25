package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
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
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.features.world.VerminBook.Kind;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "world.rift_vermin", islands = {RiftTime.ISLAND})
public final class RiftVermin implements Feature {
    private static final String PREFIX = "world.rift_vermin.", VACUUM = "TURBOMAX_VACUUM";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Boolean> EVERYWHERE = Setting.toggle(PREFIX + "show_everywhere", false);
    public static final Setting<Long> GOAL = Setting.wholeNumber(PREFIX + "goal", 0, 0, 100000);
    public static final Setting<Long> MINUTES = Setting.wholeNumber(PREFIX + "recent_minutes", 10, 1, 60);
    public static final Setting<Boolean> ALERT = Setting.toggle(PREFIX + "alert", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", false);

    public static final ValueKey<Long> SILVERFISH = ValueKey.of("world.vermin_silverfish", Long.class);
    public static final ValueKey<Long> SPIDER = ValueKey.of("world.vermin_spider", Long.class);
    public static final ValueKey<Long> FLY = ValueKey.of("world.vermin_fly", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("world.vermin_total", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("world.vermin_session", Long.class);
    public static final ValueKey<Long> BIN = ValueKey.of("world.vermin_bin", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("world.vermin_left", Long.class);
    public static final ValueKey<Long> RATE = ValueKey.of("world.vermin_per_hour", Long.class);
    private static final Setting<Boolean> ENABLED = Setting.toggle("world.rift_vermin.enabled", true);
    /** Session counts and the recent rate go on at the next visit. */
    private static final AcrossWarps<VerminBook> BOOKS = new AcrossWarps<>(VerminBook::new);
    private record Count(long lifetime, long session) {}
    private record View(List<Count> counts, long bin, long goal, long left, String recent, boolean sync) {}
    private static final ValueKey<View> VIEW = ValueKey.of("world.vermin_card", View.class);

    private FeatureContext context;
    private InstantSource clock;
    private Settings settings;
    private Values values;
    private Tracker tracker;
    private VerminBook book;
    private ValuePublisher<Long> silverfish, spider, fly, total, session, bin, left, rate;
    private ValuePublisher<View> view;
    private Subscription widget, timer, expiry;
    private VerminMarks marks;
    private boolean waiting, holding, seen, goalAnnounced;
    /** The first vacuum read after a start only says where the counts stand. */
    private boolean baseline;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_rift_vermin"));
        silverfish = context.own(values.publish(SILVERFISH));
        spider = context.own(values.publish(SPIDER));
        fly = context.own(values.publish(FLY));
        total = context.own(values.publish(TOTAL));
        session = context.own(values.publish(SESSION));
        bin = context.own(values.publish(BIN));
        left = context.own(values.publish(LEFT));
        rate = context.own(values.publish(RATE));
        view = context.own(values.publish(VIEW));
        context.own(() -> {
            if (widget != null) widget.close();
            if (timer != null) timer.close();
            if (!settings.get(ENABLED)) BOOKS.of(values).forget();
        });
        marks = new VerminMarks(context);
        context.on(MobsUpdated.class, ignored -> marks.read());
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> aim()));
        context.own(values.observe(SkyblockValues.AREA, ignored -> aim()));
        context.own(settings.onChange(OUTLINE, ignored -> aim()));
        aim();
        start(false);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> start(id.isEmpty())));
        context.on(ProfileChanged.class, event -> {
            if (event.previous().isPresent()) start(true);
        });
        context.own(context.service(ChatPatterns.class).on(context.featureId(), VerminPatterns.VACUUMED,
                match -> Kind.parse(match.group("kind")).ifPresent(this::kill)));
        context.on(InventorySnapshot.class, this::inventory);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::menu));
        context.service(SkyblockState.class).menu().ifPresent(this::menu);
        context.own(values.observe(SkyblockValues.AREA, ignored -> refresh()));
        for (var setting : List.of(HUD, EVERYWHERE, GOAL, MINUTES))
            context.own(settings.onChange(setting, ignored -> refresh()));
    }

    /** Marks belong to the vacuum in the hand, where vermin live. */
    private void aim() {
        marks.want(settings.get(OUTLINE) && inside()
                && values.get(SkyblockValues.HELD_ITEM).filter(item -> item.id().equals(VACUUM)).isPresent());
    }

    private boolean inside() {
        return values.get(SkyblockValues.AREA).filter(a -> VerminPatterns.AREA.compiled().matcher(a).matches()).isPresent();
    }

    private void start(boolean waiting) {
        this.waiting = waiting;
        book = waiting ? new VerminBook() : values.get(SkyblockValues.PROFILE_ID)
                .map(id -> BOOKS.of(values, id)).orElseGet(VerminBook::new);
        holding = false;
        baseline = true;
        seen = !waiting && tracker.label("vacuum_seen").isPresent();
        if (!waiting) {
            for (Kind kind : Kind.values())
                tracker.label(kind.label()).ifPresent(value -> book.restore(kind, value));
            // The kept book still has its goal, so nothing would tell that it was reached on an earlier visit.
            book.goal(settings.get(GOAL));
            goalAnnounced = book.leftTotal() == 0;
        }
        if (waiting) {
            if (expiry != null) expiry.close();
            expiry = null;
            for (var publisher : List.of(silverfish, spider, fly, total, session, bin, left, rate)) publisher.clear();
            view.clear();
            if (timer != null) timer.close();
            timer = null;
        } else refresh();
    }

    private void kill(Kind kind) {
        if (waiting) return;
        book.kill(kind, clock.millis());
        save(kind);
        refresh();
        context.service(Triggers.class).fire(Id.of("world.vermin_vacuumed"), Map.of(
                "kind", kind.display, "kind_total", book.lifetime(kind),
                "total", book.total(), "session", book.session()));
        checkGoal();
    }

    private void save(Kind kind) {
        tracker.setLabel(kind.label(), Long.toString(book.lifetime(kind)));
    }

    private void inventory(InventorySnapshot snapshot) {
        if (waiting) return;
        var vacuum = snapshot.slots().values().stream().filter(item -> item.id().equals(VACUUM))
                .findFirst();
        if (vacuum.isEmpty() && !holding) return;
        holding = vacuum.isPresent();
        vacuum.ifPresent(item -> {
            if (!seen) tracker.setLabel("vacuum_seen", "true");
            seen = true;
            for (Kind kind : Kind.values()) {
                item.number(kind.field).ifPresent(number -> {
                    book.snapshot(kind, number.longValue());
                    save(kind);
                });
            }
        });
        refresh();
        if (vacuum.isPresent() && baseline) {
            baseline = false;
            goalAnnounced |= book.leftTotal() == 0;
        } else checkGoal();
    }

    private void checkGoal() {
        if (goalAnnounced || book.goal() == 0 || book.leftTotal() > 0) return;
        goalAnnounced = true;
        context.service(Triggers.class).fire(Id.of("world.vermin_goal_reached"), Map.of("goal", book.goal()));
        if (settings.get(ALERT)) context.service(Alerts.class).line("Vermin goal reached · " + book.goal(), 3);
        if (settings.get(SOUND)) context.service(Alerts.class).sound(Alerts.Sound.PING);
    }

    private void menu(Menu menu) {
        if (waiting || menu.items().isEmpty() || !VerminPatterns.BIN.compiled().matcher(menu.title()).matches()) return;
        Map<String, Long> lines = new HashMap<>();
        for (var item : menu.items()) {
            for (String line : item.lore()) {
                var match = VerminPatterns.BIN_LINE.compiled().matcher(line);
                if (match.matches())
                    lines.put(match.group("kind"), Long.parseLong(match.group("count").replace(",", "")));
            }
        }
        book.bin(lines, true);
        tracker.setLabel("bin_seen", "true");
        refresh();
    }

    private void refresh() {
        if (waiting) return;
        if (book.goal() != settings.get(GOAL)) {
            book.goal(settings.get(GOAL));
            goalAnnounced = book.leftTotal() == 0;
        }
        silverfish.set(book.lifetime(Kind.SILVERFISH));
        spider.set(book.lifetime(Kind.SPIDER));
        fly.set(book.lifetime(Kind.FLY));
        total.set(book.total());
        session.set(book.session());
        if (book.binRead()) bin.set(book.binTotal());
        else bin.clear();
        if (book.goal() > 0) left.set(book.leftTotal());
        else left.clear();
        long minutes = settings.get(MINUTES);
        long now = clock.millis();
        var recent = book.recent(now, minutes);
        if (recent.perHour() > 0) rate.set(recent.perHour());
        else rate.clear();
        boolean visible = settings.get(HUD) && (holding || recent.kills() > 0
                || settings.get(EVERYWHERE) || inside());
        if (visible) {
            List<Count> counts = new ArrayList<>();
            for (Kind kind : Kind.values()) counts.add(new Count(book.lifetime(kind), book.session(kind)));
            String progress = recent.kills() + " kills in " + minutes + " min · "
                    + (recent.perHour() == 0 ? "—" : recent.perHour()) + " kills/h";
            view.set(new View(List.copyOf(counts), book.binRead() ? book.binTotal() : -1, book.goal(),
                    book.leftTotal(), progress, !seen && tracker.label("bin_seen").isEmpty()));
        } else view.clear();
        if (visible && recent.kills() > 0 && timer == null) timer = context.scheduler().every(20, this::refresh);
        if ((!visible || recent.kills() == 0) && timer != null) {
            timer.close();
            timer = null;
        }
        // With no card, expire samples for rules without a repeating HUD task.
        if (expiry != null) expiry.close();
        expiry = null;
        if (!visible && recent.kills() >= 3) {
            int ticks = (int) Math.ceilDiv(recent.nextExpiry() - now, 50L);
            expiry = context.scheduler().after(ticks, this::refresh);
        }
        if (!settings.get(HUD) && widget != null) {
            widget.close();
            widget = null;
        } else if (settings.get(HUD) && widget == null) {
            widget = context.service(Hud.class).add(HudWidget.builder("world.rift_vermin").takesTurns("world.rift_effigies", 35).name("Vermin")
                    .show(Show.WHEN_ACTIVE).activity(VIEW).happening(r -> r.get(VIEW).isPresent())
                    .preview(VIEW, new View(List.of(new Count(27, 4), new Count(8, 1), new Count(19, 2)), 12, 100, 46,
                            "7 in 10 min · 42/h", false))
                    .content(r -> r.get(VIEW).map(RiftVermin::card).orElse(Element.EMPTY)).build());
        }
    }

    private static Element card(View view) {
        Tone tone = view.goal > 0 && view.left == 0 ? Tone.SUCCESS : Tone.ACCENT;
        List<Element> rows = new ArrayList<>();
        for (Kind kind : Kind.values()) {
            Count count = view.counts.get(kind.ordinal());
            rows.add(Ui.row(kind.display, Span.of(Long.toString(count.lifetime), tone.text()),
                    Span.of(" · +" + count.session + " now", Tone.INFO.text())));
        }
        if (view.bin >= 0) rows.add(Ui.row("In the bin", Long.toString(view.bin), tone));
        if (view.goal > 0) {
            rows.add(Ui.row("Left to goal", Long.toString(view.left), tone));
            rows.add(Ui.meter(1 - (float) view.left / view.goal, tone));
        }
        rows.add(Ui.hint("Recent · " + view.recent));
        if (view.sync) rows.add(Ui.hint("Open the Vermin Bin to sync"));
        return Ui.card(Ui.header("Vermin"), rows);
    }
}
