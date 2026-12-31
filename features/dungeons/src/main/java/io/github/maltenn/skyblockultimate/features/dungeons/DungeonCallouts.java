package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import java.util.Map;

/**
 * Short callouts for the moments of a run (roadmap area 10, feature 7): a key was picked up, the
 * blood room finished spawning or is done, a puzzle failed, someone died. See the sources on each pattern.
 *
 * <p>Fires {@code dungeon.key} (fields {@code key}, {@code player}), {@code dungeon.blood_spawned},
 * {@code dungeon.blood_done}, {@code dungeon.puzzle_failed} and {@code dungeon.death} (field
 * {@code text}).
 */
@RegisterFeature(id = "dungeons.callouts", islands = {"dungeon"})
public final class DungeonCallouts implements Feature {
    // Keys and Blood are off: chat, the copilot and the dungeon card already say them.
    public static final Setting<Boolean> KEYS = Setting.toggle("dungeons.callouts.keys", false);
    public static final Setting<Boolean> BLOOD = Setting.toggle("dungeons.callouts.blood", false);
    public static final Setting<Boolean> PUZZLES = Setting.toggle("dungeons.callouts.puzzles", true);
    public static final Setting<Boolean> DEATHS = Setting.toggle("dungeons.callouts.deaths", false);

    /** Source: SkyHanni DungeonCopilot.kt, Odin DoorHighlight.kt; OBSERVED */
    public static final TextPattern KEY_OBTAINED = TextPattern.of("chat.dungeon.key_obtained",
            "^(?:\\[[^\\]]+\\] ?)?(?<player>\\w{1,16}) has obtained (?<key>Wither|Blood) Key!?$",
            "[MVP+] Player1 has obtained Wither Key!", "Player2 has obtained Blood Key!");
    /** Source: SkyHanni DungeonCopilot.kt, Odin DoorHighlight.kt; OBSERVED */
    public static final TextPattern KEY_PICKED = TextPattern.of("chat.dungeon.key_picked_up",
            "^A (?<key>Wither|Blood) Key was picked up!", "A Wither Key was picked up!", "A Blood Key was picked up!");
    /** Source: SkyHanni DungeonCopilot.kt; OBSERVED */
    public static final TextPattern BLOOD_SPAWNED = TextPattern.anchored("chat.dungeon.blood_spawned",
            "That will be enough for now", "^\\[BOSS\\] The Watcher: That will be enough for now\\.",
            "[BOSS] The Watcher: That will be enough for now.");
    /** Source: Skyblocker DungeonScore.java, Odin DungeonListener.kt; OBSERVED */
    public static final TextPattern BLOOD_DONE = TextPattern.anchored("chat.dungeon.blood_done",
            "You have proven yourself", "^\\[BOSS\\] The Watcher: You have proven yourself\\. You may pass\\.",
            "[BOSS] The Watcher: You have proven yourself. You may pass.");
    /** Source: SkyHanni CrashOnTttFail.kt, Odin PuzzleSolvers.kt; OBSERVED */
    public static final TextPattern PUZZLE_FAIL = TextPattern.anchored("chat.dungeon.puzzle_fail",
            "PUZZLE FAIL!", "^PUZZLE FAIL! (?<rest>.+)", "PUZZLE FAIL! Webhead1104 lost Tic Tac Toe! Yikes!");
    /** Source: SkyHanni DungeonDeathCounter.kt, Skyblocker DungeonPlayerManager.java, Odin DungeonListener.kt; OBSERVED */
    public static final TextPattern DEATH = TextPattern.anchored("chat.dungeon.death", "☠",
            "^\\s*☠ (?!Defeated )(?<text>.+)", " ☠ You were killed by Zombie Grunt and became a ghost.",
            " ☠ Player1 was killed by Crypt Lurker and became a ghost.");

    @Override
    public void activate(FeatureContext context) {
        ChatPatterns chat = context.service(ChatPatterns.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        Id me = context.featureId();
        OneVoice voice = OneVoice.of(context);

        context.own(chat.on(me, KEY_OBTAINED, m -> key(m.group("key"), m.group("player"), settings, alerts, triggers)));
        context.own(chat.on(me, KEY_PICKED, m -> key(m.group("key"), "", settings, alerts, triggers)));
        context.own(chat.on(me, BLOOD_SPAWNED, m -> {
            triggers.fire(Id.of("dungeon.blood_spawned"), Map.of());
            if (settings.get(BLOOD)) {
                alerts.asked("Blood spawned", 3);
            }
        }));
        context.own(chat.on(me, BLOOD_DONE, m -> {
            triggers.fire(Id.of("dungeon.blood_done"), Map.of());
            if (settings.get(BLOOD)) {
                alerts.asked("Blood done", 3);
            }
        }));
        context.own(chat.on(me, PUZZLE_FAIL, m -> {
            triggers.fire(Id.of("dungeon.puzzle_failed"), Map.of("text", m.group("rest")));
            if (settings.get(PUZZLES)) {
                voice.unlessTold(context.scheduler(), OneVoice.PUZZLE_FAILED, () -> alerts.line("Puzzle failed", 3));
            }
        }));
        context.own(chat.on(me, DEATH, m -> {
            triggers.fire(Id.of("dungeon.death"), Map.of("text", m.group("text")));
            if (settings.get(DEATHS)) {
                alerts.sound(Alerts.Sound.WARNING);
            }
        }));
    }

    private static void key(String key, String player, Settings settings, Alerts alerts, Triggers triggers) {
        triggers.fire(Id.of("dungeon.key"), Map.of("key", key, "player", player));
        if (settings.get(KEYS)) {
            alerts.asked(key + " Key picked up", 3);
        }
    }
}
