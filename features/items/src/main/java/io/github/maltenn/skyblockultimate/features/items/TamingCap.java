package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PetInfo;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.PetSkills;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Supplier;
import java.util.regex.Matcher;

/** The pets George still wants for the Taming cap: which you have, and the cheapest way to the others. */
final class TamingCap {
    /** Source: SkyHanni GeorgeHelper.kt reads the wanted pets from this button. */
    private static final int SLOT = 41;
    private static final int MAX = 60;
    private static final int FIRST = 50;
    /** George keeps the pet, so a trained one is not offered as a spare. */
    private static final int SPARE_LEVEL = 30;

    record Wanted(String name, Rarity tier) {
        String type() {
            return PetSkills.typeOf(name);
        }

        String label() {
            String rarity = tier.name();
            return rarity.charAt(0) + rarity.substring(1).toLowerCase(Locale.ROOT) + " " + name;
        }
    }

    private record Row(Wanted pet, PetRoute route, String need) {
        double order() {
            return route.coins().orElse(Double.MAX_VALUE);
        }
    }

    private static final ValueKey<Boolean> ZOO = ValueKey.of("event.traveling_zoo.active", Boolean.class);
    private static final ValueKey<String> ZOO_PET = ValueKey.of("event.traveling_zoo.pet", String.class);
    private record Inputs(List<SkyblockItem> carried, long version, Valuation valuation, CraftAccess.Inputs access,
                          String zooPet) {}
    private final Values values;
    private Inputs inputs;
    private List<Row> planned;
    private Element card;
    private KatTable table;
    private long tableVersion;

    private final Settings settings;
    private final Prices prices;
    private final Recipes recipes;
    private final Trackers trackers;
    private final Tracker tracker;
    private final Supplier<List<SkyblockItem>> inventory;
    private final MenuPanels panels;
    private final Id owner;
    private Subscription hover;
    private boolean identified;
    /** Spare pets by page of the Pets menu, as price keys. */
    private final Map<String, Set<String>> pages = new TreeMap<>();
    private List<Wanted> wanted = List.of();
    private List<String> lastLore = List.of();
    private List<Wanted> lastPets = List.of();
    /** Taming levels the XP already pays for, 0 when unknown. */
    private int earned;
    private int cap;

