package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.PartPrice;
import io.github.maltenn.skyblockultimate.api.item.GearFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemNeed;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.CollectionProgress;
import io.github.maltenn.skyblockultimate.features.items.DamageModel.Style;
import io.github.maltenn.skyblockultimate.features.items.DamagePets.Pet;
import io.github.maltenn.skyblockultimate.features.items.MissingUpgrades.Missing;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.ToLongFunction;

/**
 * Everything that raises one player's damage or keeps them alive, whatever part of the game it comes from, on one scale:
 * percent more of it for a million coins. How each part is counted: docs/research/damage-page.md.
 *
 * @param goal what the percents are of
 * @param steps in the order to do them
 * @param poor how many do next to nothing for their price
 */
record DamagePlan(DamageModel model, PlayerGoal goal, List<Step> steps, int poor) {
    enum Source {
        GEAR("Gear"), ATTRIBUTES("Attributes"), POWER("Accessory Power"), PETS("Pets"), ESSENCE("Essence"), SKILLS("Skills");

        final String label;

        Source(String label) {
            this.label = label;
        }
    }

    /** In the order of the page. */
    enum Kind {
        FREE("Free"), PRICED("For coins"), UNPRICED("No price"), TRADE("Costs damage"), PLAY("By playing"), LATER("Needs something first");

        final String label;

        Kind(String label) {
            this.label = label;
        }
    }

    /**
     * @param icon an item id
     * @param name what to get, in a few words
     * @param place what it goes on or where it comes from, in a few words
     * @param percent more than now, by this step alone
     * @param damage what it does to the damage, in percent, where the goal is another one
     * @param stats what it adds, to count several steps together
     * @param coins empty without a price
     * @param parts what to buy and how many
     * @param more what else to know, one line each
     * @param once places that take one step only, such as the ultimate enchantment of a piece
     */
    record Step(String id, Source source, Kind kind, String icon, String name, String place, double percent,
                double damage, Map<String, Double> stats, OptionalDouble coins, Map<String, Long> parts, List<String> more,
                Set<String> once) {
        Step(String id, Source source, Kind kind, String icon, String name, String place, double percent,
             Map<String, Double> stats, OptionalDouble coins, Map<String, Long> parts, List<String> more) {
            this(id, source, kind, icon, name, place, percent, 0, stats, coins, parts, more, Set.of());
        }

        Step {
            stats = Map.copyOf(stats);
            parts = Map.copyOf(parts);
            more = List.copyOf(more);
            once = Set.copyOf(once);
        }

        /** With what it does to the damage. What costs a part of it stands apart: nobody should lose it unasked. */
        Step beside(double change) {
            boolean trade = change < -DEARLY && (kind == Kind.FREE || kind == Kind.PRICED || kind == Kind.UNPRICED);
            return new Step(id, source, trade ? Kind.TRADE : kind, icon, name, place, percent, change, stats,
                    trade && kind == Kind.FREE ? OptionalDouble.of(0) : coins, parts, more, once);
        }

        /** Whether it asks for something nobody has seen yet. */
        boolean unsure() {
            return kind != Kind.LATER && more.stream().anyMatch(line -> line.startsWith(CHECK));
        }

        /** Whether it takes the place of what the player has. */
        boolean swap() {
            return id.startsWith("swap/");
        }

        boolean weapon() {
            return swap() && place.equals(INSTEAD);
        }

        double value() {
            return coins.isPresent() ? percent * 1e6 / Math.max(1, coins.getAsDouble()) : percent;
        }
    }

    /** A perk of an essence shop that raises damage or effective health, everywhere or against one target only. */
    record Perk(String essence, String name, String stat, double each, DamageTarget only) {
    }

    static final List<Perk> PERKS = List.of(new Perk("WITHER", "Forbidden Strength", "strength", 1, null),
            new Perk("WITHER", "Forbidden Intelligence", "intelligence", 2, null),
            new Perk("WITHER", "Forbidden Health", "health", 2, null), new Perk("WITHER", "Forbidden Defense", "defense", 1, null),
            new Perk("UNDEAD", "Health Essence", "health", 25, DamageTarget.CATACOMBS),
            new Perk("UNDEAD", "Defense Essence", "defense", 10, DamageTarget.CATACOMBS),
            new Perk("UNDEAD", "Strength Essence", "strength", 10, DamageTarget.CATACOMBS),
            new Perk("UNDEAD", "Critical Essence", "crit_damage", 10, DamageTarget.CATACOMBS),
            new Perk("UNDEAD", "Intelligence Essence", "intelligence", 15, DamageTarget.CATACOMBS),
            new Perk("SPIDER", "Bane", "any", 3, DamageTarget.SPIDERS));

    private static final String CHECK = "Check ";
    private static final String INSTEAD = "Instead of your weapon";
    /** Below this nobody notices it, even for nothing. */
    private static final double LEAST = .05;
    /** Losing more damage than this, in percent, is a decision. */
    private static final double DEARLY = .5;
    /** Another weapon or set has to bring more than the sums can be off. */
    private static final double SWAP = 2;

    private static final DamageModel NOBODY = new DamageModel(Style.MELEE, Map.of(), 0, 0, DamageModel.Trait.PLAIN);
    static final DamagePlan NONE = new DamagePlan(NOBODY, NOBODY, List.of(), 0);

    /**
     * @param mining the player's Mining level for reforge stones, empty when unknown
     * @param slayer the level of a slayer by the item list's name for its boss, below 0 when unknown
     */
    static DamagePlan of(DamageInput player, Prices prices, ItemUpgrades upgrades, OptionalLong mining,
                         ToLongFunction<String> slayer) {
        var model = player.model();
        return new Builder(player, prices, upgrades, mining, slayer, model, model).build();
    }

    /** The same for staying alive. Empty until the stats menu said how much Health the player has. */
    static Optional<DamagePlan> alive(DamageInput player, Prices prices, ItemUpgrades upgrades, OptionalLong mining,
                                      ToLongFunction<String> slayer) {
        return player.life().map(life -> new Builder(player, prices, upgrades, mining, slayer, player.model(), life).build());
    }

    /** What several steps do together. Exact: what adds up is added up first, and a full stat stays full. */
    double together(List<Step> steps) {
        var all = new HashMap<String, Double>();
        for (Step step : steps) step.stats().forEach((stat, amount) -> all.merge(stat, amount, Double::sum));
        return goal.gain(all);
    }

    boolean alive() {
        return goal != model;
    }

