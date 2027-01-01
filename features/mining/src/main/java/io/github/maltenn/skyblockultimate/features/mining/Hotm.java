package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/** /hotm works on every island. The spent label of the Heart still needs a recording. */
@RegisterFeature(id = "mining.hotm")
public final class Hotm implements Feature {
    public static final Setting<Boolean> DISABLED_HIGHLIGHT = Setting.toggle("mining.hotm.disabled_highlight", true);
    public static final ValueKey<String> ABILITY = ValueKey.of("mining.hotm_ability", String.class);
    public static final ValueKey<Long> TOKENS = ValueKey.of("mining.hotm_tokens", Long.class);
    public static final ValueKey<Long> SPENT = ValueKey.of("mining.hotm_tokens_spent", Long.class);
    public static final ValueKey<Long> TIER = ValueKey.of("mining.hotm_tier", Long.class);
    public static final ValueKey<Long> DISABLED = ValueKey.of("mining.hotm_disabled", Long.class);
    public static final ValueKey<String> PERKS = ValueKey.of("mining.hotm_perks", String.class);

    static final String TYPE = "heart_of_the_mountain";
    static final String HEART = "Heart of the Mountain";
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern AVAILABLE = TextPattern.of("menu.mining.hotm_tokens",
            "(?:Tokens?(?: of the Mountain)?(?: Available)?|Available Tokens?): (?<n>\\d{1,3})",
            "Token of the Mountain: 15", "Token of the Mountain: 3");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern USED = TextPattern.of("menu.mining.hotm_spent",
            "(?:Tokens?(?: of the Mountain)? Spent|Spent Tokens?(?: of the Mountain)?): (?<n>\\d{1,3})",
            "Tokens Spent: 9");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern REFUND = TextPattern.of("menu.mining.hotm_refund",
            "\\s*-\\s*(?<n>\\d{1,3}) Tokens? of the Mountain", "  - 4 Token of the Mountain", "- 9 Token of the Mountain");
    /** The name of the icon left of each tier. Source: live recordings 2026-12-30; OBSERVED */
    static final TextPattern RANK = TextPattern.of("menu.mining.hotm_tier",
            "Tier (?<n>\\d{1,2})", "Tier 7");
    /** The last line of a tier's icon; the tier in progress is locked too. Source: live recordings 2026-12-30; OBSERVED */
    static final TextPattern REACHED = TextPattern.of("menu.mining.hotm_tier_state", "(?<n>UNLOCKED|LOCKED)",
            "UNLOCKED", "LOCKED");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern RESET = TextPattern.anchored("chat.mining.hotm_reset", HEART,
            "Reset your Heart of the Mountain! Your Perks and Abilities have been reset\\.",
            "Reset your Heart of the Mountain! Your Perks and Abilities have been reset.");

    record Tree(Map<String, HotmPerk> perks) {
        Tree {
            perks = Map.copyOf(perks);
        }
    }

    static final ValueKey<Tree> TREE = ValueKey.of("mining.hotm_tree", Tree.class);
    private HotmPerk.Reader reader;

    @Override
    public void activate(FeatureContext context) {
        HotmReading.READING.join(context);
        Settings settings = context.service(Settings.class);
        reader = HotmReading.PERKS.of(context.service(Values.class));
        context.own(context.service(SlotOverlays.class).addIcons(context.featureId(), (name, lore, menu) ->
                TYPE.equals(menu.type()) ? decorate(name, lore, settings.get(DISABLED_HIGHLIGHT)) : Optional.empty()));
    }

    static Optional<String> find(List<String> lore, TextPattern pattern) {
        var lines = new LineMatcher(pattern);
        for (String raw : lore) {
            var match = lines.match(raw.strip());
            if (match != null) {
                return Optional.of(match.group("n"));
            }
        }
        return Optional.empty();
    }

    static boolean isCandidate(String name) {
        return !name.isBlank() && !name.contains(HEART) && !name.startsWith("Tier ");
    }

    private Optional<SlotDecoration> decorate(String name, List<String> lore, boolean highlight) {
        if (HEART.equals(name)) {
            return find(lore, AVAILABLE).map(n -> SlotDecoration.text(n, 0x55FFFF));
        }
        if (!isCandidate(name)) {
            return Optional.empty();
        }
        HotmPerk perk = reader.read(name, lore);
        // A perk without its token says "Level 1/50": that is the first level it would have.
        Optional<String> text = perk.level() > 0 && !perk.maxed() && perk.state() != HotmPerk.State.LOCKED
                ? Optional.of(Integer.toString(perk.level())) : Optional.empty();
        OptionalInt tint = OptionalInt.empty();
        if (highlight && perk.state() == HotmPerk.State.DISABLED) {
            tint = OptionalInt.of(0x66FF5555);
            text = Optional.of("off");
        } else if (perk.maxed()) {
            tint = OptionalInt.of(0x6655FF55);
        }
        return text.isEmpty() && tint.isEmpty() ? Optional.empty()
                : Optional.of(new SlotDecoration(text, 0xFFFF55, tint));
    }
}
