package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.*;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "dungeons.shadow_assassin", islands = {"dungeon"})
public final class ShadowAssassin implements Feature {
    private static final String ID = "dungeons.shadow_assassin";
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true);
    public static final Setting<String> SOUND = Setting.text(ID + ".sound", "warning");
    public static final Setting<Boolean> BOSS_ROOMS = Setting.toggle(ID + ".boss_rooms", false);
    public static final Setting<Boolean> REQUIRE_SEEN = Setting.toggle(ID + ".require_seen", false);
    public static final Setting<Long> RANGE = Setting.wholeNumber(ID + ".range", 32, 8, ShadowAssassinCue.MAX_RANGE);
    public static final ValueKey<Long> JUMPS = ValueKey.of("dungeon.shadow_jumps", Long.class);
    public static final ValueKey<Boolean> ALERT = ValueKey.of("dungeon.shadow_alert", Boolean.class);

    private final TextMemo<Boolean> assassins = new TextMemo<>(name -> {
        var match = MobKinds.MINIBOSS.compiled().matcher(name);
        return match.matches() && match.group("name").equals("Shadow Assassin");
    });
    private ShadowAssassinCue cue;
    private InstantSource clock;
    private Values values;
    private Settings settings;
    private Mobs mobs;
    private PlayerPosition player;
    private Alerts alerts;
    private Triggers triggers;
    private SkyblockState state;
    private ValuePublisher<Long> jumps;
    private ValuePublisher<Boolean> alert;
    private long expires;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        cue = new ShadowAssassinCue(clock.millis());
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        for (var setting : List.of(TITLE, SOUND, BOSS_ROOMS, REQUIRE_SEEN, RANGE)) settings.get(setting);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        // Start collecting on the first client tick after the island transition.
        context.scheduler().after(1, () -> context.own(mobs.need()));
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        state = context.service(SkyblockState.class);
        jumps = context.own(values.publish(JUMPS));
        alert = context.own(values.publish(ALERT));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, m -> cue.enterBoss()));
        context.own(chat.on(context.featureId(), SplitCues.END, m -> reset(false)));
        context.own(values.observe(SkyblockValues.ISLAND, v -> reset(true)));
        context.own(values.observe(SkyblockValues.SERVER, v -> reset(true)));
        context.own(values.observe(SkyblockValues.PROFILE_ID, v -> reset(false)));
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh()) reset(true);
        });
        context.on(BorderWarning.class, this::border);
        context.scheduler().every(10, this::sample);
        context.scheduler().every(1, () -> {
            if (expires != 0 && clock.millis() >= expires) clearAlert();
        });
        reset(true);
    }

    private boolean dungeon() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("dungeon");
    }

    private void clearAlert() {
        if (expires != 0) alert.clear();
        expires = 0;
    }

    private void reset(boolean joining) {
        if (joining) cue.join(clock.millis());
        else cue.end();
        clearAlert();
        if (!dungeon()) jumps.clear();
        else if (values.get(JUMPS).orElse(-1L) != 0) jumps.set(0L);
    }

    private void sample() {
        if (!dungeon()) return;
        assassins.begin(MobKinds.MINIBOSS.compiled());
        Vec3 feet = null;
        for (var mob : mobs.nearby()) {
            if (assassins.get(mob.name())) {
                if (feet == null) feet = player.feet().or(mobs::player).orElse(null);
                if (feet == null) return;
                cue.sighting(clock.millis(), mob.position().distanceTo(feet));
            }
        }
    }

    private void border(BorderWarning event) {
        int range = settings.get(RANGE).intValue();
        var decision = cue.accept(event, dungeon(), settings.get(BOSS_ROOMS), settings.get(REQUIRE_SEEN), range);
        if (decision != ShadowAssassinCue.Decision.ALERT && decision != ShadowAssassinCue.Decision.UNSEEN) return;
        jumps.set(cue.jumps());
        boolean alerted = decision == ShadowAssassinCue.Decision.ALERT && warn();
        if (alerted) {
            if (expires == 0) alert.set(true);
            expires = event.atMillis() + 1500;
        }
        String floor = DungeonText.floor(DungeonText.lines(state.sidebar()))
                .or(() -> values.get(DungeonRun.FLOOR)).orElse("");
        triggers.fire(Id.of("dungeon.shadow_jump"), Map.of("floor", floor, "jumps", cue.jumps(),
                "seen", cue.seen(event.atMillis(), range), "alerted", alerted));
    }

    private boolean warn() {
        boolean title = settings.get(TITLE);
        if (title) alerts.title("Assassin behind you", 1.5);
        String spec = settings.get(SOUND);
        var sound = SoundChoice.parse(spec.isBlank() ? SOUND.defaultValue() : spec)
                .filter(choice -> choice.kind() != SoundChoice.Kind.NONE);
        sound.ifPresent(alerts::play);
        return title || sound.isPresent();
    }
}