    /** The first steps that cost coins and that these pay for, in order. Other gear is left out: it changes the rest. */
    List<Step> affordable(double coins) {
        var out = new ArrayList<Step>();
        double left = coins;
        var taken = new HashSet<String>();
        for (Step step : steps) {
            if (step.kind() != Kind.PRICED || step.swap() || step.unsure() || !java.util.Collections.disjoint(taken, step.once())) continue;
            left -= step.coins().orElse(0);
            if (left < 0) break;
            taken.addAll(step.once());
            out.add(step);
        }
        return out;
    }

    private static final class Builder {
        private final DamageInput player;
        private final Prices prices;
        private final ItemUpgrades upgrades;
        private final OptionalLong mining;
        private final ToLongFunction<String> slayer;
        private final DamageModel model;
        private final PlayerGoal goal;
        private final boolean alive;
        private final boolean market;
        private final List<Step> steps = new ArrayList<>();
        private int poor;
        private int done;
        private int kuudra;

        Builder(DamageInput player, Prices prices, ItemUpgrades upgrades, OptionalLong mining, ToLongFunction<String> slayer,
                DamageModel model, PlayerGoal goal) {
            this.player = player;
            this.prices = prices;
            this.upgrades = upgrades;
            this.mining = mining;
            this.slayer = slayer;
            this.model = model;
            this.goal = goal;
            alive = goal != model;
            market = prices.valuation() == Valuation.MARKET;
        }

        DamagePlan build() {
            if (player.weapon() == null) return new DamagePlan(model, goal, List.of(), 0);
            gear();
            // What a set does for its wearer is mostly its bonus, which nobody can count here.
            if (!alive) swaps();
            attributes();
            accessories();
            pets();
            essence();
            skills();
            if (alive) steps.replaceAll(step -> step.beside(model.gain(step.stats())));
            steps.sort(Comparator.comparing(Step::kind).thenComparingDouble(step -> -step.value()).thenComparing(Step::id));
            return new DamagePlan(model, goal, List.copyOf(steps), poor);
        }

        private void add(Source source, String id, String icon, String name, String place, Map<String, Double> stats,
                         OptionalDouble coins, Map<String, Long> parts, List<String> more, boolean later) {
            add(source, id, icon, name, place, stats, coins, parts, more, later, Set.of());
        }

        /** Free, for coins, or without a price, and nothing that does too little. */
        private void add(Source source, String id, String icon, String name, String place, Map<String, Double> stats,
                         OptionalDouble coins, Map<String, Long> parts, List<String> more, boolean later, Set<String> once) {
            double percent = goal.gain(stats);
            if (percent < LEAST) return;
            OptionalDouble price = market ? coins : OptionalDouble.empty();
            Kind kind = later ? Kind.LATER : coins.isPresent() && coins.getAsDouble() == 0 ? Kind.FREE
                    : price.isPresent() ? Kind.PRICED : Kind.UNPRICED;
            var step = new Step(id, source, kind, icon, name, place, percent, 0, stats, kind == Kind.FREE ? OptionalDouble.empty() : price,
                    parts, more, once);
            if (kind != Kind.FREE && price.isPresent() && step.value() < MissingUpgrades.POOR) {
                poor++;
                return;
            }
            steps.add(step);
        }

        /** One step on one piece. */
        private record Upgrade(SkyblockItem piece, String name, Map<String, Double> stats, OptionalDouble coins,
                               Map<String, Long> parts, List<String> more, String once) {
            /** The same for pieces that take the same step at the same price for the same gain. */
            String key(double percent) {
                return name + "/" + (coins.isPresent() ? Math.round(coins.getAsDouble()) : "") + "/" + Math.round(percent * 5);
            }
        }

        private void gear() {
            int catacombs = player.catacombs();
            var frame = new UpgradeWorth.Frame(goal, player.target().shares(), player.target() == DamageTarget.CATACOMBS, catacombs);
            var found = new java.util.LinkedHashMap<String, List<Upgrade>>();
            for (SkyblockItem piece : player.gear()) {
                String type = MissingUpgrades.type(piece);
                if (type.isEmpty()) continue;
                var worth = UpgradeWorth.of(piece, type, frame);
                if (!worth.known()) continue;
                var upgrades = new ArrayList<Upgrade>();
                var roll = alive ? Optional.<Upgrade>empty() : roll(piece, worth);
                roll.ifPresent(upgrades::add);
                if (alive) sturdier(piece, worth, upgrades);
                table(piece, worth);
                // Nobody invests in what is replaced within the hour.
                if (piece.rarity().orElse(Rarity.COMMON).compareTo(Rarity.RARE) >= 0) bought(piece, type, worth, roll, upgrades);
                for (var upgrade : upgrades) {
                    double percent = goal.gain(upgrade.stats());
                    if (percent < .005) continue;
                    found.computeIfAbsent(upgrade.key(percent), key -> new ArrayList<>()).add(upgrade);
                }
            }
            found.values().forEach(this::add);
        }

        private void bought(SkyblockItem piece, String type, UpgradeWorth worth, Optional<Upgrade> roll, List<Upgrade> out) {
            var missing = new ArrayList<>(MissingUpgrades.unsorted(piece, type, prices, upgrades, mining, worth));
            missing.addAll(EnchantSteps.of(piece, type, prices, worth).steps());
            var ultimates = EnchantSteps.ultimates(piece, type, prices, worth);
            missing.addAll(ultimates);
            for (Missing step : missing) {
                if (step.kind() == MissingUpgrades.Kind.FEE || step.gain().isEmpty()) continue;
                // That one is for the job of the piece.
                if (alive && step.label().endsWith(" reforge")) continue;
                var stats = new HashMap<>(step.gain().get().stats());
                // A stone has to beat the roll for 500 coins, not a piece without a reforge.
                if (step.label().endsWith(" reforge") && roll.isPresent()) {
                    roll.get().stats().forEach((stat, amount) -> stats.merge(stat, -amount, Double::sum));
                }
                var more = new ArrayList<String>();
                if (!step.how().isEmpty()) more.add("With " + step.how());
                boolean ultimate = ultimates.contains(step);
                if (ultimate && ultimates.size() > 1) more.add("Only one ultimate enchantment fits on it");
                out.add(new Upgrade(piece, step.label(), stats, step.coins(), step.parts(), more, ultimate ? "ultimate/" : ""));
            }
        }

