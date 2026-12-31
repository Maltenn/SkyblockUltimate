package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.AccessorySteps.*;
import java.util.*;
import java.util.function.Consumer;

/**
 * The page behind {@code /sbu ap}: every way to more Accessory Power, what it costs and what it takes. Reads the
 * {@link AccessoryStore}; the player's own list, wiki and one command per press are all it can do.
 */
final class AccessoryPage implements RankedPage {
    static final int BEST = 0, MOST = 1, EARN = 2;
    private static final Setting<Boolean> LIST = Setting.toggle("items.shopping_list.enabled", true);
    private static final String ROOM = "room", CONTACTS = "contacts";
    private static final int DUST = 6;

    /** Where the page looks: the {@link AccessoryStore}. */
    interface Source {
        /** Null while no page of the bag was read. */
        AccessorySteps steps();
        AccessoryBook book();
        long version();
    }

    private final Source store;
    private final Values values;
    private final Settings settings;
    private final Prices prices;
    private final ItemUpgrades items;
    private final InventoryQuery inventory;
    private final Consumer<String> wiki;
    private AccessorySteps steps;
    private AccessoryDetails details;
    private long seen = -1;
    private long version;
    private Object extra;
    private final List<List<Row>> tabs = new ArrayList<>();
    private final Map<String, List<Step>> parts = new HashMap<>();

    /** @param wiki opens a page by its title, after asking */
    AccessoryPage(Source store, Values values, Settings settings, Prices prices, ItemUpgrades items,
                  InventoryQuery inventory, Consumer<String> wiki) {
        this.store = store;
        this.values = values;
        this.settings = settings;
        this.prices = prices;
        this.items = items;
        this.inventory = inventory;
        this.wiki = wiki;
    }

    @Override public String title() { return "Accessory Power"; }

    @Override
    public String facts() {
        read();
        var facts = new StringJoiner(" · ");
        values.get(AccessoryStore.AP).ifPresent(ap -> facts.add(ShoppingListCard.count(ap) + " AP"));
        if (steps != null && store.book().complete()) {
            facts.add(steps.lines.stream().filter(line -> line.owned() != null).count() + " of " + steps.lines.size() + " owned");
        }
        store.book().slots.ifPresent(slots -> facts.add(slots.free() == 0 ? "bag full"
                : slots.free() + (slots.free() == 1 ? " free slot" : " free slots")));
        return facts.toString();
    }

    @Override
    public long version() {
        long now = store.version();
        Object other = List.of(budget(), values.get(AccessoryStore.AP), settings.get(ShoppingList.ITEMS), settings.get(LIST),
                values.get(SackStock.STOCK).map(System::identityHashCode));
        if (now != seen || !other.equals(extra)) {
            seen = now;
            extra = other;
            version++;
            steps = null;
        }
        return version;
    }

    private Optional<Long> budget() {
        long set = settings.get(Accessories.BUDGET);
        return set > 0 ? Optional.of(set) : values.get(SkyblockValues.PURSE);
    }

    private void read() {
        version();
        if (steps != null) return;
        tabs.clear();
        parts.clear();
        steps = store.steps();
        if (steps == null) {
            tabs.addAll(List.of(List.of(), List.of(), List.of()));
            return;
        }
        details = new AccessoryDetails(steps, prices, items, MinionStock.of(prices, values.get(SackStock.STOCK).orElse(null), inventory),
                currency -> ShopOffer.balance(values, currency), values.get(AccessoryStore.AP).map(OptionalLong::of).orElseGet(OptionalLong::empty),
                budget().orElse(Long.MAX_VALUE));
        tabs.add(best());
        tabs.add(most());
        tabs.add(earn());
    }

