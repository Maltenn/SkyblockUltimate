package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.SkillPlans.Mix;
import io.github.maltenn.skyblockultimate.features.items.SkillPlans.Plan;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.StringJoiner;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Ways to buy one skill's levels, cheapest first. It shows, and never brews, crafts, buys or sells anything. */
final class SkillPage implements RankedPage {
    static final String SETUP = "setup", MIX = "mix";
    private static final Setting<Boolean> LIST = Setting.toggle("items.shopping_list.enabled", true);
    private static final int STANDS = 10;
    /** Rows of the first group, and of each other one. */
    private static final int BEST = 20, OTHER = 10;
    /** What a mix has to save, against doing one thing only. */
    private static final double WORTH = 1_000_000;

    /** Where the page looks: {@link SkillBuyer}. */
    interface Source {
        /** Equal while nothing the page shows has changed. */
        Object state();
        SkillPlans plans();
        /** Empty while nobody knows. */
        OptionalDouble wisdom(String skill);
        /** What a Booster Cookie costs, only while it is known that none is active. */
        OptionalDouble cookie();
        Prices prices();
        Recipes recipes();
        Settings settings();
        Instant now();
    }

    private final Source source;
    private final String skill;
    private final int goal;
    private final Supplier<OptionalDouble> known;
    private final boolean alchemy;
    private Object seen;
    private long version;
    private boolean fresh;
    private SkillPlans plans;
    private Mix mix;
    private double xp;
    private double left;
    private long rewards;
    private final Map<String, Plan> shown = new HashMap<>();
    private final List<Row> rows = new ArrayList<>();

    /** @param known all XP of the skill */
    SkillPage(Source source, String skill, int goal, Supplier<OptionalDouble> known) {
        this.source = source;
        this.skill = skill;
        this.goal = goal;
        this.known = known;
        alchemy = skill.equals(SkillPlans.ALCHEMY);
    }

    @Override public String title() { return skill + " " + goal; }

    @Override
    public long version() {
        var now = List.of(source.state(), known.get(), source.wisdom(skill), source.settings().get(ShoppingList.ITEMS), source.settings().get(LIST));
        if (!now.equals(seen)) {
            // The list only changes a button, so nothing is worked out again for it.
            if (!(seen instanceof List<?> old) || !old.subList(0, 3).equals(now.subList(0, 3))) fresh = false;
            seen = now;
            version++;
        }
        return version;
    }

    private double wisdom() { return source.wisdom(skill).orElse(0); }

    private void read() {
        version();
        if (fresh) return;
        fresh = true;
        shown.clear();
        rows.clear();
        xp = known.get().orElse(0);
        left = Math.max(0, SkillLevelFacts.xp(goal) - xp);
        rewards = SkillLevelFacts.coins(SkillLevelFacts.level(xp), goal);
        plans = source.plans();
        var all = plans.all(skill, left, wisdom());
        Predicate<Plan> open = plan -> plan.lock() == null;
        Predicate<Plan> soon = plan -> plan.known() && plan.days() <= SkillPlans.WEEK;
        mix = plans.mix(all.stream().filter(Plan::sure).toList(), left);
        var single = all.stream().filter(open.and(soon).and(Plan::sure)).findFirst();
        boolean together = !mix.shares().isEmpty() && mix.xp() >= left - 1e-6 && (single.isEmpty() || mix.net() < single.get().net() - WORTH);
        if (!together) mix = null;
        rows.add(new Row(SETUP, SETUP_ICON, "Your setup", ThemeTokens.TEXT, source.wisdom(skill).isPresent()
                ? "Wisdom " + Format.coins(wisdom()) : "Wisdom not seen", "", "", State.READY, ""));
        if (mix != null) {
            rows.add(new Row(MIX, "minecraft:chest", "Cheapest mix", ThemeTokens.TEXT, mix.shares().size() + " ways within a week",
                    money(mix.net()), each(mix.net() / mix.xp()), State.READY, "Best first"));
        }
        group(all, open.and(soon).and(Plan::sure), "Best first", BEST);
        group(all, open.and(plan -> !plan.sure()), alchemy ? "Only one source for the price" : "Craft one first", OTHER);
        group(all, open.and(plan -> plan.sure() && plan.known() && plan.days() > SkillPlans.WEEK), "Takes over a week", OTHER);
        group(all, open.and(plan -> plan.sure() && !plan.known()), "Sales not known", OTHER);
        group(all, open.negate(), "Unlock first", OTHER);
    }

