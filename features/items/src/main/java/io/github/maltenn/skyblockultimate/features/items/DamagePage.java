package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.DamagePlan.Kind;
import io.github.maltenn.skyblockultimate.features.items.DamagePlan.Source;
import io.github.maltenn.skyblockultimate.features.items.DamagePlan.Step;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** What {@code /sbu damage} shows. Worked out when it opens and when something it counts changes under it. */
final class DamagePage implements RankedPage {
    private static final Setting<Boolean> BUY_LIST = Setting.toggle("items.shopping_list.enabled", true);
    private static final List<String> TABS = List.of("All", "Gear", "Attributes", "Accessory Power", "Pets", "Other", "Stay alive");
    private static final int ALIVE = TABS.size() - 1;
    /** In front of the ids of that view: a step can stand in both. */
    private static final String ID = "alive/";
    private static final String STATS = "Open /equipment with nothing in your hand";
    private static final long OLD = 14 * 24 * 3_600_000L;

    private final DamageUpgrades damage;
    private final Settings settings;
    private final Prices prices;
    private DamageInput player;
    private DamagePlan plan = DamagePlan.NONE;
    /** Worked out when somebody looks at that view, {@code null} until then, empty without the player's Health. */
    private Optional<DamagePlan> alive;
    private boolean startAlive;
    private long worked = -1;
    private long shown;
    private Valuation valuation;

    DamagePage(DamageUpgrades damage, Settings settings, Prices prices) {
        this.damage = damage;
        this.settings = settings;
        this.prices = prices;
    }

    void begin(boolean stayAlive) {
        startAlive = stayAlive;
        worked = -1;
    }

    private void work() {
        if (worked == damage.version() && valuation == prices.valuation()) return;
        worked = damage.version();
        valuation = prices.valuation();
        player = damage.input();
        plan = damage.plan(player);
        alive = null;
        shown++;
    }

    /** The one for staying alive, with nothing in it until the player's Health is known. */
    private DamagePlan alive() {
        work();
        if (alive == null) alive = damage.alive(player);
        return alive.orElse(DamagePlan.NONE);
    }

    @Override
    public int startTab() {
        return startAlive ? ALIVE : 0;
    }

    @Override
    public String title() {
        return "More damage";
    }

    @Override
    public String facts() {
        work();
        return player.weapon() == null ? "" : player.weapon().name().replaceAll(" [✪➊➋➌➍➎]+$", "");
    }

    @Override
    public long version() {
        work();
        return shown;
    }

    @Override
    public List<String> tabs() {
        return TABS;
    }

    @Override
    public List<Element> summary() {
        return summary(0);
    }

    @Override
    public List<Element> summary(int tab) {
        work();
        var plan = tab == ALIVE ? alive() : this.plan;
        var out = new ArrayList<Element>();
        // One thing to do at a time, the one that changes the numbers most.
        var unread = damage.unread(player);
        if (tab == ALIVE && !plan.alive()) {
            out.add(Ui.row("Your Health is not known yet", STATS, Tone.WARNING));
            return out;
        }
        if (!unread.isEmpty()) {
            out.add(Ui.row("For better numbers", unread.getFirst(), Tone.WARNING));
        } else {
            player.body().filter(body -> damage.now() - body.at() > OLD)
                    .ifPresent(body -> out.add(Ui.row("Your stats are " + (damage.now() - body.at()) / (OLD / 14) + " days old",
                            STATS)));
        }
        if (player.weapon() != null) out.add(Ui.row(unread.isEmpty() ? "Counted with" : "Guessed with", tab == ALIVE ? counted(plan) : counted()));
        if (tab == ALIVE) out.add(Ui.hint("Not counted: true damage, healing, other armor"));
        if (plan.steps().isEmpty()) return out;
        var can = plan.affordable(damage.purse());
        if (valuation == Valuation.MARKET && !can.isEmpty()) {
            out.add(Ui.row("With your purse", (can.size() == 1 ? "the best step" : "the best " + can.size() + " steps") + " for coins, "
                    + percent(plan.together(can))));
        }
        return out;
    }

    private static String counted(DamagePlan plan) {
        var stats = plan.model().stats();
        double ward = stats.getOrDefault("ward", 0.0);
        return whole(stats, "health") + " Health, " + whole(stats, "defense") + " Defense"
                + (ward >= 1 ? ", " + whole(stats, "ward") + " more against them" : "");
    }