        private static Set<String> once(List<Upgrade> same) {
            var out = new HashSet<String>();
            for (var one : same) if (!one.once().isEmpty()) out.add(one.once() + one.piece().id());
            return out;
        }

        /** One line for the same step on several pieces. */
        private void add(List<Upgrade> same) {
            var first = same.getFirst();
            if (same.size() == 1) {
                add(Source.GEAR, "gear/" + first.piece().id() + "/" + first.name(), first.piece().iconId(), first.name(),
                        first.piece().name(), first.stats(), first.coins(), first.parts(), first.more(), false, once(same));
                return;
            }
            var stats = new HashMap<String, Double>();
            var parts = new HashMap<String, Long>();
            var more = new ArrayList<>(first.more());
            for (var one : same) {
                one.stats().forEach((stat, amount) -> stats.merge(stat, amount, Double::sum));
                one.parts().forEach((part, count) -> parts.merge(part, count, Long::sum));
                more.add(one.piece().name());
            }
            if (market && first.coins().isPresent()) more.add(Format.coins(first.coins().getAsDouble()) + " each");
            add(Source.GEAR, "gear/all/" + first.name() + "/" + String.join(",", same.stream().map(one -> one.piece().id()).toList()), first.piece().iconId(), first.name(), "On " + same.size() + " pieces", stats,
                    first.coins().isPresent() ? OptionalDouble.of(first.coins().getAsDouble() * same.size()) : first.coins(), parts, more, false, once(same));
        }

        /** What the Enchantment Table still gives, together: it costs experience only. */
        private void table(SkyblockItem piece, UpgradeWorth worth) {
            var found = EnchantSteps.fromTable(piece, MissingUpgrades.type(piece), worth);
            if (found.isEmpty()) return;
            var stats = new HashMap<String, Double>();
            found.values().forEach(gain -> gain.stats().forEach((stat, amount) -> stats.merge(stat, amount, Double::sum)));
            // The ones that matter, for a player who enchants by hand.
            String names = String.join(", ", found.entrySet().stream().sorted(Comparator.comparingDouble(one -> -one.getValue().percent()))
                    .limit(8).map(Map.Entry::getKey).toList());
            add(Source.GEAR, "table/" + piece.id(), piece.iconId(), "Enchantment Table", piece.name(), stats,
                    OptionalDouble.of(0), Map.of(), List.of(names, "Costs experience, no coins"), false);
        }

        /** The best roll at the Blacksmith for a piece without a reforge. */
        private Optional<Upgrade> roll(SkyblockItem piece, UpgradeWorth worth) {
            if (!MissingUpgrades.reforges(piece)) return Optional.empty();
            return ReforgeJobs.row(piece, worth.job()).flatMap(row -> row.rolls().stream()
                    .map(pick -> Map.entry(pick.reforge(), worth.reforge(Optional.empty(), pick.reforge(), 0)))
                    .max(Comparator.comparingDouble(pick -> pick.getValue().percent()))
                    .filter(best -> best.getValue().useful()).map(best -> new Upgrade(piece, best.getKey().name() + " reforge",
                            best.getValue().stats(), OptionalDouble.of(ReforgeTable.ROLL_COST), Map.of(),
                            List.of(ONE_ROLL), "")));
        }

        private static final String ONE_ROLL = "Roll it at the Blacksmith. The price is one roll";

        /**
         * The reforges that keep the player alive, whatever the piece is for: the best roll, and of the stones that beat
         * it the best for the coins and the best of all.
         */
        private void sturdier(SkyblockItem piece, UpgradeWorth worth, List<Upgrade> out) {
            if (WEAPON.contains(MissingUpgrades.type(piece))) return;
            var now = ReforgeAdvice.current(piece);
            // Nobody knows what another one would take away.
            if (now.isEmpty() && !MissingUpgrades.reforges(piece)) return;
            var scale = new ReforgeAdvice.Scale(piece, "health", prices, mining, ReforgeJobs.cata(piece));
            boolean stones = piece.rarity().orElse(Rarity.COMMON).compareTo(Rarity.EPIC) >= 0;
            Upgrade roll = null;
            Upgrade cheap = null;
            Upgrade best = null;
            for (var reforge : ReforgeTable.valid(piece)) {
                if (now.filter(reforge::equals).isPresent()) continue;
                boolean stone = reforge.stone().isPresent();
                var option = scale.option(reforge);
                if (!option.allowed() || stone && !stones || market && option.cost().isEmpty()) continue;
                var gain = worth.reforge(now, reforge, 0);
                if (!gain.useful()) continue;
                var more = new ArrayList<String>();
                if (!stone) more.add(ONE_ROLL);
                ReforgeJobs.bonus(reforge).filter(bonus -> bonus.stat().isEmpty()).ifPresent(bonus -> more.add("Also: " + bonus.text()));
                now.ifPresent(old -> more.add("Replaces " + old.name() + ReforgeJobs.bonus(old).filter(bonus -> bonus.stat().isEmpty())
                        .map(bonus -> ", " + bonus.text()).orElse("")));
                var id = reforge.stone().flatMap(prices::idForName);
                var next = new Upgrade(piece, reforge.name() + " reforge", gain.stats(), option.cost(),
                        id.map(part -> Map.of(part, 1L)).orElse(Map.of()), more, "reforge/");
                if (!stone) {
                    if (roll == null || goal.gain(next.stats()) > goal.gain(roll.stats())) roll = next;
                    continue;
                }
                if (best == null || goal.gain(next.stats()) > goal.gain(best.stats())) best = next;
                if (cheap == null || forCoins(next) > forCoins(cheap)) cheap = next;
            }
            if (roll != null) out.add(roll);
            double least = roll == null ? 0 : goal.gain(roll.stats());
            if (cheap != null && cheap != best && goal.gain(cheap.stats()) > least) out.add(cheap);
            if (best != null && goal.gain(best.stats()) > least) out.add(best);
        }

        private double forCoins(Upgrade upgrade) {
            return goal.gain(upgrade.stats()) / (market ? Math.max(1, upgrade.coins().orElse(1)) : 1);
        }

        // Other gear

