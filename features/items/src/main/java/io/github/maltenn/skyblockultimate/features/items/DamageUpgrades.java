package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.StorageStock;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.ProgressReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.DamageInput.Accessories.Climb;
import io.github.maltenn.skyblockultimate.features.items.DamageModel.Style;
import io.github.maltenn.skyblockultimate.features.items.DamagePets.Pet;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * {@code /sbu damage}: everything that would raise the player's damage, whatever part of the game it comes from, the
 * most for the coins first, and in a view of its own everything that keeps them alive. It only remembers what the player opens and wears anyway and works nothing out before
 * somebody asks.
 */
@RegisterFeature(id = "items.damage")
public final class DamageUpgrades implements Feature {
    private static final String AUTO = "auto";
    /** Nobody buys more accessories in one go. */
    private static final int MOST_CLIMBS = 150;
    public static final Setting<String> STYLE = Setting.choice("items.damage.style", AUTO,
            AUTO, "melee", "arrows", "ability");
    public static final Setting<String> TARGET = Setting.choice("items.damage.target", DamageTarget.ANYTHING.id(), 
            DamageTarget.ids().toArray(String[]::new));
    private static final ValueKey<AttributeLevels> ATTRIBUTES = ValueKey.of("foraging.attr_table", AttributeLevels.class);
    private static final ValueKey<Long> POINTS = ValueKey.of("accessory.tuning_points", Long.class);
    private static final ValueKey<String> TUNING = ValueKey.of("accessory.tuning", String.class);
    private static final ValueKey<Long> CATACOMBS = ValueKey.of("dungeons.catacombs_level", Long.class);
    private static final List<String> SKILLS = List.of("combat", "foraging", "enchanting", "alchemy", "hunting", "mining", "fishing",
            "farming", "carpentry");
    private static final Setting<Boolean> READS_ATTRIBUTES = Setting.toggle("foraging.attributes.enabled", true);
    private static final Setting<Boolean> READS_POWERS = Setting.toggle("items.power_stones.enabled", true);
    private static final String ATTRIBUTE_MENU = "Open every page of the Attribute Menu";
    static final String TURN_ON = "Turn on Attribute levels in /sbu settings";

    /** What the player last fought with. Farming in between changes nothing. */
    private static final class Gear {
        private SkyblockItem weapon;
        private List<SkyblockItem> armor = List.of();
        private PetReading pet;
        private Rarity tier;
        private final Map<String, List<Pet>> pages = new TreeMap<>();
        private String pageCount = "";
        private Pet active;
        private Menu read;
    }

    private static final Kept<Gear> GEAR = new Kept<>(Gear::new);