    /** The numbers a player can compare with their own menu. */
    private String counted() {
        var stats = plan.model().stats();
        if (player.style() == DamageModel.Style.ABILITY) {
            return whole(stats, "intelligence") + " Intelligence, " + whole(stats, "ability_damage") + "% Ability Damage";
        }
        return whole(stats, "strength") + " Strength, " + whole(stats, "crit_damage") + "% Crit Damage, "
                + whole(stats, "crit_chance") + "% Crit Chance";
    }

    private static String whole(Map<String, Double> stats, String stat) {
        return Essence.number(Math.round(stats.getOrDefault(stat, 0.0)));
    }

    @Override
    public List<Action> options() {
        work();
        return List.of(Action.local(player.style().label, () -> next(DamageUpgrades.STYLE, player.style().name().toLowerCase(java.util.Locale.ROOT))),
                Action.local(player.target().label, () -> next(DamageUpgrades.TARGET, player.target().id())));
    }

    /** From what counts now to the next choice. */
    private void next(Setting<String> setting, String now) {
        var choices = setting.choices().stream().filter(choice -> !choice.equals("auto")).toList();
        settings.set(setting, choices.get((choices.indexOf(now) + 1) % choices.size()));
    }

    @Override
    public List<Row> rows(int tab) {
        if (tab == ALIVE) return alive().steps().stream().map(step -> row(step, true)).toList();
        work();
        return plan.steps().stream().filter(step -> on(step.source(), tab)).map(step -> row(step, false)).toList();
    }

    private static boolean on(Source source, int tab) {
        return switch (tab) {
            case 1 -> source == Source.GEAR;
            case 2 -> source == Source.ATTRIBUTES;
            case 3 -> source == Source.POWER;
            case 4 -> source == Source.PETS;
            case 5 -> source == Source.ESSENCE || source == Source.SKILLS;
            default -> true;
        };
    }

    private Row row(Step step, boolean stays) {
        boolean hits = stays && Math.abs(step.damage()) >= LEAST;
        return new Row(stays ? ID + step.id() : step.id(), step.icon(), step.name(), ThemeTokens.TEXT,
                hits ? percent(step.damage()) + " damage, " + lower(step.place()) : step.place(), percent(step.percent()), price(step),
                step.kind() == Kind.LATER ? State.MISSING : step.unsure() ? State.UNKNOWN : State.READY,
                // Without a market nothing has a price: then the order is by damage alone.
                step.kind() == Kind.UNPRICED && valuation != Valuation.MARKET ? (stays ? "Most effective health first" : "Most damage first") : step.kind().label);
    }

    /** Less than this rounds to nothing. */
    private static final double LEAST = .05;

    /** "On 4 pieces" goes on in lower case, a name of an item does not. */
    private static String lower(String place) {
        return place.startsWith("On ") || place.startsWith("For ") ? Character.toLowerCase(place.charAt(0)) + place.substring(1) : place;
    }

    private static String percent(double percent) {
        return (percent < 0 ? "−" : "+") + UpgradeWorth.percent(Math.abs(percent)) + "%";
    }

    private String price(Step step) {
        if (step.kind() == Kind.FREE || step.kind() == Kind.TRADE && step.coins().orElse(1) == 0) return "Free";
        if (step.kind() == Kind.PLAY) return "";
        return step.coins().isPresent() ? Format.coins(step.coins().getAsDouble()) : valuation == Valuation.MARKET ? "No price" : "";
    }

    @Override
    public String nothing(int tab) {
        work();
        if (player.weapon() == null) return "Hold your weapon once";
        if (tab == ALIVE) return alive().alive() ? "Nothing worth its price" : STATS;
        return switch (tab) {
            case 2 -> ask("Attribute", "Nothing worth its price");
            case 3 -> ask("Accessory Bag", "Nothing worth its price");
            case 4 -> ask("Pets ", "No pet that brings much more");
            case 5 -> "Open your skills and the essence shops once";
            default -> "Nothing worth its price";
        };
    }

    /** What is missing for a list, in the words of the line above it. */
    private String ask(String menu, String otherwise) {
        return damage.unread(player).stream().filter(line -> line.contains(menu)).findFirst().orElse(otherwise);
    }

    private Optional<Step> step(String id) {
        boolean stays = id.startsWith(ID);
        String own = stays ? id.substring(ID.length()) : id;
        return (stays ? alive() : plan).steps().stream().filter(step -> step.id().equals(own)).findFirst();
    }

