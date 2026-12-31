package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SlayerLevelPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only explicit lock text excludes a tier. */
final class SlayerLevelMenus implements Tooltips.ShiftProvider {
    /** Source: recording 2026-12-17 (not committed), SkyHanni SlayerType.kt, Skyblocker SlayerType.java; VERIFIED */
    static final TextPattern TITLE = TextPattern.of("menu.combat.slayer_boss",
            "Revenant Horror|Tarantula Broodfather|Sven Packmaster|Voidgloom Seraph|Inferno Demonlord"
                    + "|(?:Riftstalker )?Bloodfiend|Atoned Horror|Conjoined Brood|Packmaster Soul",
            "Revenant Horror", "Atoned Horror", "Conjoined Brood", "Packmaster Soul", "Bloodfiend");
    /** The amounts stand on the next line. Source: recording 2026-12-17 (not committed); VERIFIED */
    static final TextPattern PROGRESS = TextPattern.anchored("menu.combat.slayer_level_progress", " Slayer XP to LVL ",
            SlayerLevel.WORD + " Slayer XP to LVL (?<next>\\d):(?: (?<xp>" + SlayerTracker.NUMBER
                    + ")\\s*/\\s*(?<goal>" + SlayerTracker.NUMBER + "))?",
            "Enderman Slayer XP to LVL 8:", "Zombie Slayer XP to LVL 8: 276,544/400,000");
    /** The line under a progress heading, here and in the RNG meter. Source: recording 2026-12-17 (not committed); VERIFIED */
    static final TextPattern BAR = TextPattern.anchored("menu.combat.slayer_progress_bar", "/",
            "(?<xp>" + SlayerTracker.NUMBER + ")\\s*/\\s*(?<goal>" + SlayerTracker.NUMBER + ")",
            "211,598/400k", "2,631,638/25M");
    /** Source: recording 2026-12-17 (not committed); VERIFIED */
    static final TextPattern CURRENT = TextPattern.anchored("menu.combat.slayer_level_current", "Current LVL: ",
            "Current LVL: (?<level>\\d)", "Current LVL: 7");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern MAX = TextPattern.of("menu.combat.slayer_level_maxed",
            ".*LVL MAXED OUT.*|.*Max level reached.*", "LVL MAXED OUT!", "Max level reached");
    /** Source: recording 2026-12-17 (not committed); VERIFIED */
    static final TextPattern REWARD = TextPattern.anchored("menu.combat.slayer_tier_reward", "Reward: ",
            "Reward: (?<xp>" + SlayerLevel.NUMBER + ") " + SlayerLevel.WORD + " Slayer XP.*",
            "Reward: 5 Wolf Slayer XP", "Reward: 500 Zombie Slayer XP + Boss drops");
    static final TextPattern LEVEL = SlayerLevelPatterns.MENU;
    /** Source: no reference; UNVERIFIED */
    static final TextPattern LOCK = TextPattern.of("menu.combat.slayer_tier_locked",
            "(?i)(?:Requires .*|Locked!?|Slay .+!)", "Requires Combat Level XXV!", "LOCKED");

    private static final Pattern ICONS = Pattern.compile("[\\p{Co}\\x{10000}-\\x{10FFFF}]");

    private final TitleMatch title = new TitleMatch(TITLE);
    private final LineMatcher progress = new LineMatcher(PROGRESS);
    private final LineMatcher bar = new LineMatcher(BAR);
    private final LineMatcher current = new LineMatcher(CURRENT);
    private final LineMatcher max = new LineMatcher(MAX);
    private final LineMatcher reward = new LineMatcher(REWARD);
    private final LineMatcher level = new LineMatcher(LEVEL);
    private final LineMatcher lock = new LineMatcher(LOCK);
    private final SlayerLevel feature;
    private final Settings settings;
    private final SkyblockState game;
    private final Values values;
    private final Map<Tier, Long> rewards = new HashMap<>();
    private final Set<Tier> locked = new HashSet<>();