        private void swaps() {
            if (upgrades == null) return;
            done = cleared("DUNGEON_TIER");
            kuudra = cleared("KUUDRA_COMPLETION");
            var worn = new HashMap<String, SkyblockItem>();
            for (var piece : player.armor()) worn.put(kind(MissingUpgrades.type(piece)), piece);
            for (var piece : player.equipment().orElse(List.of())) worn.put(kind(MissingUpgrades.type(piece)), piece);
            Set<String> owned = new HashSet<>();
            for (var piece : player.gear()) owned.add(DamageGear.plain(piece.id()));
            var found = new HashMap<String, List<Step>>();
            for (var candidate : DamageGear.all()) {
                if (!candidate.fits(player.style(), player.target())) continue;
                var pieces = new ArrayList<GearFacts>();
                for (String id : candidate.pieces()) if (!owned.contains(id)) upgrades.gear(id).ifPresent(pieces::add);
                if (pieces.isEmpty()) continue;
                boolean weapon = player.style() != Style.ABILITY && WEAPON.contains(pieces.getFirst().category());
                if (!weapon && pieces.getFirst().category().equals("BOW")) continue;
                String slot = weapon ? "weapon" : candidate.set() ? "armor" : kind(pieces.getFirst().category());
                // Without the equipment nobody knows whether a slot is empty.
                if (!weapon && !candidate.set() && player.equipment().isEmpty()) continue;
                swap(candidate, pieces, weapon, worn).ifPresent(step -> found.computeIfAbsent(slot, s -> new ArrayList<>()).add(step));
            }
            found.values().forEach(this::ladder);
        }

        private static final Set<String> WEAPON = Set.of("SWORD", "LONGSWORD", "BOW", "GAUNTLET");

        private static String kind(String category) {
            return category.equals("GLOVES") ? "BRACELET" : category;
        }

        private Optional<Step> swap(DamageGear.Candidate candidate, List<GearFacts> pieces, boolean weapon,
                                              Map<String, SkyblockItem> worn) {
            var more = new HashMap<String, Double>();
            double coins = 0;
            boolean priced = true;
            var parts = new HashMap<String, Long>();
            var needs = new ArrayList<String>();
            boolean later = false;
            int have = 0;
            for (GearFacts piece : pieces) {
                piece.stats().forEach((stat, amount) -> more.merge(stat, amount, Double::sum));
                SkyblockItem old = weapon ? player.weapon() : worn.get(kind(piece.category()));
                // The books, gems and stars of the old piece go on the new one: only what the two have of their own differs.
                if (old != null) plain(old).forEach((stat, amount) -> more.merge(stat, -amount, Double::sum));
                if (player.home().contains(piece.id())) {
                    have++;
                } else {
                    var price = PartPrice.of(piece.id(), prices).coins();
                    priced &= price.isPresent();
                    coins += price.orElse(0);
                    parts.put(piece.id(), 1L);
                }
                var asks = new ArrayList<>(piece.needs());
                if (player.target() == DamageTarget.CATACOMBS) upgrades.catacombsLevel(piece.id())
                        .ifPresent(level -> asks.add(new ItemNeed("DUNGEON_SKILL", "catacombs", level)));
                for (var need : asks) {
                    var said = need(need);
                    if (said == null) continue;
                    if (!needs.contains(said.text())) needs.add(said.text());
                    later |= said.missing();
                }
            }
            double percent = weapon ? weapon(pieces.getFirst(), more) : model.gain(more);
            // Nobody can buy it: a boss drop that is bound to its player, or nothing on the market today.
            if (percent < SWAP || market && !priced) return Optional.empty();
            var says = new ArrayList<>(needs);
            boolean all = have == pieces.size();
            if (have > 0) says.add(all ? "You have it already" : "You have " + have + " of them already");
            says.add(weapon ? "Counted with the same upgrades as yours, which cost extra" : "Counted with the same upgrades as yours. Set bonuses are left out");
            String name = pieces.getFirst().name();
            if (candidate.set()) name = pieces.size() == 4 ? set(name) + " set" : pieces.size() + " pieces of " + set(name);
            return Optional.of(new Step("swap/" + candidate.item(), Source.GEAR,
                    later ? Kind.LATER : all ? Kind.FREE : market ? Kind.PRICED : Kind.UNPRICED, pieces.getFirst().id(), name,
                    needs.isEmpty() ? all && !weapon ? "You have it already" : weapon ? INSTEAD : !candidate.set() && !worn.containsKey(kind(pieces.getFirst().category()))
                            ? "You wear none" : "Instead of yours" : String.join(", ", needs), percent, more,
                    market && !all ? OptionalDouble.of(coins) : OptionalDouble.empty(), parts, says));
        }

        private double weapon(GearFacts next, Map<String, Double> more) {
            var other = model.wielding(DamageModel.Trait.of(next.id(), next.category().equals("BOW")));
            double times = DamageGear.times(next.id(), player.target()) / DamageGear.times(player.weapon().id(), player.target());
            return ((1 + model.gain(more, other) / 100) * times - 1) * 100;
        }

        /** What an item has without any upgrade, from the item list, else from what its own lines leave over. */
        private Map<String, Double> plain(SkyblockItem item) {
            var known = upgrades.gear(DamageGear.plain(item.id()));
            if (known.isPresent()) return known.get().stats();
            var own = new HashMap<String, Double>();
            ReforgeJobs.own(item).forEach((name, amount) -> own.put(DamageStats.key(name), amount));
            return own;
        }

        private static String set(String piece) {
            return piece.replaceAll(" (Helmet|Chestplate|Leggings|Boots)$", "");
        }

        /** Of all that could replace a piece the best for the coins, and each better one that also costs more. At most three. */
        private void ladder(List<Step> choices) {
            ladder(choices, false);
            // Those would hide what the player can use for sure.
            ladder(choices, true);
        }

        private void ladder(List<Step> choices, boolean unsure) {
            // Nobody buys less than what lies in the wardrobe.
            double home = choices.stream().filter(step -> step.kind() == Kind.FREE && !step.unsure()).mapToDouble(Step::percent).max().orElse(0);
            for (Kind kind : List.of(Kind.FREE, Kind.PRICED, Kind.UNPRICED, Kind.LATER)) {
                if (unsure && kind == Kind.LATER) continue;
                var rest = new ArrayList<>(choices.stream().filter(step -> step.kind() == kind && step.unsure() == unsure)
                        .sorted(Comparator.comparingDouble(step -> -step.value())).toList());
                double best = kind == Kind.FREE ? 0 : home;
                int shown = 0;
                for (Step step : rest) {
                    if (step.percent() <= best || shown == (kind == Kind.LATER || unsure ? 2 : 3)) continue;
                    if (step.coins().isPresent() && step.value() < MissingUpgrades.POOR) {
                        poor++;
                        continue;
                    }
                    best = step.percent();
                    shown++;
                    steps.add(step);
                }
            }
        }

