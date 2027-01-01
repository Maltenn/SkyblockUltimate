package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.item.ForgeTime;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

/**
 * The Heart of the Mountain page as values, saved per profile. The cost planner, mining weight, block
 * breaking and Mineshaft helpers read them, so they do not depend on the page marks' switch.
 */
final class HotmReading implements Feature {
    static final SharedReading<HotmReading> READING = new SharedReading<>(HotmReading::new);
    /** Shared with the marks on the page, so a perk is read once for both. */
    static final AcrossWarps<HotmPerk.Reader> PERKS = new AcrossWarps<>(HotmPerk.Reader::new);
    private static final Id TRACKER = Id.of("mining.hotm");
    private static final List<String> LABELS = List.of("ability", "tokens", "spent", "tier");

    private Tracker tracker;
    private Triggers triggers;
    private ValuePublisher<String> ability;
    private ValuePublisher<String> perks;
    private ValuePublisher<Long> tokens;
    private ValuePublisher<Long> spent;
    private ValuePublisher<Long> quick;
    private ValuePublisher<Long> tier;
    private ValuePublisher<Long> disabled;
    private boolean identified;
    private boolean pendingReset;
    private final Map<String, String> fields = new LinkedHashMap<>();
    private ValuePublisher<Hotm.Tree> tree;
    private final Map<String, HotmPerk> ranks = new LinkedHashMap<>();
    private HotmPerk.Reader reader;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        tracker = context.service(Trackers.class).tracker(TRACKER);
        triggers = context.service(Triggers.class);
        reader = PERKS.of(values);
        ability = context.own(values.publish(Hotm.ABILITY));
        tokens = context.own(values.publish(Hotm.TOKENS));
        spent = context.own(values.publish(Hotm.SPENT));
        quick = context.own(values.publish(ForgeTime.QUICK));
        tier = context.own(values.publish(Hotm.TIER));
        disabled = context.own(values.publish(Hotm.DISABLED));
        tree = context.own(values.publish(Hotm.TREE));
        perks = context.own(values.publish(Hotm.PERKS));
        detach();
        values.get(SkyblockValues.PROFILE_ID).ifPresent(id -> attachProfile());
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (identified || id.isEmpty()) {
                detach();
            }
            id.ifPresent(key -> attachProfile());
        }));
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> detach()));
        context.on(MenuChanged.class, event -> event.menu().filter(m -> Hotm.TYPE.equals(m.type())).ifPresent(this::read));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), Hotm.RESET, match -> {
            // A reset gives the tokens back and leaves the tier.
            fields.keySet().retainAll(List.of("tier"));
            fields.put("spent", "0");
            ranks.clear();
            pendingReset = !identified;
            publish();
            triggers.fire(Id.of("mining.hotm_reset"), Map.of());
        }));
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
    private record Written(String text, String saved, Hotm.Tree tree, long disabled) {}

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
        return new Written(text.toString(), saved.toString(), new Hotm.Tree(ranks), off);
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
        HotmPerk perk = ranks.get(HotmCosts.key("Quick Forge"));
        if (perk == null) quick.clear();
        else quick.set(quickLevel(perk));
        tree.set(written.tree);
        if (written.text.isEmpty()) {
            perks.clear();
            disabled.clear();
        } else {
            perks.set(written.text);
            disabled.set(written.disabled);
        }
    }

    static long quickLevel(HotmPerk quick) {
        return quick == null || quick.state() == HotmPerk.State.DISABLED || quick.state() == HotmPerk.State.LOCKED
                ? 0 : Math.max(0, quick.level());
    }

    private void number(String key, ValuePublisher<Long> target) {
        Optional.ofNullable(fields.get(key)).filter(HotmReading::digits).map(Long::valueOf)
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

    /**
     * The page shows five tiers and scrolls. The border between a reached and a locked tier is the player's tier;
     * elsewhere on the tree the tokens tell it, and a page full of reached tiers only corrects an older, lower one.
     */
    private void tier(int reached, int locked) {
        if (reached == HotmTree.TIERS || reached > 0 && locked == reached + 1) {
            fields.put("tier", Integer.toString(reached));
            return;
        }
        HotmPerk core = ranks.get(HotmCosts.CORE);
        if (reached > 0 && core != null && digits(fields.getOrDefault("tokens", "")) && digits(fields.getOrDefault("spent", ""))) {
            var known = HotmTree.tier(Long.parseLong(fields.get("tokens")) + Long.parseLong(fields.get("spent")),
                    core.state() == HotmPerk.State.LOCKED ? 0 : Math.max(0, core.level()));
            if (known.isPresent() && known.getAsInt() >= reached && known.getAsInt() < locked) {
                fields.put("tier", Integer.toString(known.getAsInt()));
                return;
            }
        }
        if (digits(fields.getOrDefault("tier", "")) && Integer.parseInt(fields.get("tier")) < reached) {
            fields.put("tier", Integer.toString(reached));
        }
    }

    private void read(Menu menu) {
        String before = fields.get("ability");
        var labels = Map.copyOf(fields);
        boolean changed = false;
        menu.item("Reset " + Hotm.HEART).flatMap(item -> Hotm.find(item.lore(), Hotm.REFUND))
                .ifPresent(n -> fields.put("spent", n));
        int reached = 0;
        int locked = Integer.MAX_VALUE;
        for (MenuItem item : menu.items()) {
            String name = item.name().strip();
            if (name.startsWith("Tier ")) {
                int step = Hotm.find(List.of(name), Hotm.RANK).map(Integer::parseInt).orElse(0);
                String state = Hotm.find(item.lore(), Hotm.REACHED).orElse("");
                if (state.equals("UNLOCKED")) reached = Math.max(reached, step);
                else if (state.equals("LOCKED") && step > 0) locked = Math.min(locked, step);
                continue;
            }
            if (Hotm.HEART.equals(name)) {
                Hotm.find(item.lore(), Hotm.AVAILABLE).ifPresent(n -> fields.put("tokens", n));
                Hotm.find(item.lore(), Hotm.USED).or(() -> Hotm.find(item.lore(), Hotm.REFUND)).ifPresent(n -> fields.put("spent", n));
            } else if (Hotm.isCandidate(name)) {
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
        tier(reached, locked);
        // Every other change publishes at once, so an equal page has nothing to add.
        if (changed) publish();
        else if (!labels.equals(fields)) publishFields();
        String after = fields.get("ability");
        if (after != null && !after.equals(before)) {
            triggers.fire(Id.of("mining.hotm_ability_changed"), Map.of("ability", after));
        }
    }
}
