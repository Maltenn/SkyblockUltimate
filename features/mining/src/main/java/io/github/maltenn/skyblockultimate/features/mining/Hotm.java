package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.StringJoiner;

/** /hotm works on every island. The spent and tier labels still need a recording. */
@RegisterFeature(id = "mining.hotm")
public final class Hotm implements Feature {
    public static final Setting<Boolean> DISABLED_HIGHLIGHT = Setting.toggle("mining.hotm.disabled_highlight", true);
    public static final ValueKey<String> ABILITY = ValueKey.of("mining.hotm_ability", String.class);
    public static final ValueKey<Long> TOKENS = ValueKey.of("mining.hotm_tokens", Long.class);
    public static final ValueKey<Long> SPENT = ValueKey.of("mining.hotm_tokens_spent", Long.class);
    public static final ValueKey<Long> TIER = ValueKey.of("mining.hotm_tier", Long.class);
    public static final ValueKey<Long> DISABLED = ValueKey.of("mining.hotm_disabled", Long.class);
    public static final ValueKey<String> PERKS = ValueKey.of("mining.hotm_perks", String.class);

    private static final String TYPE = "heart_of_the_mountain";
    private static final String HEART = "Heart of the Mountain";
    private static final List<String> LABELS = List.of("ability", "tokens", "spent", "tier");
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
    /** Source: no reference; UNVERIFIED */
    static final TextPattern RANK = TextPattern.of("menu.mining.hotm_tier",
            "(?:Heart of the Mountain )?(?:Tier|Level):? (?<n>\\d{1,3})(?:/\\d+)?", "Tier 7");
    /** Source: SkyHanni HotmData.kt; OBSERVED */
    static final TextPattern RESET = TextPattern.anchored("chat.mining.hotm_reset", HEART,
            "Reset your Heart of the Mountain! Your Perks and Abilities have been reset\\.",
            "Reset your Heart of the Mountain! Your Perks and Abilities have been reset.");

    private Tracker tracker;
    private Triggers triggers;
    private ValuePublisher<String> ability;
    private ValuePublisher<String> perks;
    private ValuePublisher<Long> tokens;
    private ValuePublisher<Long> spent;
    private ValuePublisher<Long> tier;
    private ValuePublisher<Long> disabled;
    private boolean identified;
    private boolean pendingReset;
    private final Map<String, String> fields = new LinkedHashMap<>();
    record Tree(Map<String, HotmPerk> perks) {
        Tree {
            perks = Map.copyOf(perks);
        }
    }