        /** The list writes the same words in either case. */
        private static String what(ItemNeed need) {
            return need.what().toLowerCase(Locale.ROOT);
        }

        private record Need(String text, boolean missing) {
            /** What nobody has seen is never called missing. */
            static Need of(String what, long have, int level) {
                return have >= level ? null : have < 0 ? new Need(CHECK + what + " " + level, false) : new Need("Needs " + what + " " + level, true);
            }
        }

        /** Floors from 101 to 107 and in Master Mode from 111 to 117, Kuudra tiers from 200 on, to compare what somebody cleared. */
        private static int place(ItemNeed need) {
            return need.type().equals("DUNGEON_TIER") ? (what(need).startsWith("master") ? 110 : 100) + need.level()
                    : 200 + Math.max(0, List.of("none", "hot", "burning", "fiery", "infernal").indexOf(what(need)));
        }

        private static String done(ItemNeed need) {
            return need.type().equals("DUNGEON_TIER") ? (what(need).startsWith("master") ? "M" : "F") + need.level() + " is done"
                    : (what(need).equals("none") ? "Basic" : word(what(need))) + " Kuudra is done";
        }

        /** The gear a player wears proves what they cleared. */
        private int cleared(String kind) {
            int most = 0;
            for (var piece : player.gear()) {
                for (var need : upgrades.gear(DamageGear.plain(piece.id())).map(GearFacts::needs).orElse(List.of())) {
                    if (need.type().equals(kind)) most = Math.max(most, place(need));
                }
            }
            return most;
        }

        private Need need(ItemNeed need) {
            return switch (need.type()) {
                case "SKILL" -> Need.of(word(what(need)), player.skills().getOrDefault(what(need), -1L), need.level());
                case "SLAYER" -> Need.of(word(what(need)) + " Slayer", slayer.applyAsLong(what(need)), need.level());
                case "DUNGEON_SKILL" -> Need.of("Catacombs", player.catacombs() > 0 ? player.catacombs() : -1, need.level());
                case "DUNGEON_TIER", "KUUDRA_COMPLETION" -> {
                    int place = place(need);
                    yield place / 100 == done / 100 && place <= done || place / 100 == kuudra / 100 && place <= kuudra ? null
                            : new Need(CHECK + "that " + done(need), false);
                }
                default -> null;
            };
        }

        private static String word(String id) {
            return id.isEmpty() ? "" : id.substring(0, 1).toUpperCase(Locale.ROOT) + id.substring(1);
        }

        // Attributes

        private void attributes() {
            if (player.attributes().isEmpty()) return;
            var seen = player.attributes().get();
            var now = player.levels();
            for (var one : DamageAttributes.all()) {
                var level = seen.byShard().get(one.shard());
                if (level == null && !seen.complete()) continue;
                int have = level == null ? 0 : level.level();
                String icon = one.shard();
                if (level != null && !level.enabled() && have > 0) {
                    add(Source.ATTRIBUTES, "attribute/" + one.shard(), icon, "Turn on " + one.name(), "Attribute",
                            attribute(now, one.shard(), have), OptionalDouble.of(0), Map.of(),
                            List.of("You have it at level " + have + ", but it is off", "Right-click it in the Attribute Menu"), false);
                    continue;
                }
                if (have >= DamageAttributes.MOST) continue;
                var each = PartPrice.of(one.shard(), prices).coins();
                long hunting = player.skills().getOrDefault("hunting", -1L);
                var more = new ArrayList<String>();
                var hunter = Need.of("Hunting", hunting, one.hunting());
                if (hunter != null) more.add(hunter.text());
                if (one.group().equals("echo")) more.add("Makes your other attributes stronger");
                // As many levels at once as anybody notices: ten lines of next to nothing help nobody.
                int to = have + 1;
                long shards = have > 0 && level.need() > 0 ? level.need() : one.shards(have, to);
                while (to < DamageAttributes.MOST && goal.gain(attribute(now, one.shard(), to)) < NOTICED) {
                    shards += one.shards(to, to + 1);
                    to++;
                }
                if (to < DamageAttributes.MOST) {
                    long all = shards + one.shards(to, DamageAttributes.MOST);
                    more.add("To level " + DamageAttributes.MOST + ": " + all + " shards"
                            + (market && each.isPresent() ? ", " + Format.coins(each.getAsDouble() * all) : "") + ", +"
                            + UpgradeWorth.percent(goal.gain(attribute(now, one.shard(), DamageAttributes.MOST))) + "%");
                }
                add(Source.ATTRIBUTES, "attribute/" + one.shard(), icon, one.name() + " " + Format.roman(to), "Attribute, "
                        + (have == 0 ? "you have none" : "you have " + Format.roman(have)), attribute(now, one.shard(), to),
                        each.isPresent() ? OptionalDouble.of(each.getAsDouble() * shards) : each, Map.of(one.shard(), shards), more,
                        hunter != null && hunter.missing());
            }
        }

        private static final double NOTICED = .5;

        private Map<String, Double> attribute(Map<String, Integer> now, String shard, int level) {
            var next = new HashMap<>(now);
            next.put(shard, level);
            return DamageAttributes.change(now, next, player.style(), player.target(), model.stats());
        }

        // Accessory Power, powers and tuning

        private void accessories() {
            var bag = player.accessories();
            var chosen = bag.chosen();
            if (bag.power() > 0 && chosen.isPresent()) climbs(bag);
            if (chosen.isPresent()) powers(bag, DamageInput.stats(chosen.get()));
            tuning();
        }

        /** One accessory is next to nothing, so they come in bundles, each after the one before it. */
        private void climbs(DamageInput.Accessories bag) {
            long reached = bag.power();
            int at = 0;
            for (int bundle = 0; bundle < CLIMBS.length && at < bag.climbs().size(); bundle++) {
                long next = reached;
                double coins = 0;
                int slots = 0;
                int from = at;
                var before = power(reached);
                var names = new ArrayList<String>();
                var more = new HashMap<String, Double>();
                double percent = 0;
                while (at < bag.climbs().size() && percent < CLIMBS[bundle]) {
                    var climb = bag.climbs().get(at++);
                    if (market && climb.coins().isEmpty()) continue;
                    next += climb.gain();
                    coins += climb.coins().orElse(0);
                    if (climb.slot()) slots++;
                    names.add(climb.name());
                    more = new HashMap<>(power(next));
                    for (var stat : before.entrySet()) more.merge(stat.getKey(), -stat.getValue(), Double::sum);
                    percent = goal.gain(more);
                }
                if (names.isEmpty()) return;
                var says = new ArrayList<String>();
                if (bundle > 0) says.add("Counted from " + reached + " Accessory Power on, after the one before");
                says.add(String.join(", ", names.subList(0, Math.min(6, names.size()))) + (names.size() > 6 ? " and " + (names.size() - 6) + " more" : ""));
                if (slots > 0) says.add("Takes " + slots + (slots == 1 ? " free bag slot" : " free bag slots"));
                says.add("/sbu ap has every one of them");
                add(Source.POWER, "power/climb" + bundle, bag.climbs().get(from).icon(), "+" + (next - reached) + " Accessory Power",
                        names.size() == 1 ? names.getFirst() : names.size() + " accessories", more, OptionalDouble.of(Math.max(1, coins)), Map.of(), says, false);
                reached = next;
            }
        }