    private static final String SETUP_ICON = "minecraft:comparator";

    private void group(List<Plan> all, Predicate<Plan> which, String title, int most) {
        for (var plan : all.stream().filter(which).limit(most).toList()) {
            shown.put(plan.item(), plan);
            rows.add(new Row(plan.item(), plan.item(), name(plan), ThemeTokens.TEXT, note(plan), money(plan.net()), each(plan.each()),
                    plan.lock() != null ? State.MISSING : plan.sure() ? State.READY : State.UNKNOWN, title));
        }
    }

    /** A brew goes by what the player buys for it: two of them make the same potion. */
    private String name(Plan plan) { return plan.brew() == null ? plan.name() : item(plan.item()); }

    private String item(String id) { return ShoppingListBook.name(source.prices(), id); }

    private String note(Plan plan) {
        if (plan.lock() != null && !plan.lock().isEmpty()) return plan.lock();
        var note = new StringJoiner(" · ").add(count(plan.runs()) + (alchemy ? "× " + plan.name() : plan.runs() == 1 ? " craft" : " crafts"));
        if (plan.known() && plan.days() > 1) note.add(plan.days() + " days");
        return note.toString();
    }

    /** What the player pays in the end, with the coins of the levels. */
    private String money(double net) { return signed(net - rewards); }

    private static String signed(double cost) { return cost > 0 ? Format.coins(cost) : "+" + Format.coins(-cost); }

    private static String each(double coins) {
        double cost = Math.abs(coins);
        String text = cost >= 100 ? Format.coins(cost) : String.format(Locale.ROOT, "%.2f", cost);
        return (coins < 0 && !text.equals("0.00") ? "+" : "") + text + "/XP";
    }

    private static String count(double number) { return String.format(Locale.ROOT, "%,d", (long) Math.ceil(number - 1e-6)); }

    @Override
    public String facts() {
        read();
        var facts = new StringJoiner(" · ");
        facts.add(known.get().isPresent() ? "from level " + SkillLevelFacts.level(xp) : "from level 0, open /skills once");
        facts.add(Format.shortNumber(left) + " XP");
        if (rewards > 0) facts.add("+" + Format.shortNumber(rewards) + " for the levels");
        if (plans.market.npc) facts.add("NPC prices");
        return facts.toString();
    }

    @Override
    public List<Element> summary() {
        read();
        if (left <= 0) return List.of();
        var old = FairPrice.bazaarNote(source.prices(), source.now());
        if (old.isPresent()) return List.of(Ui.hint(old.get()));
        return !shown.isEmpty() ? List.of() : List.of(Ui.hint(!plans.market.npc && source.prices().bazaarUpdated().isEmpty()
                ? "No Bazaar prices yet" : "Nothing found at today's prices"));
    }

    @Override
    public List<Row> rows(int tab) {
        read();
        return left > 0 ? rows : List.of();
    }

    @Override public String nothing(int tab) { return "You have this level"; }

    @Override
    public Optional<String> start() {
        return rows(0).stream().map(Row::id).filter(id -> !id.equals(SETUP)).findFirst();
    }

    @Override
    public List<Element> details(String id) {
        read();
        if (id.equals(SETUP)) return setup();
        if (id.equals(MIX)) return mix == null ? List.of() : mixed();
        var plan = shown.get(id);
        return plan == null ? List.of() : one(plan);
    }

    private void sum(List<Element> body, double cost, double back) {
        double end = cost - back - rewards;
        body.add(Ui.keyRow(end > 0 ? "You pay" : "You gain", signed(end)));
        body.add(Ui.row("Materials", Format.coins(cost)));
        body.add(Ui.row(alchemy ? "Potions sold" : "Items sold", "+" + Format.coins(back)));
        if (rewards > 0) body.add(Ui.row("Level rewards", "+" + Format.coins(rewards)));
    }