    // What to do next: with the coins at hand, then what to save for, then what is not open yet.
    private List<Row> best() {
        var rows = new ArrayList<Row>();
        int free = store.book().slots.map(AccessoryBag.Slots::free).orElse(Integer.MAX_VALUE);
        var reached = new HashMap<Line, Integer>();
        if (steps.routes.npc) {
            var ready = steps.ranked.stream().filter(step -> step.way() == Way.CRAFT && step.state() != AccessoryNeed.State.MISSING
                    && details.ready(step.route().craft())).toList();
            add(rows, "You have everything for it", ready);
            for (var step : ready) reached.put(step.line(), step.target().ap());
        }
        var budget = budget();
        if (budget.isPresent()) {
            var now = steps.within(budget.get(), free).stream().filter(step -> !reached.containsKey(step.line())).toList();
            double coins = now.stream().mapToDouble(step -> step.coins().orElse(0)).sum();
            int gain = now.stream().mapToInt(Step::gain).sum();
            boolean sure = now.stream().noneMatch(step -> step.state() == AccessoryNeed.State.UNKNOWN);
            add(rows, (settings.get(Accessories.BUDGET) > 0 ? "With your budget" : "With your purse") + (sure ? ": +" : ": up to +") + gain + " AP for "
                    + Format.shortNumber(coins), now);
            for (var step : now) reached.merge(step.line(), step.target().ap(), Math::max);
        }
        var left = steps.ranked.stream().filter(step -> step.target().ap() > reached.getOrDefault(step.line(), 0)).toList();
        if (steps.routes.npc) left = left.stream().sorted(Comparator.comparingDouble((Step step) -> -details.share(step.route()))
                .thenComparing(Step::state).thenComparing(AccessoryPage::size).thenComparing(step -> -step.gain())).toList();
        // A new accessory waits for a slot, and so do the tiers after it.
        boolean full = free == 0;
        var open = left.stream().filter(step -> !full || step.line().owned() != null).toList();
        String saving = budget.isPresent() ? "Save up for" : "Best first";
        if (steps.routes.npc) {
            add(rows, saving, open.stream().filter(step -> step.coins().isPresent() || coinsShort(step)).sorted(AccessorySteps.ORDER).toList());
            add(rows, "Gather the materials", open.stream().filter(step -> step.coins().isEmpty() && !coinsShort(step)).toList());
        } else add(rows, saving, open);
        if (full) {
            String group = "Needs a slot in your bag";
            var waiting = left.stream().filter(step -> step.line().owned() == null).toList();
            if (!waiting.isEmpty()) {
                rows.add(new Row(ROOM, "minecraft:chest", "Make room in your bag", ThemeTokens.TEXT, "Free slots first", "", "",
                        RankedPage.State.READY, group));
                add(rows, group, waiting);
            }
        }
        add(rows, "Unlock first", steps.lines.stream().map(Line::next)
                .filter(step -> step != null && step.way() == Way.LOCKED).sorted(AccessorySteps.NEAR).toList());
        return rows;
    }

    private boolean coinsShort(Step step) {
        return step.way() == Way.CRAFT && details.coinsShort(step.route().craft());
    }

    /** How much there is to gather, without a market to measure it by. */
    private static int size(Step step) {
        var craft = step.route() == null ? null : step.route().craft();
        return craft == null ? 99 : craft.parts().size() + 3 * (craft.steps().size() - 1);
    }

    private List<Row> most() {
        var rows = new ArrayList<Row>();
        var all = new ArrayList<Step>();
        for (var line : steps.lines) {
            var step = steps.most(line);
            if (step != null && step.gain() > 0) all.add(step);
        }
        all.sort(Comparator.comparingInt((Step step) -> -step.gain()).thenComparing(Step::open, Comparator.reverseOrder())
                .thenComparing(AccessorySteps.ORDER));
        add(rows, "", all, "most:");
        return rows;
    }

    private List<Row> earn() {
        var rows = new ArrayList<Row>();
        if (steps.owned.keySet().stream().anyMatch(id -> id.startsWith("ABICASE"))) {
            rows.add(new Row(CONTACTS, "ABIPHONE_BASIC", "Abiphone contacts", ThemeTokens.TEXT, "Your Abicase counts them", "+1 per 2", "",
                    RankedPage.State.READY, ""));
        }
        var all = steps.lines.stream().map(Line::next).filter(step -> step != null && step.way() == Way.EARN)
                .sorted(Comparator.comparingInt((Step step) -> -step.gain()).thenComparing(step -> step.line().name())).toList();
        for (var step : all) rows.add(row(step, "earn:" + step.id(), "", null));
        return rows;
    }

