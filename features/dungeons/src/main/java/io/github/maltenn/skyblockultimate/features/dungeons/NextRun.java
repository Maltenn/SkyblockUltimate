package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.Map;

@RegisterFeature(id = "dungeons.next_run")
public final class NextRun implements Feature {
    private static final String ID = "dungeons.next_run";
    private static final Setting<Boolean> ENABLED = Setting.toggle(ID + ".enabled", true);
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> READY_LINE = Setting.toggle(ID + ".ready_line", true);
    public static final Setting<Boolean> IN_DUNGEON = Setting.toggle(ID + ".in_dungeon", false);
    public static final Setting<Boolean> PARTY = Setting.toggle(ID + ".party", false);
    public static final Setting<Long> SECONDS = Setting.wholeNumber(ID + ".seconds", 30, 5, 120);
    public static final ValueKey<Long> LEFT = ValueKey.of("dungeon.next_run_seconds", Long.class);
    static final ValueKey<Long> CARD = ValueKey.of("dungeon.next_run_card", Long.class);
    private static final AcrossWarps<NextRunClock> KEPT = new AcrossWarps<>(NextRunClock::new);

    private FeatureContext context;
    private Settings settings;
    private InstantSource time;
    private NextRunClock clock;
    private ValuePublisher<Long> left, card;
    private Subscription task;
    private final RunClock run = new RunClock();
    private boolean started;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        time = context.service(InstantSource.class);
        var values = context.service(Values.class);
        clock = KEPT.of(values);
        context.own(() -> {
            if (!settings.get(ENABLED)) KEPT.forget(values);
        });
        left = context.own(values.publish(LEFT));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Next dungeon")
                .takesTurns("dungeons.score", 10).show(Show.ALWAYS)
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, -8, 8, 1f))
                .content(v -> DungeonCard.alone(v, reader -> reader.get(CARD)
                        .map(n -> Ui.card(Ui.keyRow("Next dungeon", "in " + n + "s")))
                        .orElse(Element.EMPTY))).preview(CARD, 18L).build()));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), NextRunPatterns.ENTERED, m -> {
            boolean own = context.service(Party.class).localName()
                    .map(name -> name.equalsIgnoreCase(m.group("player"))).orElse(true);
            if (!own && !settings.get(PARTY)) return;
            clock.start(time.millis(), settings.get(SECONDS));
            resume();
            context.service(Triggers.class).fire(Id.of("dungeon.entered"), Map.of(
                    "own", own, "master", m.group("master") != null, "floor", m.group("floor")));
        }));
        context.own(chat.on(context.featureId(), SplitCues.START, m -> {
            started = true;
            card.clear();
        }));
        run.update(DungeonText.lines(context.service(SkyblockState.class).sidebar()));
        started = run.started();
        context.on(SidebarChanged.class, event -> {
            if (!started && task != null && settings.get(IN_DUNGEON)) {
                run.update(DungeonText.lines(event.sidebar()));
                started = run.started();
                if (started) card.clear();
            }
        });
        resume();
    }

    private void resume() {
        // An expired deadline on activation belongs to the transfer, never announce it.
        if (clock.remaining(time.millis()) == 0) return;
        if (task == null) task = context.scheduler().every(1, this::update);
        update();
    }

    private void update() {
        long now = time.millis();
        long seconds = clock.remaining(now);
        String island = context.service(Values.class).get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        boolean inside = island.equals("dungeon");
        boolean useful = inside ? settings.get(IN_DUNGEON) && !started : !island.isEmpty();
        if (seconds > 0) {
            left.set(seconds);
            if (useful && (inside || clock.moved(now)) && settings.get(HUD)) card.set(seconds);
            else card.clear();
            return;
        }
        task.close();
        task = null;
        left.clear();
        card.clear();
        if (useful && settings.get(READY_LINE)) context.service(Alerts.class).line("Next dungeon ready", 3);
        context.service(Triggers.class).fire(Id.of("dungeon.next_run_ready"), Map.of());
    }
}
