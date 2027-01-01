package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.LoreLine;
import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.features.items.GearFacts.Stat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** What changes when one piece of gear takes the place of another, as the lines of the comparison. */
final class GearDiff {
    /**
     * @param enchants whether the enchantments of the old piece are known
     * @param dungeon whether the player is in one, where the dungeon numbers count
     * @param worn how many worn pieces carry each set bonus, the old piece included; {@code null} when that is no worn armor
     */
    record Setting(boolean enchants, boolean dungeon, Map<String, Integer> worn, StatCaps caps) {
    }

    private static final Set<String> WEAPONS = Set.of("SWORD", "LONGSWORD", "BOW", "SHORTBOW", "GAUNTLET", "WAND");
    private static final int NAMES = 6;
    private static final int WHITE = 0xFFFFFF;
    private static final int DARK = 0x808080;

    private final SkyblockItem item;
    private final SkyblockItem old;
    private final Setting setting;
    private final GearFacts now;
    private final GearFacts before;
    private final List<LoreLine> out = new ArrayList<>();

    private GearDiff(SkyblockItem item, SkyblockItem old, Setting setting) {
        this.item = item;
        this.old = old;
        this.setting = setting;
        now = GearFacts.of(item);
        before = GearFacts.of(old);
    }

    static List<LoreLine> lines(SkyblockItem item, SkyblockItem old, Setting setting) {
        var diff = new GearDiff(item, old, setting);
        diff.sum();
        diff.stats();
        if (setting.enchants()) diff.enchants();
        diff.bonuses();
        return diff.out;
    }

    /** What a place that holds nothing yet gains. */
    static List<LoreLine> filled(SkyblockItem item, boolean dungeon) {
        var diff = new GearDiff(item, item, new Setting(false, dungeon, null, StatCaps.NONE));
        diff.rows(GearFacts.of(item).stats(), Map.of());
        return diff.out;
    }

    static LoreLine row(String label, LoreSpan... value) {
        var spans = new ArrayList<LoreSpan>();
        spans.add(new LoreSpan(label + ": ", TooltipLine.GRAY, false));
        spans.addAll(List.of(value));
        return new LoreLine(spans, -1);
    }

    static LoreSpan span(String text, int rgb) {
        return new LoreSpan(text, rgb, false);
    }

    private static int color(double change) {
        return change < 0 ? TooltipLine.RED : TooltipLine.GREEN;
    }

    // ---- stats ----

    private void stats() {
        if (!rows(now.stats(), before.stats())) {
            out.add(LoreLine.of(span("Same stats", TooltipLine.GRAY)));
        }
    }

    private boolean rows(Map<String, Stat> stats, Map<String, Stat> base) {
        int lines = out.size();
        if (item.stars() != old.stars()) {
            out.add(row("Stars", span(item.stars() + " ", WHITE),
                    span(signed(item.stars() - old.stars(), ""), color(item.stars() - old.stars()))));
        }
        var names = new LinkedHashSet<>(stats.keySet());
        names.addAll(base.keySet());
        for (String name : names) {
            Stat is = stats.getOrDefault(name, Stat.NONE);
            Stat was = base.getOrDefault(name, Stat.NONE);
            String unit = is.unit().isEmpty() ? was.unit() : is.unit();
            double plain = is.value() - was.value();
            double inside = is.dungeon() - was.dungeon();
            double main = setting.dungeon() ? inside : plain;
            boolean bracket = !setting.dungeon() && Math.abs(inside - plain) >= 0.05;
            if (Math.abs(main) < 0.05 && !bracket) continue;
            var value = new ArrayList<LoreSpan>();
            value.add(span(number(setting.dungeon() ? is.dungeon() : is.value()) + unit + " ", WHITE));
            value.add(Math.abs(main) < 0.05 ? span("±0", TooltipLine.GRAY) : span(signed(main, unit), color(main)));
            // As in the game's own lore, the number for dungeons stands behind in brackets.
            if (bracket) value.add(span(" (" + signed(inside, unit) + ")", DARK));
            out.add(row(name, value.toArray(LoreSpan[]::new)));
        }
        return out.size() > lines;
    }

    private static String signed(double change, String unit) {
        return (change < 0 ? "−" : "+") + number(Math.abs(change)) + unit;
    }

