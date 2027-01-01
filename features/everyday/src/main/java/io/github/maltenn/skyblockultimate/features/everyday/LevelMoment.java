package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.CollectionProgress;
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
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A new skill or SkyBlock level shows over the experience bar for a moment (rounds 17 and 18). It reads the
 * game's own chat lines and leaves them where they are. The nearer a level is to its skill's highest, the more is made of it.
 */
@RegisterFeature(id = "everyday.level_moment")
public final class LevelMoment implements Feature {
    /**
     * {@code lift}: the whole way to the highest level as a track that fills. {@code band}: a wide band with the number
     * between two lines. {@code crest}: a shield that gets wings and a crown. {@code off} is what the Vanilla look starts
     * with: the feature stays, nothing is drawn.
     */
    public static final Setting<String> LOOK = Setting.choice("everyday.level_moment.look", "lift", "off", "lift", "band", "crest");

    /**
     * The highest level of each skill, from docs/game/skills-collections-progression.md. Farming and Taming begin with 50
     * and are raised to 60, so their 50 is a round level and 60 the finale. A name that is not here has no finale.
     */
    private static final Map<String, Integer> TOPS = Map.ofEntries(Map.entry("Combat", 60), Map.entry("Farming", 60),
            Map.entry("Fishing", 50), Map.entry("Mining", 60), Map.entry("Foraging", 57), Map.entry("Enchanting", 60),
            Map.entry("Alchemy", 50), Map.entry("Carpentry", 50), Map.entry("Taming", 60), Map.entry("Hunting", 50),
            Map.entry("Dungeoneering", 50), Map.entry("Catacombs", 50), Map.entry("The Catacombs", 50),
            Map.entry("Healer", 50), Map.entry("Mage", 50), Map.entry("Berserk", 50), Map.entry("Archer", 50),
            Map.entry("Tank", 50), Map.entry("Runecrafting", 25), Map.entry("Social", 25));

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
        // The level comes with the heading or in the message after it.
        boolean[] heading = new boolean[1];
        context.own(chat.on(context.featureId(), PayoutPatterns.SKYBLOCK_UP, match -> {
            String what = match.group("what");
            heading[0] = what == null;
            if (what != null) moment(what, "SkyBlock level").ifPresent(show);
        }));
        context.own(chat.on(context.featureId(), PayoutPatterns.SKYBLOCK_LEVEL, match -> {
            if (heading[0]) moment(match.group("what"), "SkyBlock level").ifPresent(show);
            heading[0] = false;
        }));
    }

    /** What to show for a level line, with {@code label} in place of the line's own name; empty for text that is no level. */
    static Optional<Moment> moment(String what, String label) {
        var match = PayoutPatterns.LEVEL_STEP.compiled().matcher(what);
        if (!match.matches()) {
            return Optional.empty();
        }
        String from = match.group("from");
        String name = label == null ? match.group("name") : label;
        String to = number(match.group("to"));
        int level = to.length() > 6 ? 0 : Integer.parseInt(to);
        return Optional.of(new Moment(Kind.LEVEL_UP, name, from == null ? "" : number(from), to, level,
                TOPS.getOrDefault(name, 0)));
    }

    /** The game writes skill levels in Roman numerals; large, a number reads faster. */
    private static String number(String level) {
        return Character.isDigit(level.charAt(0)) ? level : Integer.toString(CollectionProgress.number(level));
    }
}