    private void add(List<Row> rows, String group, List<Step> list) { add(rows, group, list, ""); }

    /**
     * Recombobulators that bring the same follow each other: they are one row. One for the piece right above it belongs
     * to that row.
     */
    private void add(List<Row> rows, String group, List<Step> list, String prefix) {
        for (int i = 0; i < list.size(); i++) {
            var step = list.get(i);
            if (step.way() != Way.RECOMB) {
                var next = i + 1 < list.size() ? list.get(i + 1) : null;
                boolean both = next != null && next.way() == Way.RECOMB && next.line() == step.line();
                rows.add(row(step, prefix + step.id(), group, both ? next : null));
                if (both) i++;
                continue;
            }
            int end = i + 1;
            while (end < list.size() && list.get(end).way() == Way.RECOMB && list.get(end).gain() == step.gain()) end++;
            if (end - i == 1) {
                rows.add(row(step, prefix + step.id(), group, null));
                continue;
            }
            var same = list.subList(i, end);
            String id = prefix + "recombs:" + step.id();
            parts.put(id, same);
            int gain = step.gain() * same.size();
            rows.add(new Row(id, AccessoryAdvice.RECOMBOBULATOR, "Recombobulate " + same.size() + " accessories", ThemeTokens.TEXT,
                    "+" + step.gain() + " AP each", "+" + gain + " AP", step.coins().isEmpty() ? "No price"
                    : Format.shortNumber(step.coins().getAsDouble() * same.size()) + " · " + Format.shortNumber(step.rate()) + "/AP",
                    RankedPage.State.READY, group));
            i = end - 1;
        }
    }

    /** @param recombed the recombobulator for it that comes right after, or null */
    private Row row(Step step, String id, String group, Step recombed) {
        parts.put(id, recombed == null ? List.of(step) : List.of(step, recombed));
        boolean recomb = step.way() == Way.RECOMB;
        boolean known = step.route() != null || recomb;
        String target = step.target().id();
        String name = known ? steps.name(target) : step.line().name();
        String price = step.coins().isEmpty() ? "" : step.coins().getAsDouble() <= 0 ? "Free" : Format.shortNumber(step.coins().getAsDouble())
                + (step.open() ? " · " + Format.shortNumber(step.rate()) + "/AP" : "");
        var color = recomb || !known ? ThemeTokens.TEXT : items.facts(target).flatMap(CatalogFacts::tier)
                .map(AccessoryDetails::color).orElse(ThemeTokens.TEXT);
        return new Row(id, known ? target : "minecraft:gray_dye", recomb ? "Recombobulate " + name : name, color,
                note(step) + (recombed == null ? "" : " · then recomb +" + recombed.gain()),
                step.gain() > 0 ? "+" + step.gain() + " AP" : "", price, switch (step.way()) {
                    case LOCKED, EARN -> RankedPage.State.MISSING;
                    default -> step.state() == AccessoryNeed.State.UNKNOWN ? RankedPage.State.UNKNOWN : RankedPage.State.READY;
                }, group);
    }

    /** What to do, in a few words. */
    private String note(Step step) {
        var craft = step.route() == null ? null : step.route().shown();
        for (var need : step.needs()) if (need.state() == AccessoryNeed.State.MISSING) {
            return need.text() + (need.progress().isEmpty() ? "" : " · " + need.progress());
        }
        for (var need : step.needs()) if (need.state() == AccessoryNeed.State.UNKNOWN) return "Check " + need.text();
        return switch (step.way()) {
            case RECOMB -> "Recombobulator 3000";
            case BUY -> step.route().offer().map(AccessoryRoutes.Offer::place).orElse("Buy");
            case CRAFT -> details.ready(craft) ? word(craft) + " · you have it all"
                    : details.coinsShort(craft) ? word(craft) + " · " + Format.shortNumber(AccessoryDetails.fee(craft)) + " coins"
                    : !craft.known() ? word(craft) + " · " + trade(craft).orElseGet(() -> gather(craft)) : word(craft) + (step.route().offer().isPresent() && step.route().buying() - craft.coins() >= 1
                    ? " · saves " + Format.shortNumber(step.route().buying() - craft.coins()) : "");
            case LOCKED -> craft == null ? "Not open yet" : word(craft);
            case EARN -> trade(craft).orElse(step.line().hint().replaceFirst("\\.$", ""));
        };
    }

