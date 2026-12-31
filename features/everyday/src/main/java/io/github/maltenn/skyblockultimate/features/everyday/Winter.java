package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@RegisterFeature(id = "everyday.winter", islands = {"winter", "jerrys_workshop"})
public final class Winter implements Feature {
    private static final String ID = "everyday.winter";
    private static final String LABEL = "Island closes in";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Long> CLOSE_CARD_MINUTES = Setting.wholeNumber(ID + ".close_card_minutes", 30, 0, 120).onlyIf(HUD);
    public static final Setting<Boolean> CLOSE_ALERT = Setting.toggle(ID + ".close_alert", true);
    public static final Setting<Long> CLOSE_ALERT_MINUTES = Setting.wholeNumber(ID + ".close_alert_minutes", 5, 1, 60);
    public static final Setting<Boolean> REINDRAKE_ALERT = Setting.toggle(ID + ".reindrake_alert", true);
    public static final Setting<Boolean> OWN_ALERT = Setting.toggle(ID + ".reindrake_own", false).onlyIf(REINDRAKE_ALERT);
    public static final Setting<Long> REINDRAKE_SECONDS = Setting.wholeNumber(ID + ".reindrake_seconds", 90, 15, 600);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);
    /** Off: the scoreboard says all of it already. */
    public static final Setting<Boolean> DEFENSE_CARD = Setting.toggle(ID + ".defense_card", false);
    public static final Setting<Boolean> WAVE_ALERT = Setting.toggle(ID + ".wave_alert", false);

    static final ValueKey<Long> WORKSHOP_CLOSES_IN = ValueKey.of("winter.workshop_closes_in", Long.class);
    static final ValueKey<Boolean> REINDRAKE_ACTIVE = ValueKey.of("winter.reindrake_active", Boolean.class);
    static final ValueKey<String> REINDRAKE_BY = ValueKey.of("winter.reindrake_by", String.class);
    static final ValueKey<Boolean> REINDRAKE_DOUBLE = ValueKey.of("winter.reindrake_double", Boolean.class);
    static final ValueKey<Boolean> REINDRAKE_OWN = ValueKey.of("winter.reindrake_own", Boolean.class);
    static final ValueKey<Long> REINDRAKES_SEEN = ValueKey.of("winter.reindrakes_seen", Long.class);
    static final ValueKey<Long> WAVE = ValueKey.of("winter.wave", Long.class);
    static final ValueKey<Long> NEXT_WAVE = ValueKey.of("winter.next_wave", Long.class);
    static final ValueKey<Long> MAGMA_LEFT = ValueKey.of("winter.magma_left", Long.class);
    static final ValueKey<Long> DAMAGE = ValueKey.of("winter.damage", Long.class);
    static final ValueKey<Long> CUBE_DAMAGE = ValueKey.of("winter.cube_damage", Long.class);
    static final ValueKey<Long> EVENT_START = ValueKey.of("winter.event_start", Long.class);
    static final ValueKey<WinterCard> CARD = ValueKey.of("winter.card", WinterCard.class);

    private static final class Output<T> {
        private final ValuePublisher<T> publisher;
        private T last;

        Output(FeatureContext context, ValueKey<T> key) {
            publisher = context.own(context.service(Values.class).publish(key));
        }

        void update(T value) {
            if (Objects.equals(last, value)) return;
            last = value;
            if (value == null) publisher.clear();
            else publisher.set(value);
        }
    }

    private Output<Long> workshopClosesIn;
    private Output<Boolean> reindrakeActive;
    private Output<String> reindrakeBy;
    private Output<Boolean> reindrakeDouble;
    private Output<Boolean> reindrakeOwn;
    private Output<Long> reindrakesSeen;
    private Output<Long> wave;
    private Output<Long> nextWave;
    private Output<Long> magmaLeft;
    private Output<Long> damage;
    private Output<Long> cubeDamage;
    private Output<Long> eventStart;
    private Output<WinterCard> card;
    private WinterBook book;
    private Settings settings;
    private InstantSource clock;
    private Scheduler scheduler;
    private Subscription timer;
    private Alerts alerts;
    private Triggers triggers;

    @Override
    public void activate(FeatureContext context) {
        book = new WinterBook();
        timer = null;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        scheduler = context.scheduler();
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        workshopClosesIn = new Output<>(context, WORKSHOP_CLOSES_IN);
        reindrakeActive = new Output<>(context, REINDRAKE_ACTIVE);
        reindrakeBy = new Output<>(context, REINDRAKE_BY);
        reindrakeDouble = new Output<>(context, REINDRAKE_DOUBLE);
        reindrakeOwn = new Output<>(context, REINDRAKE_OWN);
        reindrakesSeen = new Output<>(context, REINDRAKES_SEEN);
        wave = new Output<>(context, WAVE);
        nextWave = new Output<>(context, NEXT_WAVE);
        magmaLeft = new Output<>(context, MAGMA_LEFT);
        damage = new Output<>(context, DAMAGE);
        cubeDamage = new Output<>(context, CUBE_DAMAGE);
        eventStart = new Output<>(context, EVENT_START);
        card = new Output<>(context, CARD);

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), WinterPatterns.CAUGHT, match -> book.caught(clock.millis())));
        context.own(chat.on(context.featureId(), WinterPatterns.SPAWN,
                match -> summon(match.group("player"), "two".equalsIgnoreCase(match.group("count")))));
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar().lines()));
        context.on(TabWidgetChanged.class, event -> {
            if (LABEL.equals(event.name())) tab(event.widget());
        });
        for (Setting<?> setting : List.of(HUD, CLOSE_CARD_MINUTES, CLOSE_ALERT, CLOSE_ALERT_MINUTES,
                REINDRAKE_ALERT, OWN_ALERT, REINDRAKE_SECONDS, SOUND, DEFENSE_CARD, WAVE_ALERT)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Jerry's Workshop")
                .placement(Placement.below(Id.of("everyday.frozen_treasure"), 4)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(CARD).happening(v -> v.get(CARD).isPresent()).content(WinterCard::content)
                .preview(CARD, new WinterCard(240L, "Georeek",
                        new WinterBook.Defense(3L, null, null, 13804L, null, null))).build()));
        tab(context.service(SkyblockState.class).tabList().widget(LABEL));
    }

    private void tab(Optional<TabWidget> widget) {
        var match = WinterPatterns.CLOSE.compiled().matcher(widget.map(TabWidget::header).orElse(""));
        book.tab(clock.instant().getEpochSecond(), match.matches() ? WinterPatterns.seconds(match.group("time")) : null);
        refresh();
    }

    private void summon(String player, boolean twice) {
        var spawn = book.summon(player, twice, clock.millis());
        refresh();
        triggers.fire(Id.of("winter.reindrake"), Map.of("player", player, "double", twice, "own", spawn.own()));
        if (settings.get(REINDRAKE_ALERT) && (!spawn.own() || settings.get(OWN_ALERT))) {
            alerts.notice("minecraft:dragon_egg", (twice ? "Two Reindrakes! " : "Reindrake! ") + player, 2.0);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
        }
    }

    private void sidebar(List<String> lines) {
        var d = WinterBook.Defense.read(lines);
        boolean rose = book.sidebar(d);
        wave.update(d.wave());
        nextWave.update(d.next());
        magmaLeft.update(d.magma());
        damage.update(d.damage());
        cubeDamage.update(d.cube());
        eventStart.update(d.start());
        showCard();
        if (rose) {
            triggers.fire(Id.of("winter.wave"), Map.of("wave", d.wave()));
            if (settings.get(WAVE_ALERT)) alerts.asked("Wave " + d.wave(), 2);
        }
    }

    private void refresh() {
        long minutes = settings.get(CLOSE_ALERT_MINUTES);
        boolean crossing = book.crossing(clock.instant(), minutes * 60);
        workshopClosesIn.update(book.left);
        if (crossing) {
            if (settings.get(CLOSE_ALERT)) alerts.line("Jerry's Workshop closes in " + minutes + "m", 3);
            triggers.fire(Id.of("winter.closing"), Map.of("seconds", book.left));
        }
        book.expire(clock.millis(), settings.get(REINDRAKE_SECONDS));
        var spawn = book.spawn;
        reindrakeBy.update(spawn == null ? null : spawn.player());
        reindrakeDouble.update(spawn == null ? null : spawn.twice());
        reindrakeOwn.update(spawn == null ? null : spawn.own());
        reindrakesSeen.update(book.seen > 0 ? book.seen : null);
        reindrakeActive.update(spawn == null ? null : true);
        showCard();
        if (book.left != null || spawn != null) {
            if (timer == null) timer = scheduler.every(20, this::refresh);
        } else if (timer != null) {
            timer.close();
            timer = null;
        }
    }

    private void showCard() {
        Long seconds = book.left != null && book.left <= settings.get(CLOSE_CARD_MINUTES) * 60 ? book.left : null;
        String player = book.spawn == null ? null : book.spawn.player();
        var defense = settings.get(DEFENSE_CARD) && book.defense.participating() ? book.defense : null;
        card.update(settings.get(HUD) && (seconds != null || player != null || defense != null)
                ? new WinterCard(seconds, player, defense) : null);
    }
}