    private Values values;
    private Settings settings;
    private Prices prices;
    private ItemUpgrades upgrades;
    private SkyblockState game;
    private InstantSource clock;
    private Tracker tracker;
    private Tracker stones;
    private Gear gear;
    private final Map<String, Boolean> weapons = new HashMap<>();
    /** {@code null} until it was seen: nothing worn is an answer too. */
    private Map<Integer, SkyblockItem> worn;
    /** The last pet anybody named since the warp. */
    private PetReading named;
    private Map<Integer, SkyblockItem> inventory = Map.of();
    private long version;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        game = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        var trackers = context.service(Trackers.class);
        tracker = trackers.tracker(context.featureId());
        stones = trackers.tracker(Id.of("items.power_stones"));
        EquipmentReading.READING.join(context);
        ProgressReading.READING.join(context);
        AccessoryStore.READING.join(context);
        StorageReading.READING.join(context);
        gear = GEAR.open(context);
        context.on(WornSnapshot.class, event -> {
            worn = event.slots();
            armor();
        });
        context.on(InventorySnapshot.class, event -> inventory = event.slots());
        context.own(values.observe(SkyblockValues.HELD_ITEM, item -> item.ifPresent(this::held)));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            gear = GEAR.of(values);
            version++;
            // What is worn, held and out can come before the profile is known, and comes no second time.
            armor();
            if (named != null) pet(named);
            values.get(SkyblockValues.HELD_ITEM).ifPresent(this::held);
            game.menu().ifPresent(this::read);
        }));
        context.on(MenuChanged.class, event -> {
            if (event.contentsArrived()) event.menu().ifPresent(this::read);
        });
        context.on(PetReading.class, this::pet);
        context.own(context.service(MenuPanels.class).add(context.featureId(), contents -> {
            pets(contents);
            return Element.EMPTY;
        }));
        context.on(PricesUpdated.class, event -> version++);
        for (var key : List.of(ATTRIBUTES, WornFacts.Gear.KEY, StorageStock.STOCK, KeptItems.WARDROBE)) context.own(values.observe(key, seen -> version++));
        for (var setting : List.of(STYLE, TARGET)) context.own(settings.onChange(setting, changed -> version++));
        var page = new DamagePage(this, settings, prices);
        var pages = context.service(RankedPages.class);
        context.own(context.service(ModCommands.class).add(context.featureId(), "damage", new ModCommands.Command() {
            @Override
            public String run(String input) {
                if (!alive(input)) choose(input);
                page.begin(alive(input));
                return pages.open(page) ? "" : "Only in the game";
            }

            @Override
            public List<String> suggest(String typed) {
                return words();
            }
        }));
    }

    /** {@code /sbu damage alive}: the page with the view for staying alive open. */
    private static boolean alive(String input) {
        return List.of("alive", "stay alive", "survive", "health", "defense", "ehp").contains(input.strip().toLowerCase(Locale.ROOT));
    }

    private static List<String> words() {
        var words = new ArrayList<String>();
        for (var target : DamageTarget.values()) words.add(target.label.toLowerCase(Locale.ROOT));
        words.addAll(List.of("auto", "melee", "arrows", "abilities", "alive"));
        return words;
    }

    /** {@code /sbu damage voidgloom}: the page for that fight. */
    private void choose(String input) {
        String word = input.strip().toLowerCase(Locale.ROOT);
        if (word.isEmpty()) return;
        for (var target : DamageTarget.values()) {
            if (word.equals(target.label.toLowerCase(Locale.ROOT)) || word.equals(target.id())) {
                settings.set(TARGET, target.id());
                return;
            }
        }
        if (word.equals("abilities") || word.equals("mage")) word = "ability";
        if (word.equals("bow")) word = "arrows";
        if (!STYLE.choices().contains(word)) throw new IllegalArgumentException("Type one of: " + String.join(", ", words()));
        settings.set(STYLE, word);
    }

    long version() {
        return version + AccessoryStore.of(values).map(AccessoryStore::version).orElse(0L);
    }

    private void held(SkyblockItem item) {
        // Counters on a tool change it with every hit: what it is for is read once.
        Boolean fights = weapons.get(item.id());
        if (fights == null) {
            if (weapons.size() >= 200) weapons.clear();
            weapons.put(item.id(), fights = DamageInput.weapon(item));
        }
        if (!fights || item.equals(gear.weapon)) return;
        gear.weapon = item;
        version++;
    }

    private void armor() {
        if (worn == null) return;
        var pieces = new ArrayList<SkyblockItem>();
        for (int slot = 39; slot >= 36; slot--) {
            var piece = worn.get(slot);
            if (piece != null && DamageInput.fights(piece)) pieces.add(piece);
        }
        // Farming armor is not taken for the set of a player who fights in another.
        if (pieces.equals(gear.armor) || pieces.isEmpty() && worn.values().stream().anyMatch(piece -> !piece.id().isEmpty())) return;
        gear.armor = List.copyOf(pieces);
        version++;
    }

    private void pet(PetReading seen) {
        named = seen;
        if (!seen.dismissed() && seen.level() <= 0) return;
        var tier = seen.rarity();
        // Chat and the Pets menu name a pet without its rarity, the tab list with it.
        if (tier == null && gear.pet != null && seen.name().equals(gear.pet.name())) tier = gear.tier;
        if (gear.pet != null && seen.name().equals(gear.pet.name()) && seen.level() == gear.pet.level() && tier == gear.tier) return;
        if (gear.pet == null || !seen.name().equals(gear.pet.name()) || seen.dismissed()) gear.active = null;
        gear.pet = seen;
        gear.tier = tier;
        version++;
    }

    /** The pet that is out, empty when nobody said which or how rare it is. */
    private Optional<Pet> out() {
        var seen = gear.pet;
        if (seen == null) return Optional.empty();
        if (seen.dismissed()) return Optional.of(Pet.NONE);
        var plain = Pet.named(seen.name(), gear.tier == null ? Rarity.COMMON : gear.tier, seen.level());
        var mine = owned();
        var matches = mine.orElse(List.of()).stream().filter(pet -> pet.type().equals(plain.type()))
                .filter(pet -> gear.tier == null || pet.effective() == gear.tier || pet.tier() == gear.tier).toList();
        var exact = matches.stream().filter(pet -> pet.level() == seen.level()).toList();
        if (!exact.isEmpty()) matches = exact;
        // An active flag can distinguish even two identical levels and rarities.
        if (gear.active != null && matches.contains(gear.active)) matches = List.of(gear.active);
        if (matches.size() == 1) {
            Pet pet = matches.getFirst();
            return Optional.of(new Pet(pet.type(), pet.tier(), seen.level(), pet.item()));
        }
        if (!matches.isEmpty() && matches.stream().map(Pet::effective).distinct().count() == 1) {
            return Optional.of(new Pet(plain.type(), matches.getFirst().effective(), seen.level()));
        }
        return gear.tier != null || mine.isPresent() && !DamagePets.matters(plain.type()) ? Optional.of(plain) : Optional.empty();
    }

    /** Keep distinct copies, including pets whose only useful stat comes from an item. */
    private void pets(MenuContents contents) {
        var menu = contents.menu().orElse(null);
        // A search shows any pets on any page.
        if (menu == null || menu == gear.read || !menu.type().equals("pets") || menu.title().contains("\"")
                || values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        gear.read = menu;
        int end = menu.title().indexOf(')');
        String count = end > 0 ? menu.title().substring(menu.title().indexOf('/') + 1, end) : "1";
        if (!count.equals(gear.pageCount)) gear.pages.clear();
        gear.pageCount = count;
        var page = new ArrayList<Pet>();
        var previous = gear.active;
        if (gear.pages.getOrDefault(menu.title(), List.of()).stream().anyMatch(pet -> pet.equals(previous))) gear.active = null;
        for (var stack : contents.items()) stack.pet().ifPresent(info -> {
            int level = info.level().orElseGet(() -> PetScore.Copy.of(info, false).level());
            var pet = new Pet(info.type(), info.tier(), level, info.heldItem().orElse(""));
            page.add(pet);
            if (info.active().orElse(false)) {
                pet(PetReading.identity(pet.name(), level, false));
                gear.tier = pet.effective();
                gear.active = pet;
            }
        });
        if (!java.util.Objects.equals(previous, gear.active)) version++;
        gear.pages.put(menu.title(), page);
        var all = new ArrayList<Pet>();
        gear.pages.values().forEach(all::addAll);
        if (!count.equals(Integer.toString(gear.pages.size()))) {
            var read = all.stream().map(Pet::type).collect(Collectors.toSet());
            owned().orElse(List.of()).stream().filter(pet -> !read.contains(pet.type())).forEach(all::add);
        }
        String label = all.stream().map(Pet::encode).distinct().sorted().collect(Collectors.joining(","));
        if (label.equals(tracker.label("pets").orElse(null))) return;
        tracker.setLabel("pets", label);
        version++;
    }

    private Optional<List<Pet>> owned() {
        return tracker.label("pets").map(text -> java.util.Arrays.stream(text.split(",")).flatMap(pet -> Pet.decode(pet).stream()).toList());
    }

    /** The tab list writes {@code 1.2B}. */
    static double coins(String text) {
        String plain = text.strip().replace(",", "").toLowerCase(Locale.ROOT);
        if (!plain.matches("\\d{1,15}(\\.\\d+)?[kmb]?")) return 0;
        double times = switch (plain.charAt(plain.length() - 1)) {
            case 'k' -> 1e3;
            case 'm' -> 1e6;
            case 'b' -> 1e9;
            default -> 1;
        };
        return times * Double.parseDouble(plain.replaceAll("[kmb]", ""));
    }

    /** Power Stones keeps this book. While it is off somebody else has to. */
    private void powers(Menu menu) {
        if (settings.get(READS_POWERS)) return;
        PowerStoneReading.read(menu).ifPresent(page -> {
            var book = PowerStoneBook.decode(stones.label("book").orElse(""));
            book.apply(page, values.get(PowerStones.MP).orElse(-1L));
            stones.setLabel("book", book.encode());
            version++;
        });
    }

    private void read(Menu menu) {
        // It would be saved for the profile of before.
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        powers(menu);
        if (menu.type().equals("equipment_and_stats") || DamageStats.BREAKDOWN.compiled().matcher(menu.title()).matches()) {
            totals(menu);
        } else {
            EssenceShop.read(game, menu).ifPresent(shop -> perks(shop, menu));
        }
    }

    /** The stats menu says what gear, pet, skills, powers and all the rest come to. */
    private void totals(Menu menu) {
        var held = values.get(SkyblockValues.HELD_ITEM);
        // Dungeons raise every stat, the Rift has its own, and a Terminator divides the Crit Chance.
        if (InFight.dungeon(values) || values.get(SkyblockValues.ISLAND).map(Islands::id).filter("the_rift"::equals).isPresent()
                || held.filter(item -> DamageGear.plain(item.id()).equals("TERMINATOR")).isPresent()) return;
        var totals = DamageStats.read(menu);
        if (totals.isEmpty() || worn == null) return;
        var pieces = new ArrayList<SkyblockItem>();
        for (int slot = 36; slot <= 39; slot++) if (worn.get(slot) != null) pieces.add(worn.get(slot));
        held.ifPresent(pieces::add);
        tracker.setLabel("body", DamageStats.body(totals.get(), pieces, clock.millis(),
                out().map(Pet::encode).orElse("")).encode());
        version++;
    }

    private void perks(EssenceShop shop, Menu menu) {
        var levels = new TreeMap<>(levels(tracker.label("essence").orElse("")));
        var before = Map.copyOf(levels);
        for (var perk : DamagePlan.PERKS) {
            if (!perk.essence().equals(shop.type())) continue;
            boolean there = menu.items().stream().anyMatch(item -> item.name().startsWith(perk.name()));
            if (!there) continue;
            var open = shop.perks().stream().filter(tile -> tile.name().startsWith(perk.name())).findFirst();
            // A tile without a price has every tier.
            if (open.isEmpty()) levels.put(perk.name(), EssencePerks.load().tiers(perk.essence(), perk.name()).size());
            else if (open.get().known()) levels.put(perk.name(), open.get().next() - 1);
        }
        if (levels.equals(before)) return;
        var out = new StringBuilder();
        levels.forEach((name, level) -> out.append(name).append('=').append(level).append(';'));
        tracker.setLabel("essence", out.toString());
        version++;
    }

    static Map<String, Integer> levels(String text) {
        var levels = new HashMap<String, Integer>();
        for (String part : text.split(";")) {
            int cut = part.indexOf('=');
            if (cut <= 0) continue;
            try {
                levels.put(part.substring(0, cut), Math.clamp(Integer.parseInt(part.substring(cut + 1)), 0, 100));
            } catch (NumberFormatException damaged) {
                // The next look at the shop brings it back.
            }
        }
        return levels;
    }

    /** {@code 34 Strength, 20 Crit Damage}. */
    static Map<String, Integer> tuning(String text) {
        var points = new HashMap<String, Integer>();
        for (String part : text.split(", ")) {
            int cut = part.indexOf(' ');
            if (cut <= 0) continue;
            try {
                points.merge(DamageStats.key(part.substring(cut + 1)), Integer.parseInt(part.substring(0, cut)), Integer::sum);
            } catch (NumberFormatException damaged) {
                return Map.of();
            }
        }
        return points;
    }

    DamageInput input() {
        var weapon = weapon();
        var equipment = values.get(WornFacts.Gear.KEY).filter(seen -> seen.unread() == 0).map(WornFacts.Gear::pieces);
        var skills = new HashMap<String, Long>();
        for (String skill : SKILLS) {
            values.get(ValueKey.of("skill." + skill + ".level", Long.class)).ifPresent(level -> skills.put(skill, level));
        }
        String style = settings.get(STYLE);
        Style fights = style.equals(AUTO) ? DamageInput.style(weapon) : Style.valueOf(style.toUpperCase(Locale.ROOT));
        int catacombs = values.get(CATACOMBS).map(Long::intValue)
                .orElseGet(() -> gear.armor.stream().flatMapToInt(piece -> ReforgeJobs.cata(piece).stream()).max().orElse(0));
        return new DamageInput(weapon, gear.armor, equipment,
                tracker.label("body").flatMap(DamageStats.Body::decode), values.get(ATTRIBUTES), skills,
                levels(tracker.label("essence").orElse("")), accessories(), tuning(values.get(TUNING).orElse("")),
                values.get(POINTS).orElse(0L), fights, DamageTarget.of(settings.get(TARGET)), Math.max(0, catacombs),
                new DamageInput.Pets(out(), owned(), coins(values.get(SkyblockValues.BANK).orElse(""))), home());
    }

    /** What the player has besides what they fight with. */
    private Set<String> home() {
        var ids = new HashSet<String>();
        inventory.values().forEach(item -> ids.add(DamageGear.plain(item.id())));
        values.get(StorageStock.STOCK).ifPresent(stock -> stock.pages().forEach(page ->
                page.entries().forEach(entry -> ids.add(DamageGear.plain(entry.priceKey())))));
        values.get(KeptItems.WARDROBE).ifPresent(kept -> kept.items().forEach(item -> ids.add(DamageGear.plain(item.id()))));
        return ids;
    }

    boolean attributes() {
        return settings.get(READS_ATTRIBUTES);
    }

    /** What to open next. A menu that nobody reads while its feature is off is not asked for. */
    List<String> unread(DamageInput player) {
        var out = new ArrayList<>(player.unread());
        if (!attributes() && out.remove(ATTRIBUTE_MENU)) out.add(TURN_ON);
        return out;
    }

    private DamageInput.Accessories accessories() {
        return new DamageInput.Accessories(values.get(PowerStones.MP).orElse(0L), values.get(PowerStones.SELECTED).orElse(""),
                PowerStoneBook.decode(stones.label("book").orElse("")), climbs());
    }

    private List<Climb> climbs() {
        var steps = AccessoryStore.of(values).map(AccessoryStore::steps).orElse(null);
        if (steps == null) return List.of();
        return steps.ranked.stream().filter(step -> step.state() != AccessoryNeed.State.MISSING).limit(MOST_CLIMBS).map(step -> {
            boolean recomb = step.way() == AccessorySteps.Way.RECOMB;
            String name = ShoppingListBook.name(prices, step.target().id());
            return new Climb(step.target().id(), recomb ? name + " recombobulated" : name, step.gain(), step.coins(), step.needsSlot());
        }).toList();
    }

    /** What was last fought with, else the strongest weapon in the hotbar. */
    private SkyblockItem weapon() {
        if (gear.weapon != null) return gear.weapon;
        var found = new ArrayList<SkyblockItem>();
        for (int slot = 0; slot < 9; slot++) {
            var item = inventory.get(slot);
            if (item != null && DamageInput.swings(item)) found.add(item);
        }
        return found.stream().max(Comparator.<SkyblockItem, Boolean>comparing(DamageInput::weapon)
                .thenComparingDouble(item -> DamageStats.full(item).getOrDefault("damage", 0.0))).orElse(null);
    }

    DamagePlan plan(DamageInput input) {
        return DamagePlan.of(input, prices, upgrades, UpgradeAudit.mining(values), this::slayer);
    }

    /** Empty until the stats menu said how much Health the player has. */
    Optional<DamagePlan> alive(DamageInput input) {
        return DamagePlan.alive(input, prices, upgrades, UpgradeAudit.mining(values), this::slayer);
    }

    private long slayer(String name) {
        return values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE)
                .slayer(name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1)).orElse(-1);
    }

    long purse() {
        return values.get(SkyblockValues.PURSE).orElse(0L);
    }

    long now() {
        return clock.millis();
    }
}