    private static String word(AccessoryRoutes.Craft craft) {
        String shop = AccessoryRoutes.shop(craft.last());
        return craft.last().kind() != RecipeKind.NPC_SHOP || shop.equals("Shop") ? craft.word() : craft.word() + ", " + shop;
    }

    private String gather(AccessoryRoutes.Craft craft) {
        if (craft.parts().isEmpty()) return "coins";
        if (craft.parts().size() > 1) return craft.parts().size() + " materials";
        var part = craft.parts().entrySet().iterator().next();
        return details.amount(part.getKey(), part.getValue());
    }

    /** {@code 5,000 Brass} for one that a shop gives for something else than coins. */
    private Optional<String> trade(AccessoryRoutes.Craft craft) {
        if (craft == null) return Optional.empty();
        for (var part : craft.parts().entrySet()) {
            if (AccessoryDetails.currency(part.getKey()) != null) return Optional.of(details.amount(part.getKey(), part.getValue()));
        }
        return Optional.empty();
    }

    @Override
    public List<Element> summary() {
        read();
        var lines = new ArrayList<Element>();
        var book = store.book();
        if (steps == null) return lines;
        if (!book.complete()) {
            lines.add(Ui.hint("Open pages " + AccessoryCards.unread(book) + " of your Accessory Bag to count all"));
        }
        var unread = unread();
        if (!unread.isEmpty()) lines.add(Ui.hint("Open " + unread + " to check what you unlocked"));
        if (steps.routes.npc) lines.add(Ui.hint("No market on this profile"));
        return lines;
    }

    /** The menus that would say more, {@code /hotm, Maddox's menu, and the Farming and Mining Collections}. */
    private String unread() {
        String last = " Collections";
        var menus = new TreeSet<String>();
        var pages = new TreeSet<String>();
        for (var step : steps.ranked) {
            for (var need : step.needs()) {
                if (need.state() != AccessoryNeed.State.UNKNOWN || !need.progress().startsWith("Open ")) continue;
                String menu = need.progress().substring(5);
                if (menu.endsWith(last)) pages.add(menu.substring(0, menu.length() - last.length()));
                else menus.add(menu);
            }
        }
        if (!pages.isEmpty()) menus.add("the " + (pages.size() > 3 ? "Collections pages" : and(pages) + last));
        return and(menus);
    }

    private static String and(Collection<String> words) {
        var list = List.copyOf(words);
        int last = list.size() - 1;
        return last < 1 ? String.join("", list) : String.join(", ", list.subList(0, last)) + " and " + list.get(last);
    }

    @Override public List<String> tabs() { return List.of("Best value", "Most AP", "To earn"); }

    @Override
    public List<Row> rows(int tab) {
        read();
        return tabs.get(tab);
    }

    @Override
    public String nothing(int tab) {
        return store.steps() == null ? "Open your Accessory Bag once" : tab == EARN ? "Nothing left to earn" : "Nothing left to do";
    }

    @Override
    public List<Element> details(String id) {
        read();
        if (id.equals(ROOM)) return room();
        if (id.equals(CONTACTS)) return contacts();
        var list = parts.get(id);
        if (list == null) return List.of();
        return details.of(list);
    }

    private List<Element> contacts() {
        var body = new ArrayList<Element>();
        body.add(Ui.header("ABIPHONE_BASIC", "Abiphone contacts", Element.EMPTY));
        body.add(Ui.keyRow("Accessory Power", "+1 per 2 contacts"));
        AccessoryDetails.note(body, "While an Abicase is in your bag. /sbu guides lists every contact and what they ask for.");
        return body;
    }