        /** How much more damage each bundle brings, in percent. */
        private static final double[] CLIMBS = {1, 3, 8};

        /** What more Accessory Power changes: the stats of the power, and a Tuning Point for every ten. */
        private Map<String, Double> power(long next) {
            var bag = player.accessories();
            var more = new HashMap<String, Double>();
            double ratio = PowerStoneMath.multiplier(next) / PowerStoneMath.multiplier(bag.power()) - 1;
            bag.chosen().ifPresent(power -> power.stats().values().forEach(stat ->
                    more.merge(DamageStats.key(stat.name()), stat.amount() * ratio, Double::sum)));
            int points = (int) (next / 10 - bag.power() / 10);
            if (points > 0) DamageInput.tuned(spend(goal.with(more), points)).forEach((stat, amount) -> more.merge(stat, amount, Double::sum));
            return more;
        }

        private void powers(DamageInput.Accessories bag, Map<String, Double> now) {
            Step free = null;
            Step bought = null;
            Step later = null;
            for (var entry : bag.book().powers.entrySet()) {
                if (entry.getKey().equals(PowerStoneReading.key(bag.selected()))) continue;
                var power = bag.scaled(entry.getValue().power().name());
                if (power.isEmpty()) continue;
                var more = DamageInput.stats(power.get());
                now.forEach((stat, amount) -> more.merge(stat, -amount, Double::sum));
                double percent = goal.gain(more);
                if (percent < LEAST) continue;
                var guide = bag.book().guide.get(entry.getKey());
                if (power.get().selectable() && !power.get().locked()) {
                    if (free == null || percent > free.percent()) {
                        free = step(power.get().name(), percent, more, Kind.FREE, OptionalDouble.empty(), Map.of(),
                                List.of("Choose it in your Accessory Bag"));
                    }
                } else if (guide != null && !guide.learned() && guide.stone().isPresent()) {
                    var id = prices.idForName(guide.stone().get());
                    var each = id.map(stone -> PartPrice.of(stone, prices).coins()).orElse(OptionalDouble.empty());
                    if (market && each.isEmpty()) continue;
                    double coins = each.orElse(0) * STONES;
                    var says = new ArrayList<String>(List.of("Learn it with " + STONES + " " + guide.stone().get() + " at Maxwell"));
                    // The menu writes the level in Roman numerals.
                    var fighter = guide.combat().map(level -> Need.of("Combat", player.skills().getOrDefault("combat", -1L),
                            level.matches("\\d+") ? Integer.parseInt(level) : CollectionProgress.number(level))).orElse(null);
                    if (fighter != null) says.add(fighter.text());
                    boolean locked = fighter != null && fighter.missing();
                    var step = step(power.get().name(), percent, more, locked ? Kind.LATER : market ? Kind.PRICED : Kind.UNPRICED,
                            market ? OptionalDouble.of(coins) : OptionalDouble.empty(),
                            id.map(stone -> Map.of(stone, (long) STONES)).orElse(Map.of()), says);
                    if (locked) later = later == null || step.value() > later.value() ? step : later;
                    else if (bought == null || step.value() > bought.value()) bought = step;
                }
            }
            if (free != null) steps.add(free);
            // Not when a power they know does as much.
            double known = free == null ? 0 : free.percent();
            if (bought != null && bought.percent() > known) steps.add(bought);
            if (later != null && later.percent() > Math.max(known, bought == null ? 0 : bought.percent())) steps.add(later);
        }

        private static final int STONES = 9;

        private static Step step(String name, double percent, Map<String, Double> stats, Kind kind,
                                 OptionalDouble coins, Map<String, Long> parts, List<String> more) {
            return new Step("power/" + name, Source.POWER, kind, "minecraft:gold_ingot", name + " power", "For your accessories",
                    percent, stats, coins, parts, more);
        }

        /** The best use of the Tuning Points, against how they lie now. */
        private void tuning() {
            int points = (int) Math.min(400, player.points());
            int used = player.tuning().values().stream().mapToInt(Integer::intValue).sum();
            if (points <= 0 || used > points) return;
            var without = new HashMap<String, Double>();
            DamageInput.tuned(player.tuning()).forEach((stat, amount) -> without.put(stat, -amount));
            var best = spend(goal.with(without), points);
            var more = new HashMap<>(DamageInput.tuned(best));
            without.forEach((stat, amount) -> more.merge(stat, amount, Double::sum));
            double percent = goal.gain(more);
            // Moving points for less than this is not worth the visit.
            if (percent < .5) return;
            var says = new ArrayList<String>();
            best.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).forEach(part ->
                    says.add(part.getValue() + " into " + name(part.getKey())));
            if (used < points) says.add((points - used) + " of your points are free");
            add(Source.POWER, "power/tuning", "minecraft:comparator", "Move your Tuning Points", points + " points", more,
                    OptionalDouble.of(0), Map.of(), says, false);
        }

        private static String name(String stat) {
            return java.util.Arrays.stream(stat.split("_")).map(Builder::word).collect(java.util.stream.Collectors.joining(" "));
        }

        /** Point by point into what gives most: each factor of the outcome grows in a straight line up to its cap. */
        private Map<String, Integer> spend(PlayerGoal from, int points) {
            var spent = new HashMap<String, Integer>();
            var given = new HashMap<String, Double>();
            for (int i = 0; i < points; i++) {
                String best = null;
                double most = 0;
                for (String stat : from.tunes()) {
                    double had = given.getOrDefault(stat, 0.0);
                    given.put(stat, had + DamageInput.TUNES.get(stat));
                    double outcome = from.outcome(given);
                    given.put(stat, had);
                    if (outcome > most) {
                        most = outcome;
                        best = stat;
                    }
                }
                given.merge(best, DamageInput.TUNES.get(best), Double::sum);
                spent.merge(best, 1, Integer::sum);
            }
            return spent;
        }

