package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ConnectionSample;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "dungeons.secret_chime", islands = {"dungeon"})
public final class SecretChime implements Feature {
    private static final String PREFIX = "dungeons.secret_chime.";
    public static final Setting<String> SOUND = Setting.text(PREFIX + "sound", "game:block.note_block.chime 80% 1.6").main();
    public static final Setting<String> ITEM_SOUND = Setting.text(PREFIX + "item_sound", "").onlyIf("dungeons.secret_chime.items");
    public static final Setting<String> BAT_SOUND = Setting.text(PREFIX + "bat_sound", "").onlyIf("dungeons.secret_chime.bats");
    public static final Setting<Boolean> CHESTS = Setting.toggle(PREFIX + "chests", true);
    public static final Setting<Boolean> ESSENCE = Setting.toggle(PREFIX + "essence", true);
    public static final Setting<Boolean> ITEMS = Setting.toggle(PREFIX + "items", true);
    public static final Setting<Boolean> BATS = Setting.toggle(PREFIX + "bats", true);
    public static final Setting<String> LEVERS = Setting.choice(PREFIX + "levers", "opened", "off", "opened", "all");
    public static final Setting<Boolean> IN_BOSS = Setting.toggle(PREFIX + "in_boss", false).more();
    public static final Setting<Boolean> MUTE_CHEST = Setting.toggle(PREFIX + "mute_chest", false);
    public static final Setting<Boolean> MUTE_LEVER = Setting.toggle(PREFIX + "mute_lever", false).more();
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", false);
    public static final ValueKey<Long> COUNT = ValueKey.of("dungeon.secret_chimes", Long.class);
    public static final ValueKey<Long> CONFIRMED = ValueKey.of("dungeon.secret_chimes_confirmed", Long.class);
    public static final ValueKey<String> LAST = ValueKey.of("dungeon.secret_last_kind", String.class);

    /** Source: SkyHanni DungeonHighlightClickedBlocks.kt dungeons.highlightclickedblock.locked, Odin SecretClicked.kt; OBSERVED */
    static final TextPattern LOCKED = TextPattern.anchored("chat.dungeon.chest_locked", "chest is locked",
            "^Th(?:at|is) chest is locked!$", "That chest is locked!", "This chest is locked!");
    /** Source: SkyHanni DungeonChatFilter.kt not-possible messages; OBSERVED */
    static final TextPattern USED = TextPattern.anchored("chat.dungeon.lever_used", "This lever",
            "^This lever has already been used\\.$", "This lever has already been used.");
    /** Source: SkyHanni DungeonHighlightClickedBlocks.kt dungeons.highlightclickedblock.lever; OBSERVED */
    static final TextPattern OPENED = TextPattern.anchored("chat.dungeon.lever_opened", "something opening",
            "^You hear the sound of something opening\\.{3}$", "You hear the sound of something opening...");

    static final String DEATH = "minecraft:entity.bat.death", HARP = "minecraft:block.note_block.harp";
    private final RunClock clock = new RunClock();
    private final List<Subscription> watches = new ArrayList<>();
    private SecretSignals signals;
    private InstantSource time;
    private Alerts alerts;
    private Settings settings;
    private Triggers triggers;
    private Mobs mobs;
    private Sounds sounds;
    private ValuePublisher<Long> count, confirmed;
    private ValuePublisher<String> last;
    private long total, verified;
    private int hold = 350;
    private boolean boss, ended, running, started;

