package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.function.Consumer;
import java.util.function.Supplier;

@RegisterFeature(id = "combat.superior_dragon", islands = {"combat_3"})
public final class SuperiorDragon implements Feature {
    public static final Setting<Boolean> TITLE = Setting.toggle("combat.superior_dragon.title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("combat.superior_dragon.sound", true);
    public static final Setting<Boolean> CHAT = Setting.toggle("combat.superior_dragon.chat", false);
    public static final Setting<Boolean> LATE_JOIN = Setting.toggle("combat.superior_dragon.late_join", true);
    public static final Setting<Boolean> EVERY_KIND = Setting.toggle("combat.superior_dragon.every_kind", false);
    public static final Setting<Long> TITLE_SECONDS = Setting.wholeNumber("combat.superior_dragon.title_seconds", 3, 1, 10).onlyIf(TITLE);

    public static final ValueKey<String> KIND = ValueKey.of("dragon.kind", String.class);
    public static final ValueKey<Boolean> SUPERIOR = ValueKey.of("dragon.superior", Boolean.class);
    public static final ValueKey<Long> MY_EYES = ValueKey.of("dragon.my_eyes", Long.class);
    public static final ValueKey<String> EYES_BY = ValueKey.of("dragon.eyes_by", String.class);
    public static final ValueKey<Long> SEEN_TOTAL = ValueKey.of("dragon.seen_total", Long.class);
    public static final ValueKey<Long> SUPERIOR_TOTAL = ValueKey.of("dragon.superior_total", Long.class);
    public static final ValueKey<Long> SINCE_SUPERIOR = ValueKey.of("dragon.since_superior", Long.class);
    public static final ValueKey<Double> SUPERIOR_SHARE = ValueKey.of("dragon.superior_share", Double.class);
    public static final ValueKey<Long> WITH_EYES_TOTAL = ValueKey.of("dragon.with_eyes_total", Long.class);
    public static final ValueKey<String> RECENT = ValueKey.of("dragon.recent", String.class);

    private record History(Tracker tracker) implements DragonBook.Store {
        public long total(String key) { return Math.round(tracker.total(key)); }
        public void add(String key, long amount) { tracker.add(key, amount); }
        public Optional<String> label(String key) { return tracker.label(key); }
        public void setLabel(String key, String value) { tracker.setLabel(key, value); }
    }

    private static final Told TOLD = new Told(Duration.ofMinutes(10));
    private Told.News news;
    private Altar altar = new Altar();
    private final List<Runnable> publishers = new ArrayList<>();
    private DragonBook book;
    private FeatureContext context;
    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource time;
    private final AreaTab areaTab = new AreaTab();

    @Override
    public void activate(FeatureContext context) {
        news = TOLD.open(context);
        this.context = context;
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        time = context.service(InstantSource.class);
        book = new DragonBook(new History(context.service(Trackers.class).tracker(Id.of("dragons"))));
        publish(KIND, () -> altar.current() == null ? null : altar.current().kind().label());
        publish(SUPERIOR, () -> altar.current() != null && altar.current().kind() == DragonKind.SUPERIOR);
        publish(MY_EYES, () -> altar.mine());
        publish(EYES_BY, () -> names(altar.others(), 0));
        publish(SEEN_TOTAL, book::total);
        publish(SUPERIOR_TOTAL, () -> book.count(DragonKind.SUPERIOR));
        publish(SINCE_SUPERIOR, book::sinceSuperior);
        publish(SUPERIOR_SHARE, () -> 100 * book.superiorShare());
        publish(WITH_EYES_TOTAL, book::withEyes);
        publish(RECENT, () -> String.join(",", book.recent()));
        refresh();
        for (var key : List.of(SkyblockValues.SERVER, SkyblockValues.ISLAND)) {
            context.own(values.observe(key, ignored -> restart()));
        }
        WarpMemory.onProfile(context, this::refresh, this::restart);
        listen(AreaBosses.EYE, match -> {
            altar.total(match.number("eyes"));
            refresh();
        });
        listen(DragonPatterns.MINE, match -> placed("You", match.number("eyes"), true));
        listen(DragonPatterns.OTHER, match -> placed(match.group("player"), match.number("eyes"), false));
        listen(DragonPatterns.RECOVERED, match -> {
            altar.recovered();
            refresh();
        });
        listen(AreaBosses.EGG, match -> {
            altar.reset();
            refresh();
        });
        listen(AreaBosses.SPAWN, match -> spawn(DragonKind.of(match.group("kind")), false));
        listen(AreaBosses.DOWN, match -> down());
        context.on(TabWidgetChanged.class, event -> event.widget().ifPresent(this::areaTab));
        context.service(SkyblockState.class).tabList().widgets().forEach(this::areaTab);
    }

    private <T> void publish(ValueKey<T> key, Supplier<T> read) {
        var publisher = context.own(values.publish(key));
        publishers.add(() -> {
            T value = read.get();
            if (value == null) publisher.clear();
            else publisher.set(value);
        });
    }

    private void restart() {
        areaTab.forget();
        altar = new Altar();
        refresh();
    }

    private void refresh() {
        publishers.forEach(Runnable::run);
    }

    private boolean inEnd() {
        return "combat_3".equals(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private void listen(TextPattern pattern, Consumer<TextMatch> handler) {
        context.own(context.service(ChatPatterns.class).on(context.featureId(), pattern, match -> {
            if (inEnd()) handler.accept(match);
        }));
    }

    private void areaTab(TabWidget widget) {
        if (inEnd()) areaTab.read(widget, this::tab);
    }

    private void tab(TabWidget widget) {
        if (!inEnd() || altar.current() != null) return;
        TextPattern pattern = switch (widget.name()) {
            case "Dragon" -> AreaBosses.DRAGON_TAB;
            case "Eyes placed" -> AreaBosses.EYES_TAB;
            default -> null;
        };
        if (pattern == null) return;
        var match = pattern.compiled().matcher(widget.header());
        var lines = widget.lines().iterator();
        while (!match.matches() || (pattern == AreaBosses.DRAGON_TAB && match.group("kind") == null)) {
            if (!lines.hasNext()) return;
            match.reset(lines.next());
        }
        if (pattern == AreaBosses.EYES_TAB) {
            altar.seen(Long.parseLong(match.group("eyes")));
            refresh();
        } else if (settings.get(LATE_JOIN)) {
            spawn(DragonKind.of(match.group("kind")), !altar.watched());
        }
    }

    private void placed(String player, long eyes, boolean mine) {
        if (altar.current() != null) return;
        if (mine) altar.mine(eyes);
        else altar.other(player, eyes);
        refresh();
        triggers.fire(Id.of("dragon.eye_placed"), Map.of("player", player, "eyes", eyes, "mine", mine));
    }

    /** The fight as one word, to know it again after a warp back to the same server. */
    private String fight(DragonKind kind) {
        return values.get(SkyblockValues.SERVER).orElse("") + " " + kind;
    }

    private void down() {
        var fight = altar.current();
        if (fight != null) news.over(fight(fight.kind()));
        Instant started = altar.started();
        altar.down();
        refresh();
        if (fight != null) {
            long seconds = Math.max(0, Duration.between(started, time.instant()).getSeconds());
            triggers.fire(Id.of("dragon.down"), Map.of("kind", fight.kind().label(), "seconds_alive", seconds));
        }
    }

    private void spawn(DragonKind kind, boolean late) {
        Instant now = time.instant();
        altar.spawned(kind, now, late).ifPresent(fight -> {
            if (news.again(fight(kind)) && late) {
                refresh();
                return;
            }
            long since = book.sinceSuperior();
            book.record(fight, now);
            refresh();
            triggers.fire(Id.of("dragon.spawned"), Map.of("kind", kind.label(), "my_eyes", fight.mine(),
                    "eyes_total", fight.total(), "late", late));
            if (kind == DragonKind.SUPERIOR) {
                triggers.fire(Id.of("dragon.superior"), Map.of("my_eyes", fight.mine(), "since_last", since, "late", late));
                alert(fight, since);
            } else if (settings.get(EVERY_KIND)) {
                alerts.chat(kind.label() + " Dragon · your eyes " + fight.mine() + "/8");
            }
        });
    }

    private void alert(Altar.Fight fight, long since) {
        // One title slot, last write wins. Replace AreaBosses' generic Dragon! on the next tick.
        if (settings.get(TITLE)) context.scheduler().after(1, () -> {
            if (altar.current() == fight && settings.get(TITLE)) {
                alerts.title(fight.late() ? "Superior Dragon here" : "SUPERIOR DRAGON",
                        fight.late() ? 2 : settings.get(TITLE_SECONDS));
            }
        });
        if (settings.get(SOUND)) {
            alerts.sound(Alerts.Sound.BELL);
            if (!fight.late()) context.scheduler().after(6, () -> {
                if (altar.current() == fight && settings.get(SOUND)) alerts.sound(Alerts.Sound.MOB);
            });
        }
        if (!settings.get(CHAT)) return;
        String others = names(fight.others(), fight.unknown());
        String line = fight.late() ? "Superior Dragon is here already (you joined late)"
                : "Superior Dragon! Your eyes: " + fight.mine() + "/8" + (others.isEmpty() ? "" : " · " + others);
        alerts.chat(line, String.format(Locale.ROOT,
                "Dragons since your last Superior: %d · Superiors: %d of %d (%.1f%%)",
                since, book.count(DragonKind.SUPERIOR), book.total(), 100 * book.superiorShare()));
    }

    private static String names(Map<String, Long> others, long unknown) {
        var names = new StringJoiner(", ");
        others.forEach((name, count) -> names.add(name + " " + count));
        if (unknown > 0) names.add(unknown + " unknown");
        return names.toString();
    }
}
