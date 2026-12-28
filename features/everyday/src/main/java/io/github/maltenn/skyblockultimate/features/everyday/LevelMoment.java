package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Kind;
import io.github.maltenn.skyblockultimate.api.hud.HudMoments.Moment;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.PayoutPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A new skill or SkyBlock level lifts out of the experience bar for a moment (round 17, "Lift"). It reads the
 * game's own chat lines and leaves them where they are.
 */
@RegisterFeature(id = "everyday.level_moment")
public final class LevelMoment implements Feature {
    /** {@code off} is what the Vanilla look starts with: the feature stays, nothing is drawn. */
    public static final Setting<String> LOOK = Setting.choice("everyday.level_moment.look", "lift", "off", "lift");

    @Override
    public void activate(FeatureContext context) {
        ChatPatterns chat = context.service(ChatPatterns.class);
        HudMoments moments = context.service(HudMoments.class);
        Settings settings = context.service(Settings.class);
        Consumer<Moment> show = moment -> {
            if (!"off".equals(settings.get(LOOK))) {
                moments.show(moment);
            }
        };
        context.own(chat.on(context.featureId(), PayoutPatterns.SKILL_UP,
                match -> moment(match.group("what"), null).ifPresent(show)));
        context.own(chat.on(context.featureId(), PayoutPatterns.SKYBLOCK_UP,
                match -> moment(match.group("what"), "SkyBlock level").ifPresent(show)));
    }

    /** What to show for a level line, with {@code label} in place of the line's own name; empty for text that is no level. */
    static Optional<Moment> moment(String what, String label) {
        var match = PayoutPatterns.LEVEL_STEP.compiled().matcher(what);
        if (!match.matches()) {
            return Optional.empty();
        }
        String from = match.group("from");
        return Optional.of(new Moment(Kind.LEVEL_UP, label == null ? match.group("name") : label,
                from == null ? "" : number(from), number(match.group("to"))));
    }

    /** The game writes skill levels in Roman numerals; large, a number reads faster. */
    private static String number(String level) {
        return Character.isDigit(level.charAt(0)) ? level : Integer.toString(TierEntry.number(level));
    }
}