    private static String number(double value) {
        String text = String.format(Locale.ROOT, "%,.1f", value).replace('-', '−');
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    // ---- enchantments ----

    private record Named(String text, boolean ultimate, double worth) {
    }

    private void enchants() {
        var worth = UpgradeWorth.of(item, MissingUpgrades.plain(item.type()));
        var gained = new ArrayList<Named>();
        var lost = new ArrayList<Named>();
        levels().forEach((id, level) -> {
            boolean more = level[1] > level[0];
            int least = Math.min(level[0], level[1]);
            String text = name(id) + " " + Format.roman(more ? level[1] : level[0])
                    + (least > 0 ? " (" + (more ? "was " : "now ") + Format.roman(least) + ")" : "");
            double percent = worth.book(id, least, Math.max(level[0], level[1])).map(UpgradeWorth.Gain::percent).orElse(0.0);
            (more ? gained : lost).add(new Named(text, id.startsWith("ultimate_"), percent));
        });
        names("Gained", gained, TooltipLine.GREEN);
        names("Lost", lost, TooltipLine.RED);
    }

    /** Every enchantment whose level differs: before and now. */
    private Map<String, int[]> levels() {
        var levels = new HashMap<String, int[]>();
        var ids = new LinkedHashSet<>(old.enchantments().keySet());
        ids.addAll(item.enchantments().keySet());
        for (String id : ids) {
            int was = old.enchantments().getOrDefault(id, 0);
            int is = item.enchantments().getOrDefault(id, 0);
            if (was != is) levels.put(id, new int[] {was, is});
        }
        return levels;
    }

    private void names(String label, List<Named> names, int rgb) {
        if (names.isEmpty()) return;
        names.sort(Comparator.comparing(Named::ultimate).reversed()
                .thenComparing(Comparator.comparingDouble(Named::worth).reversed()).thenComparing(Named::text));
        int shown = names.size() <= NAMES + 1 ? names.size() : NAMES;
        String text = String.join(", ", names.subList(0, shown).stream().map(Named::text).toList());
        out.add(row(label, span(text + (shown < names.size() ? ", +" + (names.size() - shown) + " more" : ""), rgb)));
    }

    private static String name(String id) {
        return EnchantBooks.load().find(id).map(EnchantBooks.Book::name).orElseGet(() -> {
            var words = new StringBuilder();
            for (String word : id.replaceFirst("^ultimate_", "").split("_")) {
                if (word.isEmpty()) continue;
                if (!words.isEmpty()) words.append(' ');
                words.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
            return words.toString();
        });
    }

    // ---- set bonuses and abilities ----

    private void bonuses() {
        before.bonuses().forEach((name, total) -> {
            if (now.bonuses().containsKey(name)) return;
            int worn = setting.worn() == null ? 0 : setting.worn().getOrDefault(name, 0);
            out.add(row("Bonus lost", span(name + (total == 0 || worn == 0 ? "" : " (had " + worn + " of " + total + ")"),
                    TooltipLine.RED)));
        });
        now.bonuses().forEach((name, total) -> {
            if (before.bonuses().containsKey(name)) return;
            out.add(row("Bonus gained", span(name + (total == 0 || setting.worn() == null ? ""
                    : " (" + Math.min(total, setting.worn().getOrDefault(name, 0) + 1) + " of " + total + ")"), TooltipLine.GREEN)));
        });
        abilities("Ability lost", before.abilities(), now.abilities(), TooltipLine.RED);
        abilities("Ability gained", now.abilities(), before.abilities(), TooltipLine.GREEN);
    }

    private void abilities(String label, Set<String> has, Set<String> others, int rgb) {
        var only = has.stream().filter(name -> !others.contains(name)).toList();
        if (!only.isEmpty()) out.add(row(label, span(String.join(", ", only), rgb)));
    }

    // ---- the sum ----

    /**
     * What all of it does for the job of the piece ({@link UpgradeWorth}). Nothing unless both are for the same job and
     * every part that changes is one the tables know: two different weapons differ in more than their numbers.
     */
    private void sum() {
        String job = ReforgeJobs.job(item);
        String type = MissingUpgrades.plain(item.type());
        // The tables are made for the numbers outside dungeons.
        if (setting.dungeon() || job.isEmpty() || !job.equals(ReforgeJobs.job(old))) return;
        boolean twin = ReforgeJobs.plainId(item).equals(ReforgeJobs.plainId(old));
        if (!twin && WEAPONS.contains(type)) return;
        var worth = UpgradeWorth.of(item, type, setting.caps());
        if (worth.utility() || !worth.known() || !setting.enchants()) return;
        var more = new HashMap<String, Double>();
        var names = new LinkedHashSet<>(now.stats().keySet());
        names.addAll(before.stats().keySet());
        for (String name : names) {
            double change = now.stats().getOrDefault(name, Stat.NONE).value()
                    - before.stats().getOrDefault(name, Stat.NONE).value();
            if (change == 0) continue;
            String stat = name.equals("Bonus Attack Speed") ? "attack_speed" : name.toLowerCase(Locale.ROOT).replace(' ', '_');
            // Fortune for one crop or block counts, but the tables do not say how much.
            if (stat.endsWith("_fortune") && !worth.counts(stat)) return;
            more.merge(stat, change, Double::sum);
        }
        for (var level : levels().entrySet()) {
            var effect = UpgradeWorth.unseen(level.getKey(), level.getValue()[0], level.getValue()[1]);
            if (effect.isEmpty()) return;
            effect.get().forEach((stat, amount) -> more.merge(stat, amount, Double::sum));
        }
        var changes = worth.changes(more);
        var spans = new ArrayList<LoreSpan>();
        for (var change : changes.subList(0, Math.min(2, changes.size()))) {
            if (!spans.isEmpty()) spans.add(span(", ", TooltipLine.GRAY));
            spans.add(span(change.text(), color(change.percent())));
        }
        // Another piece also has other text, which no table weighs.
        if (!spans.isEmpty()) out.add(row(twin ? "Overall" : "Without bonuses", spans.toArray(LoreSpan[]::new)));
        var capped = worth.capped();
        if (!capped.isEmpty()) out.add(LoreLine.of(span(String.join(", ", capped), TooltipLine.GRAY)));
    }

    /** Closer than what prices move in an hour is no difference. */
    static LoreLine price(double cost, double own) {
        double more = cost - own;
        if (Math.abs(more) < 0.02 * Math.max(cost, own)) {
            return row("Price", span("about the same", TooltipLine.GOLD));
        }
        return row("Price", span("about " + Format.coins(Math.abs(more)) + (more > 0 ? " more" : " less"), TooltipLine.GOLD));
    }
}