        // Pets

        /** What another pet changes, the one that is out gone. */
        private Map<String, Double> pet(DamagePets.Pet next) {
            var more = new HashMap<>(DamagePets.gives(next, player));
            player.pets().out().ifPresent(out -> DamagePets.gives(out, player).forEach((stat, amount) -> more.merge(stat, -amount, Double::sum)));
            return more;
        }

        private void pets() {
            // Without the pet that is out nobody knows what goes away.
            if (player.pets().out().isEmpty()) return;
            var out = player.pets().out().get();
            if (!out.type().isEmpty()) {
                for (var choice : items(out)) {
                    var more = new ArrayList<String>();
                    if (out.item().equals(Pet.UNKNOWN)) more.add("Check your pet item in /pets. It is unknown");
                    else if (!out.item().isEmpty()) more.add("Replaces " + DamagePetItem.name(out.item(), prices));
                    if (player.oldItemUnknown()) more.add("Pet item unknown in saved stats");
                    if (choice.item().effect().equals("attack_speed")) more.add("Estimate. Hits land on whole ticks");
                    if (choice.item().effect().equals("tier") || out.item().equals(DamagePetItem.BOOST)) {
                        more.add("New rarity: " + word(choice.next().effective().name().toLowerCase(Locale.ROOT)));
                        String open = DamagePets.open(choice.next(), alive);
                        if (!open.isEmpty()) more.add("Not counted: " + open);
                    }
                    String id = choice.item().id();
                    add(Source.PETS, "item/" + id, id, choice.item().name(), "Pet item for " + out.name(),
                            pet(choice.next()), choice.coins(), choice.free() ? Map.of() : Map.of(id, 1L), more, false, Set.of("pet item"));
                }
            }
            var mine = player.pets().owned().stream().filter(pet -> !pet.equals(out))
                    .max(Comparator.comparingDouble(pet -> goal.gain(pet(pet))));
            double best = 0;
            if (mine.isPresent() && goal.gain(pet(mine.get())) >= SWAP) {
                var pet = mine.get();
                best = goal.gain(pet(pet));
                steps.add(new Step("swap/pet/" + pet.key(), Source.PETS, Kind.FREE, pet.key(), "Take out your " + pet.name(),
                        "Level " + pet.level() + (out.type().isEmpty() ? "" : ", instead of your " + out.name()), best, pet(pet),
                        OptionalDouble.empty(), Map.of(), notCounted(pet, out)));
            }
            var raise = new ArrayList<>(player.pets().owned());
            if (DamagePets.known(out) && raise.stream().noneMatch(pet -> pet.key().equals(out.key()))) raise.add(out);
            // Only the one that ends up the best is worth the XP.
            raise.stream().filter(pet -> pet.level() < pet.cap()).max(Comparator.comparingDouble(pet -> goal.gain(pet(pet.top()))))
                    .ifPresent(pet -> level(pet, goal.gain(pet(pet.top()))));
            var found = new ArrayList<Step>();
            var marketPets = new HashMap<String, Pet>();
            for (var pet : DamagePets.all()) {
                boolean owned = pet.key().equals(out.key())
                        || player.pets().owned().stream().anyMatch(have -> have.type().equals(pet.type()) && have.tier().compareTo(pet.tier()) >= 0);
                double percent = goal.gain(pet(pet));
                if (owned || percent < best + SWAP) continue;
                var more = new ArrayList<String>();
                if (pet.type().equals("GOLDEN_DRAGON")) more.add(player.bank() > 0 ? "Counted with the " + Format.coins(player.bank()) + " in your bank"
                        : "The coins in your bank would add more");
                marketPets.put(pet.key(), pet);
                String name = word(pet.tier().name().toLowerCase(Locale.ROOT)) + " " + pet.name();
                var grown = positive(prices.lowestBin(pet.key() + "+" + pet.cap()));
                if (!market || grown.isPresent()) {
                    found.add(new Step("swap/pet/" + pet.key(), Source.PETS, market ? Kind.PRICED : Kind.UNPRICED, pet.key(), name,
                            "Pet, level " + pet.cap(), percent, pet(pet), market ? grown : OptionalDouble.empty(), Map.of(), more));
                }
                // Often a tenth of the price, for whoever has the time.
                var young = positive(prices.lowestBin(pet.key()));
                if (!market || young.isEmpty() || grown.isPresent() && grown.getAsDouble() <= young.getAsDouble()) continue;
                more.add(0, "At level " + pet.cap() + ", after " + Format.coins(pet.xp()) + " pet XP");
                found.add(new Step("swap/pet/" + pet.key() + "/young", Source.PETS, Kind.LATER, pet.key(), name,
                        "Pet, level it yourself", percent, pet(pet), young, Map.of(), more));
            }
            // Only compare items for the handful of market pets that made the list.
            int first = steps.size();
            ladder(found);
            for (int i = first; i < steps.size(); i++) {
                var step = steps.get(i);
                var more = new ArrayList<>(step.more());
                more.addAll(notCounted(marketPets.get(step.icon()), out));
                steps.set(i, new Step(step.id(), step.source(), step.kind(), step.icon(), step.name(), step.place(),
                        step.percent(), step.stats(), step.coins(), step.parts(), more));
            }
        }

        private record Choice(DamagePetItem item, Pet next, double gain, OptionalDouble coins) {
            boolean free() {
                return coins.orElse(-1) == 0;
            }

            double value() {
                return gain * 1e6 / Math.max(1, coins.orElseThrow());
            }
        }