    SlayerLevelMenus(FeatureContext context, SlayerLevel feature) {
        this.feature = feature;
        settings = context.service(Settings.class);
        game = context.service(SkyblockState.class);
        values = context.service(Values.class);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.own(context.service(MenuPanels.class).add(context.featureId(),
                contents -> contents.menu().map(this::panel).orElse(Element.EMPTY)));
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this));
    }

    void reset() {
        rewards.clear();
        locked.clear();
    }

    Long reward(Tier tier) {
        return rewards.get(tier);
    }

    private SlayerLevels boss(Menu menu) {
        return title.test(menu.title()) ? SlayerLevels.fromBoss(menu.title()) : null;
    }

    void read(Menu menu) {
        if (menu.type().equals("slayer")) {
            for (MenuItem item : menu.items()) {
                for (String lore : item.lore()) {
                    var match = level.match(lore.strip());
                    if (match == null) continue;
                    var line = SlayerLevels.fromWord(match.group("word"));
                    if (line != null) feature.levelOnly(line, Integer.parseInt(match.group("level")), false);
                }
            }
            return;
        }
        var line = boss(menu);
        if (line == null) return;
        SlayerLevelState read = null;
        for (MenuItem item : menu.items()) {
            Tier tier = Tier.parse(item.name());
            if (tier != null && tier.line() == line) {
                readTier(tier, item);
            } else if (LineMatcher.once(RewardPatterns.BUTTON, item.name()) != null) {
                int next = 0;
                for (String lore : item.lore()) {
                    String text = lore.strip();
                    if (max.matches(text)) {
                        read = new SlayerLevelState(line.maxLevel(), -1, -1, true, "menu");
                    }
                    var now = current.match(text);
                    if (now != null) feature.levelOnly(line, Integer.parseInt(now.group("level")), false);
                    var match = progress.match(text);
                    if (match != null) {
                        next = line.word.equals(match.group("word")) ? Integer.parseInt(match.group("next")) : 0;
                        if (match.group("goal") == null) continue;
                    } else {
                        match = next == 0 ? null : bar.match(text);
                    }
                    if (match == null) continue;
                    long xp = number(match, "xp");
                    long goal = number(match, "goal");
                    if (next > 0 && next <= line.maxLevel() && goal > 0 && xp <= goal) {
                        read = new SlayerLevelState(next - 1, line.menuXp(next, xp, goal), goal - xp, false, "menu");
                    }
                }
            }
        }
        if (read != null) feature.update(line, read);
        feature.opened(line);
    }

    private static long number(Matcher match, String group) {
        return SlayerTracker.amount(match.group(group));
    }

    private void readTier(Tier tier, MenuItem item) {
        locked.remove(tier);
        for (String lore : item.lore()) {
            String text = lore.strip();
            if (lock.matches(text)) locked.add(tier);
            var reward = this.reward.match(text);
            if (reward != null && tier.line().word.equals(reward.group("word"))) {
                long xp = number(reward, "xp");
                if (xp == tier.base()) rewards.remove(tier);
                else if (xp > 0) rewards.put(tier, xp);
            }
        }
    }

    private Tier best(SlayerLevels line) {
        Tier best = null;
        var state = feature.state(line);
        double lowest = Double.POSITIVE_INFINITY;
        for (int i = 1; i <= line.maxTier(); i++) {
            Tier tier = new Tier(line, i);
            if (locked.contains(tier) || state != null && !line.opens(i, state.level())) continue;
            double price = tier.cost() / feature.reward(tier);
            if (price < lowest) {
                best = tier;
                lowest = price;
            }
        }
        return best;
    }

    /** Zombie, Spider and Wolf at level VII take 4% off every quest. Source: docs/game/guides/slayers.md. */
    private boolean cheaper() {
        for (var line : List.of(SlayerLevels.ZOMBIE, SlayerLevels.SPIDER, SlayerLevels.WOLF)) {
            var state = feature.state(line);
            if (state == null || state.level() < 7) return false;
        }
        return true;
    }

    private String summary(SlayerLevels line, SlayerLevelState state) {
        if (state.maxed()) return "Max";
        if (state.toNext() < 0) return "LVL " + state.level();
        String label = SlayerTracker.shortNumber(state.toNext()) + " XP to " + (state.level() + 1);
        Tier tier = best(line);
        return tier == null ? label : label + " · ×" + SlayerLevels.bossesNeeded(state.toNext(), feature.reward(tier))
                + " Tier " + tier.roman();
    }

    private Element panel(Menu menu) {
        if (!settings.get(SlayerLevel.PANEL)) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        if (menu.type().equals("slayer")) {
            boolean unread = false;
            for (var line : SlayerLevels.values()) {
                var state = feature.state(line);
                String label = line.boss.substring(0, line.boss.indexOf(' '));
                if (state == null) unread = true;
                else {
                    boolean levelOnly = !state.maxed() && state.toNext() < 0;
                    unread |= levelOnly;
                    rows.add(Ui.row(levelOnly ? label : label + " " + state.level(), summary(line, state),
                            state.maxed() ? Tone.SUCCESS : Tone.NEUTRAL));
                }
            }
            if (unread) rows.add(Ui.hint("Open a boss to read its XP"));
            return Ui.card(Ui.header("Slayer levels"), rows);
        }
        var line = boss(menu);
        if (line == null) return Element.EMPTY;
        var state = feature.state(line);
        if (state == null) return Element.EMPTY;
        String label = "LVL " + state.level();
        if (state.maxed()) return Ui.card(line.boss, Ui.row(label, "Max", Tone.SUCCESS));
        if (state.toNext() < 0) return Ui.card(line.boss, Ui.hint(label));
        rows.add(Ui.row(label, String.format(java.util.Locale.ROOT, "%,d XP to LVL %d", state.toNext(), state.level() + 1)));
        if (state.xp() >= 0) rows.add(Ui.meter((float) line.percentInLevel(state.xp()) / 100f));
        Tier best = best(line);
        boolean half = values.get(SlayerLevel.SLASHED).orElse(false);
        boolean cheaper = cheaper();
        // Nobody goes for a level with thousands of the lowest bosses: the two highest open tiers and the best one.
        int shown = 0;
        for (int i = line.maxTier(); i >= 1; i--) {
            Tier tier = new Tier(line, i);
            if (locked.contains(tier) || shown >= 2 && !tier.equals(best)) continue;
            shown++;
            long count = SlayerLevels.bossesNeeded(state.toNext(), feature.reward(tier));
            long cost = count * tier.cost() * (half ? 50 : 100) * (cheaper ? 96 : 100) / 10_000;
            long time = feature.seconds(count);
            rows.add(Ui.row("Tier " + tier.roman(), "×" + SlayerTracker.grouped(count) + " · " + SlayerTracker.shortNumber(cost) + " " + line.unit()
                    + (time < 0 ? "" : " · " + SlayerLevel.duration(time)), tier.equals(best) ? Tone.SUCCESS : Tone.NEUTRAL));
        }
        return Ui.card(Ui.header(line.boss), rows);
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem item, boolean shiftDown) {
        return tooltip(item.name());
    }

    /** Menu icons without a SkyBlock id expose only lore. Require a unique matching tier. */
    @Override
    public List<TooltipLine> iconLines(List<String> lore, boolean shiftDown) {
        if (lore.isEmpty() || !settings.get(SlayerLevel.TOOLTIP)) return List.of();
        var menu = game.menu().orElse(null);
        if (menu == null || boss(menu) == null) return List.of();
        String name = null;
        for (MenuItem item : menu.items()) {
            if (sameLore(item.lore(), lore)) {
                if (name != null) return List.of();
                name = item.name();
            }
        }
        return name == null ? List.of() : tooltip(name);
    }

    /** The hovered lore still holds the icon glyphs that the menu's own lines have lost. */
    private static boolean sameLore(List<String> menu, List<String> hovered) {
        if (menu.size() != hovered.size()) return false;
        for (int i = 0; i < menu.size(); i++) {
            if (!menu.get(i).equals(hovered.get(i))
                    && !menu.get(i).strip().equals(ICONS.matcher(hovered.get(i)).replaceAll("").strip())) return false;
        }
        return true;
    }

    private List<TooltipLine> tooltip(String name) {
        if (!settings.get(SlayerLevel.TOOLTIP)) return List.of();
        Tier tier = Tier.parse(name);
        if (tier == null || locked.contains(tier) || game.menu().map(this::boss).orElse(null) != tier.line()) {
            return List.of();
        }
        var state = feature.state(tier.line());
        if (state == null || state.toNext() < 0) return List.of();
        long count = SlayerLevels.bossesNeeded(state.toNext(), feature.reward(tier));
        return List.of(new TooltipLine("LVL " + (state.level() + 1) + " in " + SlayerLevel.bossLabel(count),
                tier.equals(best(tier.line())) ? TooltipLine.GREEN : TooltipLine.GRAY));
    }
}