    @Override
    public void activate(FeatureContext context) {
        time = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        mobs = context.service(Mobs.class);
        sounds = context.service(Sounds.class);
        Values values = context.service(Values.class);
        count = context.own(values.publish(COUNT));
        confirmed = context.own(values.publish(CONFIRMED));
        last = context.own(values.publish(LAST));
        context.own(this::closeWatches);
        for (var setting : List.of(BATS, CHESTS, IN_BOSS, MUTE_CHEST, MUTE_LEVER)) {
            context.own(settings.onChange(setting, _ -> refresh()));
        }
        context.own(settings.onChange(LEVERS, mode -> signals.configure(hold, mode)));
        context.on(ConnectionSample.class, sample -> {
            if (sample.fresh() || !sample.pings().isEmpty()) hold = SecretSignals.holdMillis(sample.pings());
            signals.configure(hold, settings.get(LEVERS));
        });
        context.on(SidebarChanged.class, e -> sidebar(e.sidebar()));
        context.on(BlockUsed.class, e -> {
            if (live()) emit(signals.click(e.block(), e.position(), time.millis()));
        });
        context.on(ItemGained.class, e -> {
            if (live()) emit(signals.gained(e.id(), e.name(), time.millis()));
        });
        context.on(SoundHeard.class, this::heard);
        ChatPatterns chat = context.service(ChatPatterns.class);
        Map.of(PersonalSecrets.SEARCHED, "searched", LOCKED, "locked", USED, "lever_used", OPENED, "lever_opened")
                .forEach((pattern, kind) -> context.own(chat.on(context.featureId(), pattern, _ -> {
                    if (live()) emit(signals.line(kind, time.millis()));
                })));
        context.own(chat.on(context.featureId(), SecretSignals.REFILL, m -> {
            if (signals != null) signals.refilled(m.group("item"), time.millis());
        }));
        context.own(chat.on(context.featureId(), SplitCues.ENTRY, _ -> enterBoss()));
        context.own(chat.on(context.featureId(), SplitCues.OPEN, _ -> {
            if ("E".equals(clock.floor())) enterBoss();
        }));
        context.own(chat.on(context.featureId(), DungeonStats.TEAM_SCORE, _ -> {
            ended = true;
            refresh();
        }));
        sidebar(context.service(SkyblockState.class).sidebar());
        context.scheduler().every(2, () -> {
            if (live()) emit(signals.tick(time.millis()));
        });
    }

    private void sidebar(Sidebar side) {
        boolean reset = clock.update(DungeonText.lines(side));
        if (reset || signals == null) {
            total = verified = 0;
            count.clear();
            confirmed.clear();
            last.clear();
            boss = ended = running = started = false;
        }
        boolean firstTick = clock.started() && !started;
        if (firstTick) started = true;
        if (reset || firstTick || signals == null) {
            signals = new SecretSignals(time.millis());
            signals.configure(hold, settings.get(LEVERS));
        }
        if (reset || running != clock.started()) {
            running = clock.started();
            refresh();
        }
    }

    private void enterBoss() {
        boss = true;
        refresh();
    }

    private boolean live() {
        return running && !ended && (!boss || settings.get(IN_BOSS));
    }

    private void closeWatches() {
        watches.forEach(Subscription::close);
        watches.clear();
    }

    private void refresh() {
        closeWatches();
        if (!live()) {
            signals.discardPending();
            return;
        }
        if (settings.get(BATS) && sounds.available()) {
            watches.add(mobs.need());
            watches.add(mobs.watchBodies(Set.of("minecraft:bat")));
        }
        if (settings.get(BATS) || settings.get(CHESTS)) watches.add(sounds.watch(Set.of(DEATH, HARP)));
        if (boss || !sounds.quietAvailable()) return;
        if (settings.get(MUTE_CHEST)) watches.add(sounds.quiet(Map.of("minecraft:block.chest.open", 0)));
        if (settings.get(MUTE_LEVER)) watches.add(sounds.quiet(Map.of("minecraft:block.lever.click", 0)));
    }

    private void heard(SoundHeard sound) {
        if (!live() || sound.relative()) return;
        if (sound.id().equals(HARP) && settings.get(CHESTS)) emit(signals.harp(sound.position(), time.millis()));
        if (sound.id().equals(DEATH) && settings.get(BATS)) {
            mobs.player().ifPresent(feet -> emit(signals.batDeath(sound.position(), sound.volume(), feet,
                    mobs.bodiesAvailable() ? Optional.of(mobs.bodies()) : Optional.empty(), time.millis())));
        }
    }

    private void emit(List<SecretSignals.Chime> decisions) {
        for (var c : decisions) {
            boolean enabled = switch (c.kind()) {
                case "essence" -> settings.get(ESSENCE);
                case "bat" -> settings.get(BATS);
                case "item" -> settings.get(ITEMS);
                case "lever" -> !settings.get(LEVERS).equals("off");
                default -> settings.get(CHESTS);
            };
            if (!enabled) continue;
            count.set(++total);
            if (c.confirmed()) verified++;
            confirmed.set(verified);
            last.set(c.kind());
            triggers.fire(Id.of("dungeon.secret_chime"), Map.of("kind", c.kind(),
                    "confirmed", Boolean.toString(c.confirmed()), "count", total));
            if (settings.get(LINE)) alerts.asked("Secret · " + c.kind(), 1.5);
            String override = switch (c.kind()) {
                case "item" -> settings.get(ITEM_SOUND);
                case "bat" -> settings.get(BAT_SOUND);
                default -> "";
            };
            SoundChoice.parse(override.isBlank() ? settings.get(SOUND) : override).ifPresent(choice -> {
                if (choice.kind() != SoundChoice.Kind.NONE && signals.audible(time.millis())) alerts.play(choice);
            });
        }
    }
}