    TamingCap(FeatureContext context, Supplier<List<SkyblockItem>> inventory) {
        this.inventory = inventory;
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        recipes = context.service(Recipes.class);
        trackers = context.service(Trackers.class);
        tracker = trackers.tracker(context.featureId());
        ProgressReading.READING.join(context);
        panels = context.service(MenuPanels.class);
        owner = context.featureId();
        values = context.service(Values.class);
        context.own(values.observe(PlayerProgress.VALUE, ignored -> panels.refresh()));
        context.on(PricesUpdated.class, ignored -> inputs = null);
        identify(values.get(SkyblockValues.PROFILE_ID).isPresent());
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.isPresent())));
        context.on(ProfileChanged.class, e -> {
            if (e.previous().isPresent()) identify(false);
        });
        context.on(MenuChanged.class, e -> e.menu().ifPresent(this::read));
        context.own(panels.add(owner, this::panel));
        context.own(() -> {
            if (hover != null) hover.close();
        });
        context.own(settings.onChange(GeorgeSale.TAMING, ignored -> {
            hovering();
            panels.refresh();
        }));
    }

    private void identify(boolean known) {
        inputs = null;
        if (identified || !known) {
            pages.clear();
            wanted = List.of();
            earned = cap = 0;
        }
        identified = known;
        if (!known) {
            hovering();
            return;
        }
        if (pages.isEmpty()) tracker.label("spare_pets").ifPresent(this::loadPages);
        if (wanted.isEmpty()) wanted = parse(List.of(tracker.label("wanted_pets").orElse("").split("\\|")));
        if (earned == 0) tracker.label("taming").ifPresent(this::loadLevels);
        save();
    }

    private void loadPages(String label) {
        for (String page : label.split("\\|")) {
            int split = page.indexOf('=');
            if (split > 0 && pages.size() < 30) pages.put(page.substring(0, split),
                    new TreeSet<>(List.of(page.substring(split + 1).split(","))));
        }
    }

    private void loadLevels(String label) {
        String[] f = label.split("/");
        try {
            int savedEarned = Integer.parseInt(f[0]);
            int savedCap = f.length == 2 ? Integer.parseInt(f[1]) : 0;
            if (savedCap >= FIRST && savedEarned >= savedCap && savedEarned <= MAX) {
                earned = savedEarned;
                cap = savedCap;
            }
        } catch (NumberFormatException damaged) {
            // Read again from Your Skills.
        }
    }

    /** Menus ask no hover card of us until there is something to say. */
    private void hovering() {
        boolean wants = waiting() > 0 && settings.get(GeorgeSale.TAMING);
        if (wants == (hover != null)) return;
        if (wants) {
            hover = panels.addHover(owner, this::hover);
        } else {
            hover.close();
            hover = null;
        }
    }

    private void save() {
        inputs = null;
        hovering();
        if (!identified) return;
        var text = new ArrayList<String>();
        pages.forEach((page, pets) -> text.add(page + "=" + String.join(",", pets)));
        tracker.setLabel("spare_pets", String.join("|", text));
        tracker.setLabel("wanted_pets", String.join("|", wanted.stream().map(Wanted::label).toList()));
        tracker.setLabel("taming", earned + "/" + cap);
    }

    private static List<Wanted> parse(List<String> lines) {
        var pets = new ArrayList<Wanted>();
        for (String line : lines) {
            Matcher match = GeorgePatterns.WANTED.compiled().matcher(line);
            if (!match.matches()) continue;
            Rarity.parse(match.group("rarity").toUpperCase(Locale.ROOT)).ifPresent(tier -> {
                var pet = new Wanted(match.group("pet").strip(), tier);
                if (!pets.contains(pet) && pets.size() < MAX - FIRST) pets.add(pet);
            });
        }
        return List.copyOf(pets);
    }

    private List<Wanted> fromButton(MenuItem button) {
        if (!lastLore.equals(button.lore())) {
            lastLore = button.lore();
            lastPets = parse(lastLore);
        }
        return lastPets;
    }

    private void read(Menu menu) {
        if (GeorgeOffer.matches(menu)) {
            var button = menu.item(SLOT);
            if (button.isEmpty()) return;
            var next = fromButton(button.get());
            if (next.isEmpty() || next.equals(wanted)) return;
            wanted = next;
            // Ten pets lift the cap from 50 to 60, one level each.
            if (earned > 0) {
                cap = MAX - next.size();
                if (earned < cap) earned = cap;
            }
            save();
        } else if (menu.type().equals("your_skills")) {
            for (var item : menu.items()) if (skill(item)) return;
        }
    }

    private boolean skill(MenuItem item) {
        var name = GeorgePatterns.TAMING.compiled().matcher(item.name());
        if (!name.matches()) return false;
        int level = level(name.group("level"));
        long xp = -1;
        boolean capped = false;
        for (String line : item.lore()) {
            var progress = GeorgePatterns.TAMING_XP.compiled().matcher(line);
            if (progress.matches()) xp = parseXp(progress.group("xp"));
            capped |= GeorgePatterns.TAMING_CAP.compiled().matcher(line).matches();
        }
        int next = 0;
        if (capped && level >= FIRST && level < MAX && xp >= 0) {
            next = level;
            while (next < MAX && xp >= cost(next + 1)) xp -= cost(++next);
        }
        int nextCap = next == 0 ? 0 : level;
        if (next != earned || nextCap != cap) {
            earned = next;
            cap = nextCap;
            save();
        }
        return true;
    }

    private static int level(String text) {
        return Character.isDigit(text.charAt(0)) ? Integer.parseInt(text) : FactoryRead.parseRoman(text);
    }

    private static long parseXp(String text) {
        try {
            return Long.parseLong(text.replaceFirst("\\..*", "").replace(",", ""));
        } catch (NumberFormatException tooLong) {
            return -1;
        }
    }

    /** XP for one level above 50, the same for every skill that goes to 60. */
    static long cost(int level) {
        return 4_300_000 + 300_000L * (level - FIRST - 1);
    }

    int waiting() {
        return Math.max(0, earned - cap);
    }

    private void remember(MenuContents contents, Menu menu) {
        var match = GeorgePatterns.PETS_PAGE.compiled().matcher(menu.title());
        // A search shows a pet twice under another page number.
        if (!match.matches() || contents.items().isEmpty()) return;
        String page = match.group("page") != null ? match.group("page") + "/" + match.group("pages")
                : match.group("tail") != null ? match.group("tail") + "/" + match.group("tails") : "1/1";
        String count = page.substring(page.indexOf('/'));
        var spare = new TreeSet<String>();
        for (var item : contents.items()) item.pet().filter(TamingCap::spare).ifPresent(pet -> spare.add(key(pet)));
        boolean changed = pages.keySet().removeIf(old -> !old.endsWith(count));
        if (!spare.equals(spare.isEmpty() ? pages.getOrDefault(page, Set.of()) : pages.get(page))) {
            if (spare.isEmpty()) pages.remove(page);
            else pages.put(page, spare);
            changed = true;
        }
        if (changed) save();
    }

    private static boolean spare(PetInfo pet) {
        return Double.isFinite(pet.exp()) && pet.exp() >= 0
                && new PetLeveling(pet.type(), pet.tier()).levelAt(pet.exp()).level() <= SPARE_LEVEL;
    }

    private static String key(PetInfo pet) {
        return pet.type() + ";" + pet.tier().ordinal();
    }

    private List<Row> rows() {
        String zooPet = values.get(ZOO).orElse(false) ? values.get(ZOO_PET).map(PetSkills::typeOf).orElse("") : "";
        var next = new Inputs(inventory.get(), recipes.version(), prices.valuation(), CraftAccess.Inputs.read(values), zooPet);
        if (next.equals(inputs)) return planned;
        if (table == null || tableVersion != next.version) {
            table = KatTable.of(recipes.byKind(RecipeKind.KAT_UPGRADE));
            tableVersion = next.version;
        }
        var search = new PetRoute.Search(prices, recipes, table, next.access.build(trackers), Long.MAX_VALUE, Long.MAX_VALUE);
        var spare = new HashSet<String>();
        pages.values().forEach(spare::addAll);
        for (var item : next.carried) item.pet().filter(TamingCap::spare).ifPresent(pet -> spare.add(key(pet)));
        var rows = new ArrayList<Row>();
        // Reserve exact copies before any other request can take or upgrade them.
        var order = Comparator.comparing((Wanted pet) -> !spare.contains(pet.type() + ";" + pet.tier.ordinal()))
                .thenComparing(Wanted::tier, Comparator.reverseOrder());
        for (var pet : wanted.stream().sorted(order).toList()) {
            String type = pet.type();
            var route = search.forGeorge(type, pet.tier(), spare, zooPet);
            if (route.owned()) spare.remove(type + ";" + route.start().ordinal());
            rows.add(new Row(pet, route, route.coins().isEmpty() && next.valuation == Valuation.NPC
                    ? search.missing(type, pet.tier()) : ""));
        }
        rows.sort(Comparator.comparingDouble(Row::order));
        inputs = next;
        planned = rows;
        card = null;
        return planned;
    }

    private String source(Wanted pet) {
        for (int i = pet.tier.ordinal(); i <= Rarity.MYTHIC.ordinal(); i++) {
            for (var recipe : recipes.producing(pet.type() + ";" + i)) {
                if (recipe.kind() != RecipeKind.NPC_SHOP || recipe.where().isEmpty()) continue;
                String shop = recipe.where().get();
                return shop.contains("(Rift NPC)") ? "Rift" : shop.replace(" (NPC)", "");
            }
        }
        return "no price";
    }

    private String price(Row row) {
        var route = row.route;
        if (route.coins().isEmpty()) return source(row.pet);
        String tier = route.start() == row.pet.tier ? "" : Part.name(route.start().name()) + " ";
        if (route.ready()) return ("have " + tier).strip();
        String way = switch (route.source()) {
            case CRAFT -> "Craft ";
            case NPC -> "Shop ";
            case OWN -> "Own ";
            case BUY -> "";
        };
        return way + tier + Format.coins(route.coins().getAsDouble())
                + (route.kat() == 0 ? "" : " · Kat ×" + route.kat() + ", " + KatPlan.duration(route.time()));
    }

    private Element panel(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        if (menu == null) return Element.EMPTY;
        if (menu.type().equals("pets")) {
            remember(contents, menu);
            return Element.EMPTY;
        }
        if (!settings.get(GeorgeSale.TAMING) || !GeorgeOffer.matches(menu) || wanted.isEmpty()
                || menu.item(SLOT).filter(item -> fromButton(item).equals(wanted)).isEmpty()) return Element.EMPTY;
        var rows = rows();
        if (card != null) return card;
        var lines = new ArrayList<Element>();
        if (waiting() > 0) lines.add(Ui.row("Levels waiting", Integer.toString(waiting()), Tone.SUCCESS));
        for (var row : rows) {
            if (!row.need.isEmpty()) {
                lines.add(Ui.line(row.pet.label()));
                lines.add(Ui.hint("Needs " + row.need));
                continue;
            }
            var route = row.route;
            lines.add(Ui.row(row.pet.label(), price(row), route.ready() ? Tone.SUCCESS
                    : route.coins().isEmpty() ? Tone.WARNING : Tone.NEUTRAL));
        }
        total(lines, rows);
        card = Ui.card(Ui.header("Taming cap", Ui.value(MAX - rows.size() + "/" + MAX)), lines);
        return card;
    }

    /** What the levels already earned cost, then all of them. */
    private void total(List<Element> lines, List<Row> rows) {
        int waiting = waiting();
        if (waiting > 1 && waiting < rows.size()) lines.add(sum("Cheapest " + waiting, rows.subList(0, waiting)));
        if (rows.size() > 1) lines.add(sum("All " + rows.size(), rows));
    }

    private static Element sum(String label, List<Row> rows) {
        double coins = rows.stream().mapToDouble(row -> row.route.coins().orElse(0)).sum();
        boolean unknown = rows.stream().anyMatch(row -> row.route.coins().isEmpty());
        if (unknown && coins == 0) return Ui.row(label, "no price");
        Duration time = rows.stream().map(row -> row.route.time()).reduce(Duration.ZERO, Duration::plus);
        return Ui.row(label, Format.coins(coins) + (unknown ? "+" : "")
                + (time.isZero() ? "" : " · Kat " + KatPlan.duration(time)));
    }

    private Element hover(Menu menu, MenuItem hovered, boolean shift) {
        if (!settings.get(GeorgeSale.TAMING) || !menu.type().equals("your_skills") || waiting() == 0
                || !GeorgePatterns.TAMING.compiled().matcher(hovered.name()).matches()) return Element.EMPTY;
        var lines = new ArrayList<Element>();
        lines.add(Ui.row("Levels waiting", Integer.toString(waiting()), Tone.SUCCESS));
        if (wanted.isEmpty()) lines.add(Ui.hint("See George for the pets"));
        else total(lines, rows());
        return Ui.card(Ui.header("Taming cap", Ui.value(cap + "/" + MAX)), lines);
    }
}
