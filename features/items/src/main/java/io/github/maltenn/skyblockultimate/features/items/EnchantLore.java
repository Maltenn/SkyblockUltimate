package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.features.items.EnchantTable.Grade;
import java.util.*;

@RegisterFeature(id = "items.enchant_lore")
public final class EnchantLore implements Feature {
    private static final String PREFIX = "items.enchant_lore.";
    public static final Setting<Boolean> COLORS = Setting.toggle(PREFIX + "colors", true);
    public static final Setting<Boolean> BOLD_MAX = Setting.toggle(PREFIX + "bold_max", true).more();
    public static final Setting<String> LAYOUT = Setting.choice(PREFIX + "layout", "compact", "compact", "list", "game");
    public static final Setting<Long> PER_LINE = Setting.wholeNumber(PREFIX + "per_line", 3, 1, 4);
    public static final Setting<String> DESCRIPTIONS = Setting.choice(PREFIX + "descriptions", "books",
            "books", "always", "never");
    public static final Setting<String> SORT = Setting.choice(PREFIX + "sort", "best_first", "best_first", "game", "a_z");
    public static final Setting<Boolean> STACKING_PROGRESS = Setting.toggle(PREFIX + "stacking_progress", true);
    public static final Setting<Boolean> UPGRADE_COST = Setting.toggle(PREFIX + "upgrade_cost", true).more();

    private static final Setting<Boolean> AUDIT = Setting.toggle("items.upgrade_audit.enabled", true);

    public static final ValueKey<String> ULTIMATE = ValueKey.of("items.held_ultimate", String.class);
    public static final ValueKey<Long> MAX = ValueKey.of("items.held_enchants_max", Long.class);
    public static final ValueKey<Long> BELOW = ValueKey.of("items.held_enchants_below_max", Long.class);
    public static final ValueKey<Long> COST = ValueKey.of("items.held_enchant_cost_to_max", Long.class);

    private record Key(String identity, int loreHash, Map<String, Integer> enchants, boolean shift,
                       long revision, int attributesHash) { }
    private record Result(Optional<LoreEdit> edit, String ultimate, long max, long below, OptionalDouble cost, boolean market) {
        List<TooltipLine> footer() {
            if (below == 0) return List.of();
            String amount = !market ? "" : cost.isPresent() ? " · " + Format.coins(cost.getAsDouble()) : " · price unknown";
            return List.of(new TooltipLine("To max enchantments: " + below + " left" + amount, TooltipLine.GRAY));
        }
    }