    static final ValueKey<Tree> TREE = ValueKey.of("mining.hotm_tree", Tree.class);
    private ValuePublisher<Tree> tree;
    private final Map<String, HotmPerk> ranks = new LinkedHashMap<>();
    private final HotmPerk.Reader reader = new HotmPerk.Reader();

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        ability = context.own(values.publish(ABILITY));
        tokens = context.own(values.publish(TOKENS));
        spent = context.own(values.publish(SPENT));
        tier = context.own(values.publish(TIER));
        disabled = context.own(values.publish(DISABLED));
        tree = context.own(values.publish(TREE));
        perks = context.own(values.publish(PERKS));
        detach();
        values.get(SkyblockValues.PROFILE_ID).ifPresent(id -> attachProfile());
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (identified || id.isEmpty()) {
                detach();
            }
            id.ifPresent(key -> attachProfile());
        }));
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> detach()));
        context.on(MenuChanged.class, event -> event.menu().filter(m -> TYPE.equals(m.type())).ifPresent(this::read));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), RESET, match -> {
            fields.clear();
            ranks.clear();
            pendingReset = !identified;
            publish();
            triggers.fire(Id.of("mining.hotm_reset"), Map.of());
        }));
        context.own(context.service(SlotOverlays.class).addIcons(context.featureId(), (name, lore, menu) ->
                TYPE.equals(menu.type()) ? decorate(name, lore, settings.get(DISABLED_HIGHLIGHT)) : Optional.empty()));
    }

    private void detach() {
        identified = false;
        pendingReset = false;
        fields.clear();
        ranks.clear();
        publish();
    }

    // A menu (or reset) can arrive before the UUID. Only fill gaps from this profile's saved labels.
    private void attachProfile() {
        identified = true;
        if (!pendingReset) {
            for (String key : LABELS) {
                tracker.label(key).filter(s -> !s.isEmpty()).ifPresent(s -> fields.putIfAbsent(key, s));
            }
            // A previously selected ability may already have appeared as unselected on this page.
            HotmPerk current = ranks.get(fields.get("ability"));
            if (current != null && (current.state() == HotmPerk.State.DISABLED || current.state() == HotmPerk.State.LOCKED)) {
                fields.remove("ability");
            }
            tracker.label("perks").orElse("").lines().forEach(line -> {
                int split = line.lastIndexOf(": ");
                if (split > 0) {
                    String name = line.substring(0, split);
                    ranks.putIfAbsent(HotmCosts.key(name), HotmPerk.restore(name, line.substring(split + 2)));
                }
            });
        }
        pendingReset = false;
        publish();
    }

    /** The perks as published, written again only when one changed. */
    private record Written(String text, String saved, Tree tree, long disabled) {}

    private Written written;

    /** One perk in both texts, kept while the perk is equal. */
    private record Line(HotmPerk perk, String text, String saved) {}

    private final Map<String, Line> lines = new HashMap<>();

    private Written written() {
        lines.keySet().retainAll(ranks.keySet());
        var text = new StringJoiner("\n");
        var saved = new StringJoiner("\n");
        long off = 0;
        for (var rank : ranks.entrySet()) {
            HotmPerk perk = rank.getValue();
            Line line = lines.get(rank.getKey());
            if (line == null || !line.perk.equals(perk)) {
                line = new Line(perk, perk.name() + ": " + perk.summary(), perk.name() + ": " + perk.saved());
                lines.put(rank.getKey(), line);
            }
            text.add(line.text);
            saved.add(line.saved);
            if (perk.state() == HotmPerk.State.DISABLED) off++;
        }
        return new Written(text.toString(), saved.toString(), new Tree(ranks), off);
    }

    private void publish() {
        written = written();
        publishFields();
    }

    private void publishFields() {
        if (identified) {
            for (String key : LABELS) {
                tracker.setLabel(key, fields.getOrDefault(key, ""));
            }
            tracker.setLabel("perks", written.saved);
        }
        Optional.ofNullable(fields.get("ability")).ifPresentOrElse(ability::set, ability::clear);
        number("tokens", tokens);
        number("spent", spent);
        number("tier", tier);
        tree.set(written.tree);
        if (written.text.isEmpty()) {
            perks.clear();
            disabled.clear();
        } else {
            perks.set(written.text);
            disabled.set(written.disabled);
        }
    }

    private void number(String key, ValuePublisher<Long> target) {
        Optional.ofNullable(fields.get(key)).filter(Hotm::digits).map(Long::valueOf)
                .ifPresentOrElse(target::set, target::clear);
    }

    /** One to three digits, as a saved label may be damaged. */
    private static boolean digits(String text) {
        if (text.isEmpty() || text.length() > 3) return false;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) < '0' || text.charAt(i) > '9') return false;
        }
        return true;
    }

    private static Optional<String> find(List<String> lore, TextPattern pattern) {
        var lines = new LineMatcher(pattern);
        for (String raw : lore) {
            var match = lines.match(raw.strip());
            if (match != null) {
                return Optional.of(match.group("n"));
            }
        }
        return Optional.empty();
    }

    private void read(Menu menu) {
        String before = fields.get("ability");
        var labels = Map.copyOf(fields);
        boolean changed = false;
        menu.item("Reset " + HEART).flatMap(item -> find(item.lore(), REFUND))
                .ifPresent(n -> fields.put("spent", n));
        for (MenuItem item : menu.items()) {
            String name = item.name().strip();
            if (HEART.equals(name)) {
                find(item.lore(), AVAILABLE).ifPresent(n -> fields.put("tokens", n));
                find(item.lore(), USED).or(() -> find(item.lore(), REFUND)).ifPresent(n -> fields.put("spent", n));
                find(item.lore(), RANK).ifPresent(n -> fields.put("tier", n));
            } else if (isCandidate(name)) {
                HotmPerk perk = reader.read(name, item.lore());
                if (perk.cost() != null || perk.level() >= 0 || perk.state() != HotmPerk.State.UNKNOWN
                        || HotmCosts.RULES.containsKey(HotmCosts.key(name))) {
                    changed |= !perk.equals(ranks.put(HotmCosts.key(name), perk));
                }
                if (perk.selected()) {
                    fields.put("ability", name);
                } else if (perk.state() == HotmPerk.State.DISABLED || perk.state() == HotmPerk.State.LOCKED) {
                    fields.remove("ability", name);
                }
            }
        }
        // Every other change publishes at once, so an equal page has nothing to add.
        if (changed) publish();
        else if (!labels.equals(fields)) publishFields();
        String after = fields.get("ability");
        if (after != null && !after.equals(before)) {
            triggers.fire(Id.of("mining.hotm_ability_changed"), Map.of("ability", after));
        }
    }

    private static boolean isCandidate(String name) {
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
        Optional<String> text = perk.level() > 0 && !perk.maxed()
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