    private List<Element> one(Plan plan) {
        var body = new ArrayList<Element>();
        body.add(Ui.header(plan.item(), name(plan), Element.EMPTY));
        sum(body, plan.cost() * plan.runs(), plan.back() * plan.runs());
        body.add(Ui.row("Per XP", each(plan.each())));
        if (alchemy) {
            body.add(Ui.row("Potions", count(plan.runs() * (double) plan.output()) + "× " + plan.name()));
            body.add(Ui.row("Time with " + STANDS + " stands", "about " + SkyblockCalendar.countdown(SkillPlans.seconds(plan, STANDS))));
        } else {
            body.add(Ui.row("Crafts", count(plan.runs())));
            if (!plan.crafted().isEmpty()) body.add(Ui.row("With parts", count(plan.clicks())));
        }
        body.add(Ui.row("XP each " + (alchemy ? "round" : "craft"), Format.coins(plan.xp())));
        if (plan.known() && plan.days() > 1) {
            body.add(Ui.row("At daily limits", plan.days() + " days", plan.days() > SkillPlans.WEEK ? Tone.WARNING : Tone.NEUTRAL));
            body.add(Ui.row("Coins for the first day", Format.coins(plan.cost() * plan.today())));
        }
        if (plan.lock() != null) body.add(Ui.row("Recipe", plan.lock().isEmpty() ? "Locked" : plan.lock(), Tone.WARNING));
        notes(body, plan);
        AccessoryDetails.section(body, "Buy");
        for (var part : plan.parts().entrySet()) {
            double number = part.getValue() * plan.runs();
            body.add(Ui.itemRow(part.getKey(), count(number) + "× " + item(part.getKey()),
                    Format.coins(plans.market.buy(part.getKey(), part.getValue() * plan.today()) / plan.today() * plan.runs())));
        }
        if (!plan.crafted().isEmpty()) {
            AccessoryDetails.section(body, "Craft first");
            for (var part : plan.crafted().entrySet()) body.add(Ui.itemRow(part.getKey(), item(part.getKey()), count(part.getValue() * plan.runs()) + " crafts"));
        }
        AccessoryDetails.section(body, "Sell");
        body.add(Ui.row(count(plan.runs() * (double) plan.output()) + "× " + plan.name(), plan.npc() ? "To an NPC" : "On the Bazaar"));
        body.add(Ui.row("Each", Format.coins(plan.back() / plan.output())));
        return body;
    }

    private void notes(List<Element> body, Plan plan) {
        if (!plan.known()) AccessoryDetails.note(body, "Nobody says how many are traded: buy and sell a few first.");
        if (!alchemy) {
            if (!plan.sure()) AccessoryDetails.note(body, "Nobody has shown yet that gemstones give Carpentry XP: craft one and look.");
            return;
        }
        if (!plan.sure()) {
            AccessoryDetails.note(body, "Only one source gives this price: sell three first. Worth nothing, they would cost you "
                    + signed(plan.cost() * plan.runs() - rewards) + ".");
        }
        int more = plan.level() - plan.brew().first();
        AccessoryDetails.note(body, "In each stand: " + (plan.brew().water() ? "" : "Nether Wart, then ") + item(plan.item())
                + (more > 0 ? ", then " + item(SkillLevelFacts.GLOW.get(more)) : "") + ". The XP comes when you take the potions out.");
    }

    private List<Element> mixed() {
        var body = new ArrayList<Element>();
        body.add(Ui.header("minecraft:chest", "Cheapest mix", Element.EMPTY));
        sum(body, mix.shares().stream().mapToDouble(s -> s.plan().cost() * s.runs()).sum(),
                mix.shares().stream().mapToDouble(s -> s.plan().back() * s.runs()).sum());
        body.add(Ui.row("Per XP", each(mix.net() / mix.xp())));
        AccessoryDetails.note(body, "Each only as far as a week of trading carries it. Pick one below in the list for its materials.");
        AccessoryDetails.section(body, alchemy ? "Rounds of three" : "Crafts");
        for (var share : mix.shares()) {
            body.add(Ui.itemRow(share.plan().item(), count(share.runs()) + "× " + name(share.plan()),
                    signed((share.plan().cost() - share.plan().back()) * share.runs())));
        }
        return body;
    }