    private final LinkedHashMap<Key, Result> cache = new LinkedHashMap<>(64, 0.75f, true);
    private final Set<String> diagnostics = new HashSet<>();
    /** The item shown in chat that was read last, as it came and with its enchantments. */
    private SkyblockItem words, shown;
    private Settings settings;
    private EnchantPrices prices;
    private Prices coins;
    private long revision;
    private ValuePublisher<String> ultimate;
    private ValuePublisher<Long> max, below, cost;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        coins = context.service(Prices.class);
        prices = new EnchantPrices(coins);
        context.on(PricesUpdated.class, event -> {
            if (event.source() != PricesUpdated.Source.VALUATION) return;
            revision++;
            held(context.service(Values.class).get(SkyblockValues.HELD_ITEM));
        });
        for (Setting<?> option : List.of(COLORS, BOLD_MAX, LAYOUT, PER_LINE, DESCRIPTIONS, SORT,
                STACKING_PROGRESS, UPGRADE_COST)) {
            context.own(settings.onChange(option, ignored -> revision++));
        }
        Tooltips tooltips = context.service(Tooltips.class);
        context.own(tooltips.rewriteLore(context.featureId(), (item, shift) ->
                lore(item, shift)));
        context.own(tooltips.addWithShift(context.featureId(), (item, shift) ->
                shift && settings.get(UPGRADE_COST) && !item.enchantments().isEmpty() && !audited(item)
                        ? result(item, true).footer() : List.of()));
        Values values = context.service(Values.class);
        ultimate = context.own(values.publish(ULTIMATE));
        max = context.own(values.publish(MAX));
        below = context.own(values.publish(BELOW));
        cost = context.own(values.publish(COST));
        held(values.get(SkyblockValues.HELD_ITEM));
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::held));
    }

    /**
     * Missing upgrades names the next level of every enchantment with its price on the same Shift: a second line
     * that counts them says nothing more, and one sum for all of them is a sum nobody pays at once.
     */
    private boolean audited(SkyblockItem item) {
        return settings.get(AUDIT) && settings.get(UpgradeAudit.ENCHANTS) && !MissingUpgrades.type(item).isEmpty();
    }

    private Optional<LoreEdit> lore(SkyblockItem item, boolean shift) {
        // An item somebody shows in chat is only words: no id and no custom data.
        if (item.id().isEmpty()) {
            if (item != words) {
                words = item;
                shown = ShownEnchants.read(item);
            }
            item = shown;
        }
        return item.enchantments().isEmpty() ? Optional.empty() : result(item, shift).edit();
    }

    private void held(Optional<SkyblockItem> item) {
        if (item.isEmpty()) {
            ultimate.clear();
            max.clear();
            below.clear();
            cost.clear();
            return;
        }
        Result result = result(item.get(), false);
        if (result.ultimate.isEmpty()) ultimate.clear();
        else ultimate.set(result.ultimate);
        max.set(result.max);
        below.set(result.below);
        if (result.cost.isPresent()) cost.set(Math.round(result.cost.getAsDouble()));
        else cost.clear();
    }

    private Result result(SkyblockItem item, boolean shift) {
        if (prices.refresh()) cache.clear();
        // Stacking counts may change in custom data without changing the visible lore.
        int attributes = Collections.disjoint(item.enchantments().keySet(), EnchantTable.MILESTONES.keySet())
                ? 0 : item.attributes().hashCode();
        Key key = new Key(item.uuid().orElse(item.id()), item.lore().hashCode(), item.enchantments(),
                shift, revision, attributes);
        Result result = cache.computeIfAbsent(key, ignored -> analyze(item));
        if (cache.size() > 64) cache.pollFirstEntry();
        return result;
    }

    private Result analyze(SkyblockItem item) {
        var block = EnchantBlock.find(item.lore(), item.enchantments());
        Map<String, Grade> grades = new HashMap<>();
        long perfect = 0;
        long upgrades = 0;
        double total = 0;
        boolean known = true;
        String label = "";
        for (var enchant : item.enchantments().entrySet()) {
            String id = enchant.getKey();
            int level = enchant.getValue();
            var rule = EnchantTable.rule(id, item.type(), prices.top(id));
            if (rule.isEmpty()) {
                known = false;
                continue;
            }
            var cap = rule.get();
            if (cap.confidence().equals("bazaar") && EnchantTable.rule(id, item.type(), OptionalInt.empty()).isPresent()) {
                debug("Bazaar raised cap", id);
            }
            Grade grade = cap.grade(level);
            grades.put(id, grade);
            if (grade == Grade.ULTIMATE) {
                label = block.stream().flatMap(b -> b.entries().stream()).filter(e -> e.id().equals(id))
                        .map(EnchantBlock.Entry::label).findFirst().orElseGet(() -> title(id));
            } else if (grade == Grade.MAX) {
                perfect++;
            } else if (cap.kind() == EnchantTable.Kind.NORMAL) {
                upgrades++;
                var price = prices.book(id, cap.max());
                if (price.isEmpty()) known = false;
                else total += price.getAsDouble();
            }
        }
        var edit = block.flatMap(b -> {
            for (var entry : b.entries()) {
                if (entry.id().isEmpty()) continue;
                int actual = item.enchantments().get(entry.id());
                if (entry.level() != actual && actual <= EnchantTable.rule(entry.id(), item.type(),
                        prices.top(entry.id())).map(EnchantTable.Rule::max).orElse(Integer.MAX_VALUE)) {
                    debug("Lore level differs from custom data", entry.id());
                }
            }
            return EnchantLayout.edit(b, item, grades, new EnchantLayout.Options(settings.get(COLORS),
                    settings.get(BOLD_MAX), settings.get(LAYOUT), settings.get(PER_LINE).intValue(),
                    settings.get(DESCRIPTIONS), settings.get(SORT), settings.get(STACKING_PROGRESS)));
        });
        boolean market = market();
        return new Result(edit, label, perfect, upgrades, known && market ? OptionalDouble.of(total) : OptionalDouble.empty(),
                market);
    }

    /** Bazaar prices of books say nothing to a player who cannot buy them. */
    private boolean market() {
        return coins.valuation() != Valuation.NPC;
    }

    private void debug(String reason, String id) {
        if (diagnostics.add(reason + id)) {
            System.getLogger("items.enchant_lore").log(System.Logger.Level.DEBUG, reason + ": " + id);
        }
    }

    private static String title(String id) {
        StringJoiner words = new StringJoiner(" ");
        for (String word : id.split("_")) {
            if (!word.isEmpty()) words.add(Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return words.toString();
    }
}
