package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Drawing and sound only. No HUD or chat output. */
@RegisterFeature(id = "dungeons.cleanup", islands = {"dungeon"})
public final class DungeonCleanup implements Feature {
    private static final String PREFIX = "dungeons.cleanup.";
    public static final Setting<Boolean> PROPS = Setting.toggle(PREFIX + "props", true);
    public static final Setting<Boolean> SKULLS = Setting.toggle(PREFIX + "skulls", true);
    public static final Setting<Boolean> HEALER = Setting.toggle(PREFIX + "healer", true);
    public static final Setting<Boolean> SOULWEAVER = Setting.toggle(PREFIX + "soulweaver", true);
    public static final Setting<Boolean> TENTACLE = Setting.toggle(PREFIX + "tentacle", true);
    public static final Setting<Boolean> ARCHER = Setting.toggle(PREFIX + "archer", true);
    public static final Setting<Boolean> EXPLOSIONS = Setting.toggle(PREFIX + "explosions", true);
    public static final Setting<Boolean> CLEAN_END = Setting.toggle(PREFIX + "clean_end", false);
    public static final Setting<Boolean> END_SOUNDS = Setting.toggle(PREFIX + "end_sounds", true).more();
    public static final Setting<Boolean> BOSS_SPLASHES = Setting.toggle(PREFIX + "boss_splashes", false);
    public static final Setting<Boolean> END_PLAYERS = Setting.toggle(PREFIX + "end_players", true).more();
    public static final Setting<Boolean> END_MUSIC = Setting.toggle(PREFIX + "end_music", true).more();
    public static final Setting<Boolean> KEEP_GUARDIANS = Setting.toggle(PREFIX + "keep_guardians", true).more();

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("dungeons.cleanup_active", Boolean.class);
    static final ValueKey<Long> HIDDEN = ValueKey.of("dungeons.cleanup_hidden", Long.class);
    static final ValueKey<Boolean> DEFEATED = ValueKey.of("dungeons.boss_defeated", Boolean.class);
    static final ValueKey<Boolean> END = ValueKey.of("dungeons.cleanup_end", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("dungeons.cleanup_available", Boolean.class);

    private final CleanEnd end = new CleanEnd();
    private final CleanupPlan plan = new CleanupPlan();
    private Settings settings;
    private Values values;
    private RenderLimits render;
    private RenderLimits.Handle handle;
    private Mobs mobs;
    private Sounds sounds;
    private Subscription reading;
    private Subscription skulls;
    private Subscription mute;
    private Map<String, Integer> muted = Map.of();
    /** The floor while the score card, which publishes it, is switched off. */
    private final RunClock clock = new RunClock();
    private boolean bossRoom;
    private ValuePublisher<Boolean> defeated;
    private ValuePublisher<Boolean> active;
    private ValuePublisher<Long> hidden;
    private ValuePublisher<Boolean> ending;
    private ValuePublisher<Boolean> available;
    private Limits applied = Limits.NONE;
    private boolean dirty = true;
    private boolean hooked;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        render = context.service(RenderLimits.class);
        mobs = context.service(Mobs.class);
        sounds = context.service(Sounds.class);
        handle = context.own(render.apply(Limits.NONE));
        active = context.own(values.publish(ACTIVE));
        hidden = context.own(values.publish(HIDDEN));
        defeated = context.own(values.publish(DEFEATED));
        ending = context.own(values.publish(END));
        available = context.own(values.publish(AVAILABLE));
        context.own((Subscription) this::reset);
        for (var option : List.of(PROPS, SKULLS, HEALER, SOULWEAVER, TENTACLE, ARCHER, EXPLOSIONS,
                CLEAN_END, END_PLAYERS, END_MUSIC, END_SOUNDS, BOSS_SPLASHES, KEEP_GUARDIANS)) {
            context.own(settings.onChange(option, ignored -> dirty = true));
        }
        context.on(SidebarChanged.class, change -> clock.update(DungeonText.lines(change.sidebar())));
        clock.update(DungeonText.lines(context.service(SkyblockState.class).sidebar()));
        var chat = context.service(ChatPatterns.class);
        for (var cue : List.of(BossDeathCues.DEATH, SplitCues.NECRON.cue(), LividPatterns.FOUND, SplitCues.END)) {
            context.own(chat.on(context.featureId(), cue, match -> {
                String floor = values.get(DungeonRun.FLOOR).orElse(clock.floor() == null ? "" : clock.floor());
                if (cue == SplitCues.END) end.defeat(floor);
                else if (BossDeathCues.ends(floor, match)) end.death(floor);
                else return;
                dirty = true;
                publishDefeat();
                quiet();
            }));
        }
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, match -> {
            bossRoom = true;
            dirty = true;
        }));
        context.own(chat.on(context.featureId(), DungeonStats.TEAM_SCORE, match -> {
            end.score();
            quiet();
        }));
        context.on(ServerChanged.class, ignored -> reset());
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.scheduler().every(5, this::refresh);
        context.scheduler().every(20, this::publish);
        refresh();
        publish();
    }

    private void reset() {
        end.reset();
        plan.reset();
        bossRoom = false;
        publishDefeat();
        quiet();
        read(false, false);
        apply(Limits.NONE);
        dirty = true;
    }

    private void read(boolean needed, boolean skull) {
        if (needed && reading == null) reading = mobs.need();
        if (skull && skulls == null) skulls = mobs.watchBlocks(Set.of(CleanupPlan.SKULL));
        if (!skull && skulls != null) {
            skulls.close();
            skulls = null;
        }
        if (!needed && reading != null) {
            reading.close();
            reading = null;
        }
    }

    private void quiet() {
        Map<String, Integer> next = Map.of();
        if (end.mute() && settings.get(CLEAN_END)) {
            boolean effects = settings.get(END_SOUNDS);
            if (settings.get(END_MUSIC)) next = effects ? CleanEnd.ALL : CleanEnd.MUSIC;
            else if (effects) next = CleanEnd.SOUNDS;
        }
        if (next.equals(muted)) return;
        if (mute != null) mute.close();
        mute = next.isEmpty() ? null : sounds.quiet(next);
        muted = next;
    }

    private void refresh() {
        if (!dirty && reading == null && hooked == render.propsAvailable()) return;
        hooked = render.propsAvailable();
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        if (!Islands.id(island).equals("dungeon")) {
            reset();
            return;
        }
        dirty = false;
        var options = new CleanupPlan.Options(settings.get(PROPS), settings.get(SKULLS), settings.get(HEALER),
                settings.get(SOULWEAVER), settings.get(TENTACLE), settings.get(ARCHER), settings.get(EXPLOSIONS));
        boolean need = options.readsMobs() && hooked;
        read(need, need && options.skulls());
        var scene = end.scene(settings.get(CLEAN_END), settings.get(END_PLAYERS), settings.get(KEEP_GUARDIANS));
        quiet();
        boolean labels = need && (options.props() || options.healer());
        apply(plan.sample(island, options, labels ? mobs.nameTags() : List.of(), labels ? mobs.heads() : List.of(),
                skulls != null ? mobs.blocks() : List.of(), scene, CleanEnd.clutter(scene),
                bossRoom && settings.get(BOSS_SPLASHES)));
    }

    private void apply(Limits next) {
        if (!next.equals(applied)) {
            handle.set(next);
            applied = next;
        }
    }

    private void publishDefeat() {
        boolean done = end.defeated();
        if (values.get(DEFEATED).orElse(!done) != done) defeated.set(done);
    }

    private void publish() {
        publishDefeat();
        boolean on = !applied.none();
        boolean clean = applied.endScene().hide();
        boolean hooked = render.propsAvailable();
        long count = render.propsHidden();
        if (values.get(ACTIVE).orElse(!on) != on) active.set(on);
        if (values.get(END).orElse(!clean) != clean) ending.set(clean);
        if (values.get(AVAILABLE).orElse(!hooked) != hooked) available.set(hooked);
        if (values.get(HIDDEN).orElse(-1L) != count) hidden.set(count);
    }
}