    /** From docs/game/guides/accessories.md: without coins first. */
    private List<Element> room() {
        var body = new ArrayList<Element>();
        body.add(Ui.header("minecraft:chest", "Make room in your bag", Element.EMPTY));
        AccessoryDetails.note(body, "A better tier takes the slot of the old one, so do upgrades first.");
        AccessoryDetails.section(body, "Without coins");
        body.add(Ui.row("Elizabeth, account upgrade", "+12"));
        var progress = values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE);
        var dust = progress.collection("Redstone Dust", "Mining");
        int tier = dust.map(PlayerProgress.Collection::tier).orElse(0);
        if (tier < 9) body.add(Ui.row("Redstone Dust " + CollectionProgress.roman(Math.max(2, tier + 1))
                + (tier < 8 ? " to IX" : ""), "+" + DUST + (tier < 8 ? " each" : "")));
        body.add(Ui.row("Redstone Miner", "+4"));
        body.add(Ui.row("Hideonring Shard, up to", "+10"));
        AccessoryDetails.section(body, "With coins");
        body.add(Ui.row("Jacobus, each upgrade", "+2"));
        AccessoryDetails.note(body, "100k, 250k, 500k, 1M, then 500k more each time. The fifth also brings the Jacobus Register, 16 AP.");
        return body;
    }

    @Override
    public List<Action> actions(String id) {
        read();
        if (id.equals(ROOM)) return List.of(way("Jacobus").asMain(), way("Elizabeth"));
        var list = parts.get(id);
        if (list == null) return List.of();
        var step = list.getFirst();
        boolean recomb = step.way() == Way.RECOMB;
        String target = recomb ? AccessoryAdvice.RECOMBOBULATOR : step.target().id();
        String name = step.route() == null && !recomb ? step.line().name() : steps.name(target);
        var actions = new ArrayList<Action>();
        actions.add(Action.local("Wiki", () -> wiki.accept(name)));
        if (step.route() == null && !recomb) return actions;
        if (settings.get(LIST) && (recomb || step.route().offer().isPresent() || step.route().shown() != null)) {
            String text = settings.get(ShoppingList.ITEMS);
            actions.add(Action.local(ShoppingListBook.lists(text, target, name) ? "Take off list" : "Add to list", () ->
                    ShoppingListBook.toggle(settings.get(ShoppingList.ITEMS), target, name, recomb ? list.size() : 1)
                            .ifPresent(next -> settings.set(ShoppingList.ITEMS, next.text()))));
        }
        var buy = recomb ? market(target, name) : step.route().offer().flatMap(offer -> switch (offer.place()) {
            case "Bazaar", "Auction House" -> market(target, name);
            default -> MuseumPanel.leads(offer.place()) ? Optional.of(way(offer.place())) : Optional.empty();
        });
        var craft = recomb ? null : step.route().shown();
        var make = craft == null ? Optional.<Action>empty() : recipe(craft, target);
        boolean making = step.way() != Way.BUY && !recomb;
        (making ? buy : make).ifPresent(actions::add);
        (making ? make : buy).ifPresent(action -> actions.add(action.asMain()));
        return actions;
    }

    private Optional<Action> market(String id, String name) {
        if (steps.routes.npc || !name.matches("[\\w' -]{2,60}")) return Optional.empty();
        boolean bazaar = prices.bazaarBuy(id).isPresent();
        return Optional.of(command("market", bazaar ? "Bazaar" : "Auctions", (bazaar ? "bz " : "ahs ") + name));
    }

    private static Optional<Action> recipe(AccessoryRoutes.Craft craft, String target) {
        if (craft.last().kind() == RecipeKind.NPC_SHOP) {
            String shop = AccessoryRoutes.shop(craft.last());
            return shop.equals("Shop") || !MuseumPanel.leads(shop) ? Optional.empty() : Optional.of(way(shop));
        }
        return Optional.of(command("recipe", "Recipe", "viewrecipe " + target));
    }

    private static Action way(String seller) {
        return command("way", seller.length() <= 14 ? "To " + seller : "Show the way", "sbu area " + seller);
    }

    private static Action command(String id, String label, String command) {
        return Action.command(new MenuButton("accessory_" + id, label, "minecraft:paper", command, MenuButtons.State.NORMAL, false));
    }
}
