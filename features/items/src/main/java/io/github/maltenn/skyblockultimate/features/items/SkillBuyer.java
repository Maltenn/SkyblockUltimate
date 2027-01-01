package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.CookieBuff;
import io.github.maltenn.skyblockultimate.api.skyblock.LevelBuyer;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.OptionalDouble;
import java.util.function.Supplier;

/**
 * The page behind {@code /sbu skill alchemy 50}: which brew or craft buys the missing XP for the fewest coins. The
 * command and the levels belong to the skill goals in everyday, which find this through {@link LevelBuyer}.
 */
@RegisterFeature(id = "items.skill_buyer")
public final class SkillBuyer implements Feature, LevelBuyer, SkillPage.Source {
    private static final String PREFIX = "items.skill_buyer.";
    public static final Setting<String> BUY = Setting.choice(PREFIX + "buy", "instant", "instant", "order").main();
    /** Below zero: what the stats menu said last. */
    public static final Setting<Double> WISDOM = Setting.number(PREFIX + "wisdom", -1, -1, 1000);
    private static final Id TRACKER = Id.of("items.skill_buyer");
    private static final String COOKIE = "BOOSTER_COOKIE";

    private Settings settings;
    private Values values;
    private Prices prices;
    private InstantSource clock;
    private Recipes recipes;
    private Trackers trackers;
    private Tracker tracker;
    private RankedPages pages;
    private long quotes;

    @Override
    public void activate(FeatureContext context) {
        CookieBuff.READING.join(context);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        clock = context.service(InstantSource.class);
        recipes = context.service(Recipes.class);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(TRACKER);
        pages = context.service(RankedPages.class);
        settings.get(BUY);
        settings.get(WISDOM);
        context.on(PricesUpdated.class, event -> quotes++);
        context.on(MenuChanged.class, event -> event.menu().ifPresent(this::read));
        context.own(values.publish(BUYER)).set(this);
    }

    private void read(Menu menu) {
        if (!menu.type().equals("equipment_and_stats")) return;
        for (var item : menu.items()) {
            if (!item.name().equals("Wisdom Stats")) continue;
            for (String line : item.lore()) {
                var match = SkillBuyerPatterns.WISDOM.compiled().matcher(line);
                // One more than it is: a counter says 0 when nothing was read.
                if (match.matches()) tracker.replace("wisdom." + match.group("skill"), 1 + Double.parseDouble(match.group("value")));
            }
        }
    }

    @Override
    public int highest(String skill) {
        return skill.equals(SkillPlans.ALCHEMY) || skill.equals(SkillPlans.CARPENTRY) ? SkillLevelFacts.LAST : 0;
    }

    @Override
    public boolean open(String skill, int level, Supplier<OptionalDouble> xp) {
        return pages.open(new SkillPage(this, skill, Math.clamp(level, 1, SkillLevelFacts.LAST), xp));
    }

    @Override
    public OptionalDouble wisdom(String skill) {
        double set = settings.get(WISDOM);
        if (set >= 0) return OptionalDouble.of(set);
        double seen = tracker.total("wisdom." + skill);
        return seen >= 1 ? OptionalDouble.of(Math.min(seen - 1, WISDOM.max())) : OptionalDouble.empty();
    }

    @Override
    public Object state() {
        return Arrays.asList(quotes, recipes.version(), prices.valuation(), settings.get(BUY), settings.get(WISDOM),
                values.get(BazaarTax.PERCENT), values.get(SkyblockValues.PROFILE_ID),
                values.get(CookieBuff.SECONDS).map(seconds -> seconds > 0));
    }

    @Override
    public SkillPlans plans() {
        var opened = CraftPlanBook.decode(trackers.tracker(CraftSteps.RECIPES)::label);
        var locked = opened.locked();
        var market = new SkillMarket(prices, recipes, SaleFees.of(values), NpcStock.today(values), settings.get(BUY).equals("order"));
        return new SkillPlans(market, recipes, this::name, id -> locked.contains(id) ? opened.lock(name(id)).orElse("") : null);
    }

    private String name(String id) { return ShoppingListBook.name(prices, id); }

    @Override
    public OptionalDouble cookie() {
        boolean off = values.get(CookieBuff.SECONDS).filter(seconds -> seconds == 0).isPresent();
        return off && settings.get(WISDOM) < 0 ? prices.bazaarBuy(COOKIE) : OptionalDouble.empty();
    }

    @Override public Prices prices() { return prices; }
    @Override public Recipes recipes() { return recipes; }
    @Override public Settings settings() { return settings; }
    @Override public Instant now() { return clock.instant(); }

}