    private List<Element> setup() {
        var body = new ArrayList<Element>();
        body.add(Ui.header(SETUP_ICON, "Your setup", Element.EMPTY));
        body.add(Ui.row(skill, known.get().isPresent() ? "Level " + SkillLevelFacts.level(xp) : "Not seen"));
        body.add(Ui.row("XP left", count(left)));
        body.add(Ui.row("Wisdom", source.wisdom(skill).isPresent() ? "+" + Format.coins(wisdom()) + "%" : "Not seen"));
        body.add(Ui.row("You buy", plans.market.npc ? "Nothing, at NPC value" : plans.market.order ? "By buy order" : "At once"));
        if (source.wisdom(skill).isEmpty()) AccessoryDetails.note(body, "Open Equipment and Stats in the SkyBlock Menu once to count your Wisdom.");
        cookie(body);
        AccessoryDetails.note(body, "You take at most a tenth of what the Bazaar trades of an item each day, and an NPC pays 500M a day.");
        AccessoryDetails.note(body, alchemy ? "Glowstone raises the price of a potion, never its XP. A step takes " + SkillLevelFacts.rule("step_seconds") + " seconds."
                : "A craft gives " + SkillLevelFacts.rule("carpentry_percent") + "% of what an NPC pays for its ingredients as XP,"
                + " but none in the grid of your inventory. Left out: more than " + count(SkillPlans.MOST) + " crafts, and items that only sell in the Auction House.");
        return body;
    }

    private void cookie(List<Element> body) {
        var price = source.cookie();
        if (price.isEmpty() || plans.market.npc) return;
        var now = plans.cheapest(skill, left, wisdom());
        var with = plans.cheapest(skill, left, wisdom() + SkillLevelFacts.rule("cookie_wisdom"));
        if (now.isEmpty() || with.isEmpty() || now.getAsDouble() <= with.getAsDouble()) return;
        double saved = now.getAsDouble() - with.getAsDouble();
        AccessoryDetails.section(body, "Booster Cookie");
        body.add(Ui.row("Saves here", Format.coins(saved), saved > price.getAsDouble() ? Tone.SUCCESS : Tone.NEUTRAL));
        body.add(Ui.row("Costs", Format.coins(price.getAsDouble())));
    }

    @Override
    public List<Action> actions(String id) {
        read();
        if (id.equals(SETUP)) {
            return plans.market.npc ? List.of() : List.of(Action.local(plans.market.order ? "Buy at once" : "Buy by order", () ->
                    source.settings().set(SkillBuyer.BUY, plans.market.order ? "instant" : "order")).asMain());
        }
        var plan = shown.get(id);
        if (plan == null) return List.of();
        var actions = new ArrayList<Action>();
        if (source.settings().get(LIST)) {
            var need = need(plan);
            boolean listed = need.entrySet().stream().allMatch(e -> ShoppingListBook.amount(source.settings().get(ShoppingList.ITEMS),
                    e.getKey(), item(e.getKey())) >= e.getValue());
            actions.add(Action.local(listed ? "Take off list" : plan.today() < plan.runs() ? "List one day" : "Add to list", () -> list(need, listed ? -1 : 1)));
        }
        actions.add(Action.command(alchemy
                ? new MenuButton("skill_bazaar", "Bazaar", "minecraft:gold_ingot", "bz " + item(plan.item()), MenuButtons.State.NORMAL, false)
                : new MenuButton("skill_recipe", "Recipe", "minecraft:crafting_table", "viewrecipe " + plan.item(), MenuButtons.State.NORMAL, false)).asMain());
        return actions;
    }

    /** What to buy now: all of it, or what one day carries. */
    private static Map<String, Long> need(Plan plan) {
        var need = new LinkedHashMap<String, Long>();
        plan.parts().forEach((id, each) -> need.put(id, (long) Math.ceil(each * plan.today() - 1e-6)));
        return need;
    }

    private void list(Map<String, Long> need, int sign) {
        String text = source.settings().get(ShoppingList.ITEMS);
        for (var part : need.entrySet()) {
            var next = ShoppingListBook.adjust(text, part.getKey(), item(part.getKey()), sign * part.getValue());
            // A full list takes nothing instead of half a recipe.
            if (next.isEmpty()) return;
            text = next.get();
        }
        source.settings().set(ShoppingList.ITEMS, text);
    }
}
