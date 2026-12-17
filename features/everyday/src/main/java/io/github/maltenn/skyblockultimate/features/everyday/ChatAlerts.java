package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Built-in chat alerts (roadmap A5): a title and a sound for rare drops and for a server about to
 * restart. Each also fires a trigger ({@code drop.rare}, {@code server.restarting}) for rules and
 * quests. Players add their own alerts as rules ({@code /sbu rule}).
 *
 * <p>The restart notice still needs a chat recording.
 */
@RegisterFeature(id = "everyday.chat_alerts")
public final class ChatAlerts implements Feature {
    /** Source: SkyHanni RareDropMessages.kt; OBSERVED */
    public static final TextPattern RARE_DROP = TextPattern.of(
            "chat.everyday.rare_drop",
            "(?<kind>RARE DROP!|VERY RARE DROP!|CRAZY RARE DROP!|INSANE DROP!|PRAY TO RNGESUS DROP!) (?<item>.+?)"
                    + "(?: \\(\\+(?<mf>[\\d,]+)%? [✯\\uE01A] Magic Find\\))?",
            "RARE DROP! Enchanted Ender Pearl (+120% ✯ Magic Find)", "CRAZY RARE DROP! Judgement Core",
            "VERY RARE DROP! Summoning Eye",
            "RARE DROP! Enchanted Book",
            "RARE DROP! Enchanted Book (+208% ✯ Magic Find)",
            "RARE DROP! Enchanted Book (+208 ✯ Magic Find)",
            "RARE DROP! Enchanted Book (+208%  Magic Find)",
            "RARE DROP! You dug out a Griffin Feather!",
            "RARE DROP! You dropped 48x Enchanted Melon Slice!",
            "RARE DROP! Mutant Nether Wart x9 (+134)",
            "RARE DROP! Wings of Harmony Vinyl (+139.5)",
            "RARE DROP! Not Just a Pest Vinyl (Cocoaleech)",
            "RARE DROP! DynaMITES Vinyl (+130)");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern SERVER_RESTART = TextPattern.anchored(
            "chat.everyday.server_restart", "This server will restart soon",
            "\\[Important\\] This server will restart soon: (?<reason>.+)",
            "[Important] This server will restart soon: Scheduled Reboot");
    /** Which drops get a title: all rare drops, or only the rarer kinds. */
    public static final Setting<String> DROP_LEVEL = Setting.choice("everyday.chat_alerts.drops", "very_rare",
            "off", "rare", "very_rare", "crazy_rare");
    public static final Setting<Boolean> RESTART = Setting.toggle("everyday.chat_alerts.restart", true);

    private static final List<String> ORDER = List.of("RARE DROP!", "VERY RARE DROP!", "CRAZY RARE DROP!",
            "INSANE DROP!", "PRAY TO RNGESUS DROP!");

    @Override
    public void activate(FeatureContext context) {
        ChatPatterns chat = context.service(ChatPatterns.class);
        Alerts alerts = context.service(Alerts.class);
        Settings settings = context.service(Settings.class);
        Triggers triggers = context.service(Triggers.class);

        context.own(chat.on(context.featureId(), RARE_DROP, m -> {
            String kind = m.group("kind");
            String item = m.group("item");
            Map<String, Object> fields = new HashMap<>();
            fields.put("kind", kind);
            fields.put("item", item);
            if (m.group("mf") != null) {
                fields.put("magic_find", m.number("mf"));
            }
            triggers.fire(io.github.maltenn.skyblockultimate.api.Id.of("drop.rare"), fields);
            if (shouldShow(kind, settings.get(DROP_LEVEL))) {
                alerts.title(item, 3);
                alerts.sound(ORDER.indexOf(kind) >= 2 ? Alerts.Sound.BELL : Alerts.Sound.PING);
            }
        }));
        context.own(chat.on(context.featureId(), SERVER_RESTART, m -> {
            triggers.fire(io.github.maltenn.skyblockultimate.api.Id.of("server.restarting"),
                    Map.of("reason", m.group("reason")));
            if (settings.get(RESTART)) {
                alerts.title("Server restarting soon", 4);
                alerts.sound(Alerts.Sound.WARNING);
            }
        }));
    }

    static boolean shouldShow(String kind, String level) {
        int need = switch (level) {
            case "rare" -> 0;
            case "very_rare" -> 1;
            case "crazy_rare" -> 2;
            default -> Integer.MAX_VALUE;
        };
        return ORDER.indexOf(kind) >= need;
    }
}
