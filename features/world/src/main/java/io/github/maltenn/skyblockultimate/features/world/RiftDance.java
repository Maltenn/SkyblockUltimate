package io.github.maltenn.skyblockultimate.features.world;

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
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Local;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.DancePatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TitleShown;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@RegisterFeature(id = "world.rift_dance", islands = {RiftTime.ISLAND})
public final class RiftDance implements Feature {
    private static final String PREFIX = "world.rift_dance.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Long> AHEAD = Setting.wholeNumber(PREFIX + "ahead", 3, 0, 8);
    public static final Setting<Boolean> COUNTDOWN = Setting.toggle(PREFIX + "countdown", true);
    public static final Setting<Boolean> SOUNDS = Setting.toggle(PREFIX + "sounds", true);
    public static final Setting<Boolean> LEARN = Setting.toggle(PREFIX + "learn", true).more();
    static final Setting<String> LEARNED = Setting.text(PREFIX + "learned", "");
    public static final Setting<Boolean> ALERT_FAIL = Setting.toggle(PREFIX + "alert_fail", false).more();
    public static final Setting<Boolean> HIDE_TITLE = Setting.toggle(PREFIX + "hide_title", true);
    public static final Setting<Boolean> HIDE_PLAYERS = Setting.toggle(PREFIX + "hide_players", true);
    /** The room, from SkyHanni DanceRoomHelper.kt. */
    static final Box ROOM = new Box(new Vec3(-267, 32, -110), new Vec3(-260, 40, -102));

    static final ValueKey<String> STATE = ValueKey.of("world.dance_state", String.class);
    static final ValueKey<String> NOW = ValueKey.of("world.dance_now", String.class);
    static final ValueKey<String> NEXT = ValueKey.of("world.dance_next", String.class);
    static final ValueKey<Long> STEP = ValueKey.of("world.dance_step", Long.class);
    static final ValueKey<Long> TOTAL = ValueKey.of("world.dance_total", Long.class);
    static final ValueKey<Long> BEAT = ValueKey.of("world.dance_beat_ms", Long.class);
    static final ValueKey<Long> ATTEMPTS = ValueKey.of("world.dance_attempts", Long.class);
    static final ValueKey<Long> BEST = ValueKey.of("world.dance_best", Long.class);
    static final Id START = Id.of("world.dance_start");
    static final Id FAIL = Id.of("world.dance_fail");
    static final Id DONE = Id.of("world.dance_done");
    static final Id LEARNED_EVENT = Id.of("world.dance_learned");

    private static final String BASS = "minecraft:block.note_block.bass";
    private static final String BURP = "minecraft:entity.player.burp";
    private static final Set<String> HINTS = Set.of(BASS, BURP, "minecraft:entity.player.levelup");

    record Card(String count, String prompt, float remaining, List<String> ahead, String status, Tone tone) {
        Element render() {
            List<Element> rows = new ArrayList<>();
            if (remaining >= 0) rows.add(Ui.meter(remaining));
            if (!ahead.isEmpty()) rows.add(Ui.row("Then", String.join(" · ", ahead)));
            // While the dance simply goes on, the moving bar already says so.
            if (!status.equals("Dancing")) rows.add(Ui.chip(status, tone));
            // The move sits in the header: a folded card drops rows, and the game's own title is hidden for it.
            return Ui.card(Ui.header("Dance " + count, Ui.value(prompt, Tone.ACCENT)), rows);
        }
    }
    static final ValueKey<Card> CARD = ValueKey.of("world.dance_card", Card.class);