        /** Compare replacements against this copy, including its item. A swap is a separate decision. */
        private List<Choice> items(Pet current) {
            double base = goal.outcome(pet(current));
            if (base <= 0) return List.of();
            var choices = new ArrayList<Choice>();
            for (var item : DamagePetItem.ITEMS.values()) {
                if (item.id().equals(current.item())) continue;
                var next = current.holding(item.id());
                if (item.effect().equals("tier") && next.effective() == next.tier()) continue;
                double gain = (goal.outcome(pet(next)) / base - 1) * 100;
                if (gain < LEAST) continue;
                var coins = player.home().contains(item.id()) ? OptionalDouble.of(0)
                        : market ? positive(PartPrice.of(item.id(), prices).coins()) : OptionalDouble.empty();
                var choice = new Choice(item, next, gain, coins);
                if (coins.isEmpty() || choice.free() || choice.value() >= MissingUpgrades.POOR) choices.add(choice);
            }
            var picks = new ArrayList<Choice>();
            double free = choices.stream().filter(Choice::free).mapToDouble(Choice::gain).max().orElse(0);
            choices.stream().filter(Choice::free).max(Comparator.comparingDouble(Choice::gain)).ifPresent(picks::add);
            choices.stream().filter(c -> c.gain() > free && c.coins().isPresent())
                    .max(Comparator.comparingDouble(Choice::value)).ifPresent(picks::add);
            double beat = picks.stream().mapToDouble(Choice::gain).max().orElse(0);
            choices.stream().filter(c -> c.gain() > beat).max(Comparator.comparingDouble(Choice::gain)).ifPresent(picks::add);
            return picks;
        }

        private void level(DamagePets.Pet pet, double percent) {
            if (percent < LEAST) return;
            steps.add(new Step("pet/" + pet.key(), Source.PETS, Kind.PLAY, pet.key(), pet.name() + " to level " + pet.cap(),
                    "Pet, yours is " + pet.level(), percent, pet(pet.top()), OptionalDouble.empty(), Map.of(),
                    notCounted(pet.top(), player.pets().out().orElse(DamagePets.Pet.NONE))));
        }

        /** A perk that is left out may turn the order around, on either side, so it is said. */
        private List<String> notCounted(DamagePets.Pet pet, DamagePets.Pet out) {
            var lines = new ArrayList<String>();
            String its = DamagePets.open(pet, alive);
            if (!its.isEmpty()) lines.add("Not counted: " + its);
            String old = pet.type().equals(out.type()) && pet.effective() == out.effective() ? "" : DamagePets.open(out, alive);
            if (!old.isEmpty()) lines.add("Your " + out.name() + " also has " + old + ", not counted");
            if (!out.type().isEmpty() && !out.equals(pet)) lines.add("Current pet: " + held(out));
            if (player.oldItemUnknown()) lines.add("Pet item unknown in saved stats");
            lines.add(pet.name() + ": " + held(pet));
            // These gains start AFTER the swap or leveling. Keep them out of the purse and the swap's price.
            var choices = items(pet);
            if (!choices.isEmpty() && !pet.item().isEmpty() && !pet.item().equals(Pet.UNKNOWN)) {
                lines.add("Changing items replaces " + held(pet));
            }
            for (var choice : choices) {
                String cost = choice.free() ? " (owned)" : choice.coins().isPresent() ? " (" + Format.coins(choice.coins().getAsDouble()) + ")"
                        : market ? " (no price)" : "";
                String loss = "";
                if (alive) {
                    double before = model.outcome(pet(pet));
                    double after = model.outcome(pet(choice.next()));
                    if (before > 0 && after < before * (1 - DEARLY / 100)) {
                        loss = ", -" + UpgradeWorth.percent(100 * (1 - after / before)) + "% damage";
                    }
                }
                lines.add("Then " + choice.item().name() + cost + ": +" + UpgradeWorth.percent(choice.gain()) + "%" + loss);
            }
            return lines;
        }

        private String held(Pet pet) {
            if (pet.item().equals(Pet.UNKNOWN)) return "pet item unknown";
            return pet.item().isEmpty() ? "no pet item" : DamagePetItem.name(pet.item(), prices);
        }

        private static OptionalDouble positive(OptionalDouble price) {
            return price.orElse(0) > 0 && Double.isFinite(price.getAsDouble()) ? price : OptionalDouble.empty();
        }

        // Essence and skills

        private void essence() {
            for (Perk perk : PERKS) {
                if (perk.only() != null && perk.only() != player.target()) continue;
                Integer have = player.essence().get(perk.name());
                var costs = EssencePerks.load().tiers(perk.essence(), perk.name());
                if (have == null || have >= costs.size()) continue;
                long cost = costs.get(have);
                String product = "ESSENCE_" + perk.essence();
                var each = PartPrice.of(product, prices).coins();
                add(Source.ESSENCE, "essence/" + perk.name(), product, perk.name() + " " + Format.roman(have + 1),
                        Essence.name(perk.essence()) + " essence shop", Map.of(perk.stat(), perk.each()),
                        each.isPresent() ? OptionalDouble.of(each.getAsDouble() * cost) : each, Map.of(product, cost),
                        List.of("Costs " + Essence.number(cost) + " essence", "Yours for good"), false);
            }
        }

        private void skills() {
            skill("combat", 60, "minecraft:stone_sword", Map.of("any", player.skills().getOrDefault("combat", 0L) < 50 ? 4.0 : 1.0,
                    "crit_chance", .5));
            skill("foraging", 57, "minecraft:jungle_sapling", Map.of("strength", 2.0));
            skill("enchanting", 60, "minecraft:enchanting_table", Map.of("intelligence", 2.0, "ability_damage", .5));
            skill("alchemy", 50, "minecraft:brewing_stand", Map.of("intelligence", 2.0));
            skill("farming", 60, "minecraft:golden_hoe", Map.of("health", grows("farming", 2)));
            skill("fishing", 50, "minecraft:fishing_rod", Map.of("health", grows("fishing", 2)));
            skill("mining", 60, "minecraft:stone_pickaxe", Map.of("defense", player.skills().getOrDefault("mining", 0L) < 14 ? 1.0 : 2.0));
            skill("carpentry", 50, "minecraft:crafting_table", Map.of("health", 1.0));
        }

        /** What the next level gives: one more from levels 15, 20 and 26 on (NotEnoughUpdates-REPO constants/bonuses.json, MIT). */
        private double grows(String skill, double first) {
            long next = player.skills().getOrDefault(skill, 0L) + 1;
            return first + (next >= 15 ? 1 : 0) + (next >= 20 ? 1 : 0) + (next >= 26 ? 1 : 0);
        }

        private void skill(String skill, int most, String icon, Map<String, Double> gives) {
            Long have = player.skills().get(skill);
            if (have == null || have >= most) return;
            double percent = goal.gain(gives);
            if (percent < LEAST) return;
            steps.add(new Step("skill/" + skill, Source.SKILLS, Kind.PLAY, icon, word(skill) + " " + (have + 1), "Skill", percent, gives,
                    OptionalDouble.empty(), Map.of(), List.of()));
        }
    }
}
