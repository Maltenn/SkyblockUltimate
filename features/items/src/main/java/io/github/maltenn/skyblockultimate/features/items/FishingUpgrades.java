package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.FishingPlan.Gap;
import io.github.maltenn.skyblockultimate.features.items.FishingPlan.Step;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.OptionalLong;

@RegisterFeature(id = "items.fishing_caps")
public final class FishingUpgrades implements Feature {
    private StatReading stats;
    private Values values;
    private Prices prices;
    private ItemUpgrades upgrades;
    private long revision;

    @Override
    public void activate(FeatureContext context) {
        EquipmentReading.READING.join(context);
        stats = StatReading.join(context);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> revision++));
        context.on(PricesUpdated.class, ignored -> revision++);
        var pages = context.service(RankedPages.class);
        context.own(context.service(ModCommands.class).add(context.featureId(), "fishing",
                input -> pages.open(new Page()) ? "" : "Only in the game"));
    }

    private record Input(List<SkyblockItem> gear, StatCaps caps, OptionalLong mining, long revision, long catalog,
                         Valuation valuation) {}

    private final class Page implements RankedPage {
        private String selected;
        private String island;
        private List<String> islands;
        private long read = Long.MIN_VALUE;
        private long shown;
        private Input last;
        private List<Element> summary = List.of();
        private List<Row> rows = List.of();
        private List<Step> steps = List.of();

        @Override public String title() { return "Fishing caps"; }
        @Override public String facts() { work(); return summary.isEmpty() ? "" : "As your stats menu showed it"; }
        @Override public long version() { work(); return shown; }
        @Override public List<Element> summary() { work(); return summary; }
        @Override public List<Row> rows(int tab) { work(); return rows; }

        @Override
        public String nothing(int tab) {
            work();
            return summary.isEmpty() ? "Hold your rod and open /equipment" : "No known steps";
        }

        @Override
        public List<Action> options() {
            work();
            return List.of(Action.local(island.equals("else") ? "Other islands" : CompactorReading.words(island), () -> {
                selected = islands.get((islands.indexOf(island) + 1) % islands.size());
                read = Long.MIN_VALUE;
            }));
        }

        private void work() {
            long version = stats.version();
            var mining = UpgradeAudit.mining(values);
            if (read == version && last != null && last.revision == revision && last.catalog == prices.catalogVersion()
                    && last.valuation == prices.valuation() && last.mining.equals(mining)) return;
            read = version;
            String desired = selected == null ? Islands.id(stats.fishingIsland()) : selected;
            var caps = stats.fishingCaps().caps();
            String next = caps.containsKey(desired) ? desired : "else";
            var gear = stats.fishingGear();
            var input = new Input(gear, stats.fishing(gear, next), mining, revision, prices.catalogVersion(), prices.valuation());
            if (next.equals(island) && input.equals(last)) return;
            island = next;
            islands = caps.keySet().stream().sorted(Comparator.comparing(caps::get).thenComparing(Object::toString)).toList();
            last = input;
            shown++;
            var speed = input.caps.rooms().get(FishingPlan.SPEED);
            var chance = input.caps.rooms().get(FishingPlan.CHANCE);
            if (speed == null || chance == null) {
                summary = List.of();
                rows = List.of();
                steps = List.of();
                return;
            }
            var groups = new FishingSteps(prices, upgrades, mining).choices(gear);
            var gap = new Gap(FishingPlan.units(speed.left()), FishingPlan.units(chance.left()));
            boolean market = input.valuation == Valuation.MARKET;
            var plan = market && gap.missing() > 0 ? FishingPlan.solve(gap, groups) : new FishingPlan(List.of(), 0, gap);
            var lines = new ArrayList<Element>();
            lines.add(stat("Fishing Speed", speed, ""));
            lines.add(stat("Sea Creature Chance", chance, "%"));
            if (market && gap.missing() > 0) {
                var left = plan.left();
                String result = left.missing() == 0 ? "Both caps" : "Still short by " + number(Math.max(0, left.speed()))
                        + " speed and " + number(Math.max(0, left.chance())) + "% chance";
                lines.add(Ui.row(result, plan.chosen().isEmpty() ? "No priced plan" : Format.coins(plan.cost())));
            }
            lines.add(Ui.hint("Excludes stored gear, wardrobe, pets, attributes and set bonuses."));
            summary = List.copyOf(lines);
            var all = new ArrayList<>(plan.chosen());
            groups.stream().flatMap(List::stream).filter(step -> step.speed() > 0 || step.chance() > 0)
                    .filter(step -> plan.chosen().stream().noneMatch(pick -> step.id().equals(pick.id())))
                    .sorted(Comparator.comparingDouble(Step::cost)).forEach(all::add);
            steps = List.copyOf(all);
            rows = steps.stream().map(step -> new Row(step.id(), step.piece().id(), step.name(), ThemeTokens.TEXT,
                    step.piece().name(), signed(step.speed()) + " speed  " + signed(step.chance()) + "%",
                    !market ? "" : !step.priced() ? "No price" : step.cost() == 0 ? "XP" : Format.coins(step.cost()),
                    market && !step.priced() ? State.UNKNOWN : State.READY,
                    !market ? "Gear options" : !step.priced() ? "No buy price" : !plan.chosen().contains(step)
                            ? "Other options" : plan.left().missing() == 0 ? "Cheapest plan" : "Closest plan")).toList();
        }

        private Element stat(String label, StatCaps.Room room, String suffix) {
            long left = FishingPlan.units(room.left());
            String status = left > 0 ? number(left) + suffix + " short" : left == 0 ? "Cap reached"
                    : "Cap reached, " + number(-left) + suffix + " over";
            return Ui.row(label + "  " + number(FishingPlan.units(room.cap()) - left) + " / "
                    + number(FishingPlan.units(room.cap())) + suffix, status);
        }

        @Override
        public List<Element> details(String id) {
            work();
            for (Step step : steps) {
                if (!step.id().equals(id)) continue;
                var out = new ArrayList<Element>();
                out.add(Ui.header(step.piece().id(), step.name(), Element.EMPTY));
                out.add(Ui.hint(step.piece().name()));
                out.add(Ui.row("Fishing Speed", signed(step.speed())));
                out.add(Ui.row("Sea Creature Chance", signed(step.chance()) + "%"));
                if (!step.how().isEmpty()) out.add(Ui.line(step.how()));
                return out;
            }
            return List.of();
        }
    }

    private static String signed(long amount) {
        return (amount > 0 ? "+" : "") + number(amount);
    }

    private static String number(long amount) {
        return BigDecimal.valueOf(amount, 3).stripTrailingZeros().toPlainString();
    }
}