    @Override
    public List<Element> details(String id) {
        var found = step(id);
        if (found.isEmpty()) return List.of();
        Step step = found.get();
        var out = new ArrayList<Element>();
        out.add(Ui.header(step.icon(), step.name(), Element.EMPTY));
        out.add(Ui.hint(step.place()));
        if (id.startsWith(ID)) {
            out.add(Ui.keyRow("Effective health", percent(step.percent())));
            if (Math.abs(step.damage()) >= LEAST) {
                out.add(Ui.row("Damage", percent(step.damage()), step.damage() < 0 ? Tone.DANGER : Tone.SUCCESS));
            }
            plain(out, step, "health", "Health");
            plain(out, step, "defense", "Defense");
            plain(out, step, "ward", "Defense against them");
        } else {
            out.add(Ui.keyRow("Damage", percent(step.percent())));
        }
        String price = price(step);
        if (!price.isEmpty()) out.add(Ui.row("Price", price));
        for (String line : step.more()) out.add(Ui.line(line));
        if (!step.swap()) {
            first(step).ifPresent(swap -> out.add(Ui.line("Look at " + swap.name() + " first: it would replace this")));
        }
        if (step.parts().size() > 1 || step.parts().values().stream().anyMatch(count -> count > 1)) {
            step.parts().entrySet().stream().sorted(Map.Entry.comparingByKey()).limit(8).forEach(part ->
                    out.add(Ui.itemRow(part.getKey(), name(part.getKey()), "×" + ShoppingListCard.count(part.getValue()))));
        }
        return out;
    }

    private static void plain(List<Element> out, Step step, String stat, String name) {
        long more = Math.round(step.stats().getOrDefault(stat, 0.0));
        if (more != 0) out.add(Ui.row(name, (more < 0 ? "−" : "+") + Essence.number(Math.abs(more))));
    }

    /** Another weapon that brings more for the coins makes upgrades on this one a waste. */
    private Optional<Step> first(Step step) {
        if (player.weapon() == null || !step.id().startsWith("gear/" + player.weapon().id() + "/")) return Optional.empty();
        return plan.steps().stream().filter(other -> other.weapon() && other.kind() != Kind.LATER && other.value() > step.value()).findFirst();
    }

    private String name(String id) {
        return BookRoutes.parse(id).flatMap(book -> EnchantBooks.load().find(book.enchant())
                .map(known -> known.name() + " " + Format.roman(book.level()))).orElseGet(() -> ShoppingListBook.name(prices, id));
    }

    @Override
    public List<Action> actions(String id) {
        var pet = step(id).filter(step -> step.source() == Source.PETS && step.swap() && step.coins().isPresent() && valuation == Valuation.MARKET);
        if (pet.isPresent()) {
            String type = pet.get().icon();
            return List.of(auctions(CompactorReading.words(type.substring(0, type.indexOf(';'))), "ahs ", "Search auctions").asMain());
        }
        var found = step(id).filter(step -> !step.parts().isEmpty() && valuation == Valuation.MARKET);
        if (found.isEmpty()) return List.of();
        var parts = found.get().parts();
        var out = new ArrayList<Action>();
        if (settings.get(BUY_LIST)) {
            boolean listed = parts.entrySet().stream().allMatch(part -> ShoppingListBook.amount(settings.get(ShoppingList.ITEMS),
                    part.getKey(), ShoppingListBook.name(prices, part.getKey())) >= part.getValue());
            out.add(Action.local(listed ? "Off the shopping list" : "Shopping list", () -> list(parts, listed)));
        }
        if (parts.size() == 1) search(parts.keySet().iterator().next()).ifPresent(action -> out.add(action.asMain()));
        return out;
    }

    private void list(Map<String, Long> parts, boolean off) {
        String text = settings.get(ShoppingList.ITEMS);
        for (var part : parts.entrySet()) {
            var next = ShoppingListBook.adjust(text, part.getKey(), ShoppingListBook.name(prices, part.getKey()),
                    off ? -part.getValue() : part.getValue());
            // Full: nothing goes on half.
            if (next.isEmpty()) return;
            text = next.get();
        }
        settings.set(ShoppingList.ITEMS, text);
        shown++;
    }

    private Optional<Action> search(String id) {
        String name = name(id);
        if (!name.matches("[\\w' -]{2,60}")) return Optional.empty();
        boolean bazaar = prices.bazaarBuy(id).isPresent();
        return Optional.of(auctions(name, bazaar ? "bz " : "ahs ", bazaar ? "Bazaar" : "Search auctions"));
    }

    private static Action auctions(String name, String command, String label) {
        return Action.command(new MenuButton("damage_search", label, "minecraft:paper", command + name, MenuButtons.State.NORMAL, false));
    }
}
