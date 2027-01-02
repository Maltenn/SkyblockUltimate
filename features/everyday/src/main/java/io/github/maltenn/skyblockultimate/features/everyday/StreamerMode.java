package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.List;
import java.util.random.RandomGenerator;

@RegisterFeature(id = "everyday.streamer_mode", enabledByDefault = false, where = RegisterFeature.Where.HYPIXEL)
public final class StreamerMode implements Feature {
    private static final String KEY = "everyday.streamer_mode.";
    public static final Setting<String> LOBBY = Setting.choice(KEY + "lobby", "scramble", "scramble", "hide", "off");
    public static final Setting<String> TAB = Setting.choice(KEY + "tab", "server", "server", "hide");
    public static final Setting<String> DEBUG = Setting.choice(KEY + "debug", "coords", "coords", "hide", "off");
    public static final Setting<Boolean> COORDS = Setting.toggle(KEY + "chat_coords", true);
    public static final Setting<Boolean> BOSS = Setting.toggle(KEY + "boss_bar", false);
    /** "This session" runs until the game closes, and every warp starts the feature again. */
    private static final AcrossWarps<long[]> COUNTS = new AcrossWarps<>(() -> new long[1]);
    static final ValueKey<Long> MASKED = ValueKey.of("privacy.masked", Long.class);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var masks = context.service(DisplayMasks.class);
        var values = context.service(Values.class);
        var ids = new StreamerIds(RandomGenerator.getDefault().nextLong());
        var counted = COUNTS.of(values);
        long baseline = masks.masked() - counted[0];
        context.own(values.publish(DisplayMasks.STREAMER)).set(true);
        var count = context.own(values.publish(MASKED));
        count.set(counted[0]);
        class Session implements AutoCloseable {
            StreamerMasks current;
            Subscription blocks = () -> {};
            long last = counted[0];

            void update() {
                current = new StreamerMasks(ids, new StreamerMasks.Style(settings.get(LOBBY), settings.get(COORDS), true));
                blocks.close();
                blocks = masks.block(context.featureId(), new DisplayMasks.Blocks(
                        settings.get(TAB).equals("hide"), settings.get(DEBUG), settings.get(BOSS)));
                masks.invalidate();
            }

            void tick() {
                long now = masks.masked() - baseline;
                if (now != last) count.set(now);
                counted[0] = last = now;
            }

            @Override public void close() { blocks.close(); }
        }
        var session = context.own(new Session());
        session.update();
        context.own(masks.add(context.featureId(), (surface, line) -> session.current.masks(surface, line)));
        for (var setting : List.of(LOBBY, TAB, DEBUG, COORDS, BOSS))
            context.own(settings.onChange(setting, ignored -> session.update()));
        context.scheduler().every(20, session::tick);
        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.streamer_mode").name("Streamer mode")
                .placement(new Placement(new Placement.Target.Vanilla(VanillaElement.SIDEBAR),
                        Anchor.TOP_LEFT, Anchor.TOP_RIGHT, -4, 0, 1f))
                .show(Show.ALWAYS).content(v -> Ui.card(Ui.chip("Streamer", Tone.ACCENT)))
                .preview(DisplayMasks.STREAMER, true).build()));
    }
}
