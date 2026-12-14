package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/**
 * Chat filter categories (#121): switch off whole kinds of noise with one toggle each. Hidden
 * lines still reach every feature and rule. All off by default; {@code /sbu settings chat} lists
 * them. For anything else, a rule with {@code hide} or {@code replace} (docs/customization.md).
 * Unverified wording, from the wiki and other mods' tests.
 */
@RegisterFeature(id = "everyday.chat_filter")
public final class ChatFilters implements Feature {
    /** One category: its switch and the lines it hides. */
    public record Category(Setting<Boolean> setting, List<TextPattern> patterns) {
    }

    public static final Category WARPING = category("warping",
            TextPattern.of("chat.filter.warping", "Warping(?: you to your SkyBlock island)?\\.\\.\\.",
                    "Warping...", "Warping you to your SkyBlock island..."),
            TextPattern.of("chat.filter.sending", "(?:Sending to server|Request join for) .+\\.\\.\\.",
                    "Sending to server mini123A...", "Request join for Hub #12 (mini123A)..."));
    public static final Category PROFILE = category("profile",
            TextPattern.of("chat.filter.profile", "(?:You are playing on profile: .+|Profile ID: [0-9a-f-]+|"
                    + "Welcome to Hypixel SkyBlock!)", "You are playing on profile: Apple",
                    "Profile ID: 0b6e6c1a-1d2b-4c35-8b1d-2f3a4b5c6d7e", "Welcome to Hypixel SkyBlock!"));
    public static final Category ABILITY_DAMAGE = category("ability_damage",
            TextPattern.of("chat.filter.ability_damage", "Your .+ hit [\\d,]+ enem(?:y|ies) for [\\d,.]+ damage\\.",
                    "Your Implosion hit 3 enemies for 1,234,567.8 damage."));
    public static final Category COOLDOWNS = category("cooldowns",
            TextPattern.of("chat.filter.cooldowns", "(?:This ability is on cooldown for \\d+s\\.|There are blocks in the way!)",
                    "This ability is on cooldown for 3s.", "There are blocks in the way!"));
    public static final Category LOBBY_JOINS = category("lobby_joins",
            TextPattern.of("chat.filter.lobby_joins", "(?: >>> )?(?:\\[[A-Z+]+\\] )?\\w{1,16} joined the lobby!(?: <<<)?",
                    "[MVP+] Someone joined the lobby!", " >>> [MVP++] Someone joined the lobby! <<<"));
    public static final Category LOGINS = category("logins",
            TextPattern.of("chat.filter.logins", "(?:Friend|Guild) > \\w{1,16} (?:joined|left)\\.",
                    "Friend > Someone joined.", "Guild > Someone left."));
    public static final Category KILL_COMBO = category("kill_combo",
            TextPattern.of("chat.filter.kill_combo", "(?:\\+\\d+ Kill Combo.*|Your Kill Combo has expired!.*)",
                    "+5 Kill Combo +3% ✯ Magic Find", "Your Kill Combo has expired! You reached a 12 Kill Combo"));

    public static final List<Category> CATEGORIES = List.of(WARPING, PROFILE, ABILITY_DAMAGE, COOLDOWNS, LOBBY_JOINS,
            LOGINS, KILL_COMBO);

    /** Settings for the settings screen: one switch per category. */
    public static final Setting<Boolean> WARPING_ON = WARPING.setting();
    public static final Setting<Boolean> PROFILE_ON = PROFILE.setting();
    public static final Setting<Boolean> ABILITY_DAMAGE_ON = ABILITY_DAMAGE.setting();
    public static final Setting<Boolean> COOLDOWNS_ON = COOLDOWNS.setting();
    public static final Setting<Boolean> LOBBY_JOINS_ON = LOBBY_JOINS.setting();
    public static final Setting<Boolean> LOGINS_ON = LOGINS.setting();
    public static final Setting<Boolean> KILL_COMBO_ON = KILL_COMBO.setting();

    private static Category category(String id, TextPattern... patterns) {
        return new Category(Setting.toggle("everyday.chat_filter." + id, false), List.of(patterns));
    }

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        context.own(context.service(ChatFilter.class).add(context.featureId(), line -> decide(line, settings)));
    }

    static ChatFilter.Decision decide(String line, Settings settings) {
        for (Category category : CATEGORIES) {
            if (!settings.get(category.setting())) {
                continue;
            }
            for (TextPattern pattern : category.patterns()) {
                if (pattern.compiled().matcher(line).matches()) {
                    return ChatFilter.Decision.HIDE;
                }
            }
        }
        return ChatFilter.Decision.KEEP;
    }
}
