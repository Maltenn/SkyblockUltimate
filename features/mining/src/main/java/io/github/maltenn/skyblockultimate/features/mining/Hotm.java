package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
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
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;

/** /hotm works on every island. Menu and reset wording are unverified. */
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
    private static final TextPattern AVAILABLE = TextPattern.of("menu.mining.hotm_tokens",
            "(?:Tokens?(?: of the Mountain)?(?: Available)?|Available Tokens?): (?<n>\\d{1,3})",
            "Token of the Mountain: 3");
    private static final TextPattern USED = TextPattern.of("menu.mining.hotm_spent",
            "(?:Tokens?(?: of the Mountain)? Spent|Spent Tokens?(?: of the Mountain)?): (?<n>\\d{1,3})",
            "Tokens Spent: 9");
    private static final TextPattern REFUND = TextPattern.of("menu.mining.hotm_refund",
            "-\\s*(?<n>\\d{1,3}) Tokens? of the Mountain", "- 9 Token of the Mountain");
    private static final TextPattern RANK = TextPattern.of("menu.mining.hotm_tier",
            "(?:Heart of the Mountain )?(?:Tier|Level):? (?<n>\\d{1,3})(?:/\\d+)?", "Tier 7");
    private static final TextPattern RESET = TextPattern.anchored("chat.mining.hotm_reset", HEART,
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
    private final Map<String, String> ranks = new LinkedHashMap<>();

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
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents ->
                contents.menu().filter(m -> TYPE.equals(m.type())).map(m -> panel(m, values)).orElse(Element.EMPTY)));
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
            String current = ranks.getOrDefault(fields.get("ability"), "");
            if (current.endsWith("disabled") || current.endsWith("locked")) {
                fields.remove("ability");
            }
            tracker.label("perks").orElse("").lines().forEach(line -> {
                int split = line.lastIndexOf(": ");
                if (split > 0) {
                    ranks.putIfAbsent(line.substring(0, split), line.substring(split + 2));
                }
            });
        }
        pendingReset = false;
        publish();
    }

    private void publish() {
        String text = ranks.entrySet().stream().map(e -> e.getKey() + ": " + e.getValue())
                .collect(Collectors.joining("\n"));
        if (identified) {
            for (String key : LABELS) {
                tracker.setLabel(key, fields.getOrDefault(key, ""));
            }
            tracker.setLabel("perks", text);
        }
        Optional.ofNullable(fields.get("ability")).ifPresentOrElse(ability::set, ability::clear);
        number("tokens", tokens);
        number("spent", spent);
        number("tier", tier);
        if (text.isEmpty()) {
            perks.clear();
            disabled.clear();
        } else {
            perks.set(text);
            disabled.set(ranks.values().stream().filter(s -> s.endsWith("disabled")).count());
        }
    }

    private void number(String key, ValuePublisher<Long> target) {
        Optional.ofNullable(fields.get(key)).filter(s -> s.matches("\\d{1,3}")).map(Long::valueOf)
                .ifPresentOrElse(target::set, target::clear);
    }

    private static Optional<String> find(List<String> lore, TextPattern pattern) {
        for (String raw : lore) {
            var match = pattern.compiled().matcher(raw.strip());
            if (match.matches()) {
                return Optional.of(match.group("n"));
            }
        }
        return Optional.empty();
    }

    private void read(Menu menu) {
        String before = fields.get("ability");
        menu.item("Reset " + HEART).flatMap(item -> find(item.lore(), REFUND))
                .ifPresent(n -> fields.put("spent", n));
        for (MenuItem item : menu.items()) {
            String name = item.name().strip();
            if (HEART.equals(name)) {
                find(item.lore(), AVAILABLE).ifPresent(n -> fields.put("tokens", n));
                find(item.lore(), USED).or(() -> find(item.lore(), REFUND)).ifPresent(n -> fields.put("spent", n));
                find(item.lore(), RANK).ifPresent(n -> fields.put("tier", n));
            } else if (isCandidate(name)) {
                HotmPerk perk = HotmPerk.read(name, item.lore());
                if (perk.level() >= 0 || perk.state() != HotmPerk.State.UNKNOWN) {
                    ranks.put(name, perk.summary());
                }
                if (perk.selected()) {
                    fields.put("ability", name);
                } else if (perk.state() == HotmPerk.State.DISABLED || perk.state() == HotmPerk.State.LOCKED) {
                    fields.remove("ability", name);
                }
            }
        }
        publish();
        String after = fields.get("ability");
        if (after != null && !after.equals(before)) {
            triggers.fire(Id.of("mining.hotm_ability_changed"), Map.of("ability", after));
        }
    }

    private static boolean isCandidate(String name) {
        return !name.isBlank() && !name.contains(HEART) && !name.startsWith("Tier ");
    }

    private static Optional<SlotDecoration> decorate(String name, List<String> lore, boolean highlight) {
        if (HEART.equals(name)) {
            return find(lore, AVAILABLE).map(n -> SlotDecoration.text(n, 0x55FFFF));
        }
        if (!isCandidate(name)) {
            return Optional.empty();
        }
        HotmPerk perk = HotmPerk.read(name, lore);
        Optional<String> text = perk.level() > 0 && !perk.maxed()
                ? Optional.of(Integer.toString(perk.level())) : Optional.empty();
        OptionalInt tint = OptionalInt.empty();
        if (highlight && perk.state() == HotmPerk.State.DISABLED) {
            tint = OptionalInt.of(0x66FF5555);
        } else if (perk.maxed()) {
            tint = OptionalInt.of(0x6655FF55);
        }
        return text.isEmpty() && tint.isEmpty() ? Optional.empty()
                : Optional.of(new SlotDecoration(text, 0xFFFF55, tint));
    }

    static Element panel(Menu menu, ValueReader values) {
        Map<String, List<Element>> groups = new LinkedHashMap<>();
        for (MenuItem item : menu.items()) {
            if (!isCandidate(item.name())) {
                continue;
            }
            HotmPerk perk = HotmPerk.read(item.name(), item.lore());
            if (perk.cost() == null || perk.maxed()) {
                continue;
            }
            String currency = perk.cost().currency();
            String next = format(perk.cost().amount());
            var total = perk.total();
            String max = currency.endsWith(" Powder") && total.isPresent() ? format(total.getAsLong()) : "?";
            groups.computeIfAbsent(currency, key -> new ArrayList<>()).add(Ui.row(perk.name(), next + " / " + max));
        }
        List<Element> rows = new ArrayList<>();
        groups.forEach((currency, costs) -> {
            Optional<Long> have = values.get(TOKENS);
            for (Powder.Type type : Powder.Type.values()) {
                if (currency.equals(type.label() + " Powder")) {
                    have = values.get(type.amount());
                }
            }
            rows.add(Ui.row(currency, "Have " + have.map(Hotm::format).orElse("?")));
            rows.addAll(costs);
        });
        return rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Next / To max"), rows);
    }

    private static String format(long amount) {
        return String.format(Locale.ROOT, "%,d", amount);
    }
}