    private FeatureContext context;
    private Settings settings;
    private SkyblockState skyblock;
    private Values values;
    private Triggers triggers;
    private InstantSource clock;
    private Tracker tracker;
    private Sounds sounds;
    private ValuePublisher<String> state, current, next;
    private ValuePublisher<Long> step, total, beat, attempts, best;
    private ValuePublisher<Card> card;
    private Subscription timer, watch, hide;
    private DanceSequence dance;
    private String profile, status;
    private boolean saving;
    private long flashUntil;
    private RoomPlayers others;
    private RenderLimits.Handle titles;
    private Subscription roomPoll;
    private boolean onScreen;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        skyblock = context.service(SkyblockState.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        sounds = context.service(Sounds.class);
        tracker = context.service(Trackers.class).tracker(Id.of("world_dance"));
        state = context.own(values.publish(STATE));
        current = context.own(values.publish(NOW));
        next = context.own(values.publish(NEXT));
        step = context.own(values.publish(STEP));
        total = context.own(values.publish(TOTAL));
        beat = context.own(values.publish(BEAT));
        attempts = context.own(values.publish(ATTEMPTS));
        best = context.own(values.publish(BEST));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder("world.rift_dance").takesTurns("world.mirror_routes", 10).name("Dance Room")
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 40)).show(Show.ALWAYS)
                .content(reader -> reader.get(CARD).map(Card::render).orElse(Element.EMPTY))
                .preview(CARD, new Card("4/32", "Sneak + Jump", .6f, List.of("Stand", "Punch"),
                        "Dancing", Tone.ACCENT)).build(), visible -> {
                    onScreen = visible;
                    hideTitles();
                }));
        titles = context.own(context.service(RenderLimits.class).apply(Limits.NONE));
        others = new RoomPlayers(context, HIDE_PLAYERS);
        context.own(settings.onChange(HIDE_TITLE, ignored -> hideTitles()));
        context.own(this::leave);
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.AREA, SkyblockValues.PROFILE_ID,
                SkyblockValues.PROFILE, SkyblockValues.ALPHA)) context.own(values.observe(key, ignored -> location()));
        for (var key : List.of(HUD, AHEAD, COUNTDOWN, SOUNDS, LEARN))
            context.own(settings.onChange(key, ignored -> refresh()));
        context.own(settings.onChange(LEARNED, ignored -> {
            if (!saving && dance != null) {
                dance.fail(); // An external edit supersedes any unsaved steps.
                leave();
                location();
            }
        }));
        context.on(TitleShown.class, this::title);
        context.on(SoundHeard.class, this::sound);
        location();
    }

    private void location() {
        boolean here = values.get(SkyblockValues.ISLAND).filter(RiftTime.ISLAND::equals).isPresent()
                && values.get(SkyblockValues.AREA).filter(area ->
                        skyblock.compiled(DancePatterns.AREA).matcher(area).matches()).isPresent();
        String key = Profiles.key(values).orElse("");
        if (dance != null && (!here || !key.equals(profile))) leave();
        if (!here || dance != null) return;
        profile = key;
        var saved = DanceMemory.parse(DanceMemory.read(settings.get(LEARNED), profile));
        dance = new DanceSequence(saved, (int) tracker.total("best"));
        feedback("waiting");
        roomPoll = context.scheduler().every(10, this::room);
        room();
    }

    private void room() {
        if (context.service(PlayerPosition.class).feet().filter(ROOM::contains).isPresent()) others.enter(ROOM);
        else others.leave();
    }

    /** Only while the card is really on screen, so a move is never lost. */
    private void hideTitles() {
        titles.set(dance != null && onScreen && settings.get(HIDE_TITLE) ? Limits.of(Local.titles(Set.of(
                skyblock.compiled(DancePatterns.STEP).pattern(), skyblock.compiled(DancePatterns.START).pattern(),
                skyblock.compiled(DancePatterns.CHEER).pattern()))) : Limits.NONE);
    }

    private void leave() {
        if (dance == null) return;
        roomPoll.close();
        others.leave();
        if (dance.running()) save();
        stop();
        dance = null;
        hideTitles();
        for (var publisher : List.of(state, current, next, step, total, beat, attempts, best, card))
            publisher.clear();
    }

    private void stop() {
        if (timer != null) timer.close();
        if (watch != null) watch.close();
        if (hide != null) hide.close();
        timer = watch = hide = null;
        flashUntil = 0;
    }

    private void title(TitleShown event) {
        if (dance == null) return;
        long at = event.atMillis();
        if (dance.running()) timeout(at);
        String text = event.text();
        if (skyblock.compiled(DancePatterns.START).matcher(text).matches()) {
            if (dance.running()) {
                if (dance.index() == 0) return;
                failure(dance.index(), dance.attempts());
                dance.fail();
                save();
            }
            dance.onStart(at);
            start();
        } else if (skyblock.compiled(DancePatterns.CHEER).matcher(text).matches()) {
            if (dance.running()) flash(at);
        } else {
            DanceStep.parse(text, skyblock.compiled(DancePatterns.STEP)).ifPresent(prompt -> advance(prompt, at));
        }
    }

    private void advance(DanceStep prompt, long at) {
        int previous = dance.index();
        int attempt = dance.attempts();
        var result = dance.onStep(prompt, at);
        if (result.restarted()) failure(previous, attempt);
        if (result.changed() || result.restarted()) save();
        flashUntil = 0;
        if (dance.attempts() != attempt) start();
        else refresh();
    }

    private void start() {
        stop();
        timer = context.scheduler().every(2, () -> {
            if (!timeout(clock.millis())) draw();
        });
        refresh();
        triggers.fire(START, Map.of("attempt", (long) dance.attempts()));
    }

    private boolean timeout(long at) {
        var end = dance.timeout(at);
        if (end == DanceSequence.End.RUNNING) return false;
        save();
        if (end == DanceSequence.End.FINISHED) {
            feedback("done");
            triggers.fire(DONE, Map.of("seconds", dance.duration() / 1000.0, "attempts", (long) dance.attempts()));
        } else feedback("waiting");
        return true;
    }

    private void sound(SoundHeard sound) {
        if (watch == null) return;
        if (BURP.equals(sound.id())) {
            dance.fail();
            save();
            feedback("failed");
            failure(dance.index(), dance.attempts());
        } else if (BASS.equals(sound.id()) && dance.index() > 0 && sound.atMillis() <= dance.nextBeatAt()
                && sound.atMillis() >= dance.nextBeatAt() - dance.beatMillis()) flash(sound.atMillis());
    }

    private void flash(long at) {
        flashUntil = at + 250;
        draw();
    }

    private void failure(int index, int attempt) {
        triggers.fire(FAIL, Map.of("step", (long) index, "attempt", (long) attempt));
        if (settings.get(ALERT_FAIL)) context.service(Alerts.class).title("Back to start", 1.5);
    }

    private void save() {
        if (dance.index() == 0 || !settings.get(LEARN)) return;
        String old = settings.get(LEARNED);
        String updated = DanceMemory.update(old, profile, dance.learned());
        if (updated.equals(old)) return;
        saving = true;
        try {
            settings.set(LEARNED, updated);
        } finally {
            saving = false;
        }
        triggers.fire(LEARNED_EVENT, Map.of("steps", (long) dance.size()));
    }

    private void feedback(String message) {
        stop();
        status = message;
        hide = context.scheduler().after(40, () -> {
            hide = null;
            card.clear();
        });
        refresh();
    }

    private void refresh() {
        if (dance == null) return;
        boolean listen = dance.running() && settings.get(SOUNDS) && sounds.available();
        if (listen && watch == null) watch = sounds.watch(HINTS);
        if (!listen && watch != null) {
            watch.close();
            watch = null;
            flashUntil = 0;
        }
        boolean learn = settings.get(LEARN);
        if (dance.running()) status = learn && dance.size() <= 1 ? "learning" : "dancing";
        state.set(status);
        attempts.set((long) dance.attempts());
        best.set((long) dance.best());
        if (learn && dance.best() > tracker.total("best")) tracker.replace("best", dance.best());
        beat.set(dance.beatMillis());
        if (learn && dance.size() > 0) total.set((long) dance.size());
        else total.clear();
        if (dance.running() && dance.current() != null) {
            step.set((long) dance.index());
            current.set(dance.current().label());
        } else {
            step.clear();
            current.clear();
        }
        var upcoming = dance.ahead(1);
        if (dance.running() && learn && !upcoming.isEmpty()) next.set(upcoming.getFirst().label());
        else next.clear();
        draw();
    }

    private void draw() {
        if (!settings.get(HUD) || (!dance.running() && hide == null)) {
            card.clear();
            return;
        }
        long now = clock.millis();
        boolean active = dance.running() && dance.current() != null;
        String prompt = active ? dance.current().label() : switch (status) {
            case "failed" -> "Back to start";
            case "done" -> "Dance complete";
            default -> "Get ready";
        };
        float remaining = active && settings.get(COUNTDOWN)
                ? Math.clamp((dance.nextBeatAt() - now) / (float) dance.beatMillis(), 0f, 1f) : -1;
        boolean learn = settings.get(LEARN);
        int count = settings.get(AHEAD).intValue();
        List<String> hints = List.of();
        if (dance.running() && learn && count > 0) {
            hints = dance.ahead(count).stream().map(DanceStep::label).toList();
            if (hints.isEmpty()) hints = List.of("Learning the steps");
        }
        Tone tone = switch (status) {
            case "failed" -> Tone.DANGER;
            case "done" -> Tone.SUCCESS;
            case "learning" -> Tone.WARNING;
            default -> Tone.ACCENT;
        };
        String progress = (active || status.equals("done") ? dance.index() : 0) + "/"
                + (learn && dance.size() > 0 ? dance.size() : "?");
        var view = new Card(progress, prompt, remaining, hints,
                Character.toUpperCase(status.charAt(0)) + status.substring(1), now < flashUntil ? Tone.SUCCESS : tone);
        if (values.get(CARD).filter(view::equals).isEmpty()) card.set(view);
    }
}
