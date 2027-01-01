package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ActivityMenu;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers.Place;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Activity;
import io.github.maltenn.skyblockultimate.api.skyblock.Doing;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileSwitch;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * What the player is doing, so that the mod shows what helps with it and no more ({@link Doing}). It listens to what
 * nearly everything has in common, such as XP, logs and a rod in the water. What only one feature hears of, a honeyhive
 * looted or a commission moving on, that feature says itself. A key opens the menu to pick instead.
 */
@RegisterFeature(id = "everyday.activity")
public final class DoingNow implements Feature, ModCommands.Command {
    private static final String ID = "everyday.activity";
    public static final Setting<Boolean> DETECT = Setting.toggle(ID + ".detect", true);
    public static final Setting<Boolean> REST = Setting.toggle(ID + ".rest", true);
    public static final Setting<Boolean> PROFIT = Setting.toggle(ID + ".profit", true);

    static final long MINUTE = 60_000;
    /** Before that one good drop makes a wild hourly rate, so the card says the coins themselves. */
    static final long ENOUGH_MINUTES = 10;
    /** Cutting and breaking there is building. */
    private static final Set<String> HOMES = Set.of("private_island", "garden", "dungeon", "kuudra", "");
    private static final Set<String> SPADES = Set.of("ANCESTRAL_SPADE", "ARCHAIC_SPADE", "DEIFIC_SPADE");

    /** The counters of {@link Earnings#SOURCES}, by name, that belong to each. */
    private static final Map<Activity, List<String>> EARN = new EnumMap<>(Map.of(
            Activity.COMMISSIONS, List.of("Ores", "Gemstones", "Treasure chests", "Corpses", "Fossils", "Crystal Nucleus", "Dark Monoliths"),
            Activity.MINING, List.of("Ores", "Gemstones", "Treasure chests", "Corpses", "Fossils", "Crystal Nucleus", "Dark Monoliths"),
            Activity.TREES, List.of("Wood", "Tree Gifts"),
            Activity.CRITTERS, List.of("Shards"),
            Activity.FARMING, List.of("Crops", "Pests", "Visitors"),
            Activity.FISHING, List.of("Fishing"),
            Activity.COMBAT, List.of("Slayer", "Dragons", "Ghosts", "Ender Nodes"),
            Activity.DIANA, List.of("Diana"),
            Activity.DUNGEONS, List.of("Dungeon chests")));

    /** Where it is done, the best place first. */
    private static final Map<Activity, List<Place>> WHERE = Map.of(
            Activity.COMMISSIONS, List.of(Place.FORGE), Activity.MINING, List.of(Place.FORGE),
            Activity.TREES, List.of(Place.GALATEA, Place.PARK), Activity.HIVES, List.of(Place.TORRHUS),
            Activity.CRITTERS, List.of(Place.GALATEA), Activity.FARMING, List.of(Place.GARDEN),
            Activity.DIANA, List.of(Place.HUB), Activity.QUESTS, List.of(Place.PARK),
            Activity.DUNGEONS, List.of(Place.DUNGEON_HUB));
    private static final Map<Place, String> WARPS = Map.of(Place.FORGE, "forge", Place.GALATEA, "galatea", Place.PARK, "park",
            Place.TORRHUS, "torrhus", Place.GARDEN, "garden", Place.HUB, "hub", Place.DUNGEON_HUB, "dungeon_hub");

    record Card(Activity activity, long coins, long minutes) {
        long hourly() {
            return coins * 60 / Math.max(1, minutes);
        }

        Element draw(boolean details) {
            String coinsNow = Format.shortNumber(coins);
            return Ui.card(Ui.header(activity.title(), Ui.key(minutes < ENOUGH_MINUTES ? "+" + coinsNow
                    : Format.shortNumber(hourly()) + "/h")),
                    details ? List.of(Ui.row("Profit", coinsNow), Ui.row("Time", minutes + "m")) : List.of());
        }
    }

    static final ValueKey<Card> CARD = ValueKey.of("player.doing_card", Card.class);

    /** What wakes the card. Its minutes go on while the player stands still, and brought it back for 10 seconds each time. */
    record Earned(Activity activity, long coins) {}

    static final ValueKey<Earned> EARNED = ValueKey.of("player.doing_earned", Earned.class);

    /** One stretch of the same activity, over warps. */
    private static final class Stint {
        private Activity activity;
        private long from;
        /** What its counters said then. */
        private double base;
        /** The pick the player was told about. */
        private Activity told;
    }

    private static final Kept<Stint> STINT = new Kept<>(Stint::new);

    private Values values;
    private Settings settings;
    private Doing doing;
    private Alerts alerts;
    private HelpOffers.Handle help;
    private ActivityMenu menu;
    private PlayerPosition player;
    private InstantSource clock;
    private ValuePublisher<Card> card;
    private ValuePublisher<Earned> earned;
    private final Map<Activity, List<Counter>> counters = new EnumMap<>(Activity.class);
    private boolean cast;
    /** Another profile: its counters arrive after its name. */
    private boolean anew;

    private record Counter(Tracker tracker, Earnings.Source source) {
        double coins() {
            return tracker.session(source.counter()) - (source.costs() == null ? 0 : tracker.session(source.costs()));
        }
    }

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        menu = context.service(ActivityMenu.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        help = context.own(context.service(HelpOffers.class).open(context.featureId()));
        card = context.own(values.publish(CARD));
        earned = context.own(values.publish(EARNED));
        doing = context.service(Doing.class);
        STINT.open(context);
        var trackers = context.service(Trackers.class);
        counters.clear();
        EARN.forEach((activity, names) -> {
            var list = new ArrayList<Counter>();
            for (var source : Earnings.SOURCES) {
                if (names.contains(source.name())) list.add(new Counter(trackers.tracker(Id.of(source.tracker())), source));
            }
            counters.put(activity, list);
        });
        counters.values().stream().flatMap(List::stream).map(Counter::tracker).distinct().forEach(tracker ->
                context.own(tracker.onReset(() -> {
                    begin(STINT.of(values), doing.now().orElse(null));
                    earn();
                })));
        ProfileSwitch.on(context, () -> anew = true);
        var handle = context.own(doing.follow());
        Runnable apply = () -> handle.set(settings.get(DETECT), settings.get(REST));
        apply.run();
        for (var setting : List.of(DETECT, REST)) context.own(settings.onChange(setting, ignored -> apply.run()));
        context.own(settings.onChange(PROFIT, ignored -> earn()));
        handle.arrived(island());
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> handle.arrived(island())));
        context.own(doing.onChange(this::changed));
        context.on(SkillXpGained.class, this::xp);
        context.on(BlockMined.class, mined -> {
            if (wood(mined.block()) && !HOMES.contains(island())) doing.did(Activity.TREES, .35);
        });
        context.on(ItemUsed.class, used -> {
            if (used.item().id().endsWith("HOTSPOT_RADAR")) doing.did(Activity.FISHING, Doing.SURE);
            if (SPADES.contains(used.item().id()) && island().equals("hub")) doing.did(Activity.DIANA, Doing.LIKELY);
        });
        context.on(FeatureKeyPressed.class, key -> {
            if (key.feature().equals(context.featureId())) menu.open();
        });
        context.own(context.service(ModCommands.class).add(context.featureId(), "doing", this));
        context.scheduler().every(20, this::second);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("hud." + ID)
                .placement(Placement.below(Id.of("everyday.coin_tracker"), 4))
                .content(v -> v.get(CARD).map(c -> c.draw(v.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .activity(EARNED).preview(CARD, new Card(Activity.TREES, 640_000, 32)).build()));
        changed();
    }

    private String island() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private static boolean wood(String block) {
        return block.endsWith("_log") || block.endsWith("_wood") || block.endsWith("_stem") || block.endsWith("mangrove_roots");
    }

    private void xp(SkillXpGained xp) {
        String island = island();
        if (island.equals("private_island") || !(xp.gained() > 0)) return;
        switch (xp.skill()) {
            case "Farming" -> doing.did(Activity.FARMING, .35);
            case "Mining" -> doing.did(Activity.MINING, .25);
            case "Foraging" -> doing.did(Activity.TREES, .35);
            case "Fishing" -> doing.did(Activity.FISHING, .6);
            case "Hunting" -> doing.did(Activity.CRITTERS, .5);
            // On the Garden these are pests.
            case "Combat" -> doing.did(island.equals("garden") ? Activity.FARMING : Activity.COMBAT, .35);
            default -> { }
        }
    }

    private void second() {
        String island = island();
        if (island.equals("dungeon")) doing.did(Activity.DUNGEONS, Doing.SURE);
        boolean out = player.bobber().isPresent();
        if (!island.equals("private_island") && !island.isEmpty()) {
            if (out) doing.did(Activity.FISHING, cast ? .12 : .4);
            // Looking for a place to fish.
            else if (values.get(SkyblockValues.HELD_ITEM).filter(item -> item.type().startsWith("FISHING ")).isPresent()) {
                doing.did(Activity.FISHING, .06);
            }
        }
        cast = out;
        if (anew) {
            anew = false;
            begin(STINT.of(values), doing.now().orElse(null));
        }
        earn();
    }

    private void changed() {
        var stint = STINT.of(values);
        var now = doing.now().orElse(null);
        // Commissions and the ore between them fill the same counters: that goes on.
        if (now != null && stint.activity != null && EARN.containsKey(now) && EARN.get(now).equals(EARN.get(stint.activity))) {
            stint.activity = now;
        } else if (now != stint.activity) begin(stint, now);
        var picked = doing.picked().orElse(null);
        if (picked != stint.told) {
            stint.told = picked;
            help.clear();
            if (picked != null) alerts.urgent(picked.title(), 2);
            if (picked != null && !picked.usual(island())) offer(picked);
        }
        earn();
    }

    /** It is done somewhere else: the way there, for one press. */
    private void offer(Activity picked) {
        var access = values.get(SkyblockValues.WARP_ACCESS);
        var places = WHERE.getOrDefault(picked, List.of());
        // One that is known to be open, else the last: that one opens first.
        var place = places.stream().filter(p -> access.flatMap(a -> a.unlocked(WARPS.get(p))).orElse(false)).findFirst()
                .or(() -> places.isEmpty() ? Optional.empty() : Optional.of(places.getLast()));
        if (place.isEmpty() || !access.flatMap(a -> a.unlocked(WARPS.get(place.get()))).orElse(true)) return;
        help.set(new HelpOffers.Warp(place.get()), picked.title() + " · not on this island", 60_000);
    }

    private void begin(Stint stint, Activity activity) {
        stint.activity = activity;
        stint.from = clock.millis();
        stint.base = coins(activity);
    }

    private double coins(Activity activity) {
        double sum = 0;
        for (var counter : counters.getOrDefault(activity, List.of())) sum += counter.coins();
        return sum;
    }

    private void earn() {
        var stint = STINT.of(values);
        // Below zero while bait and other costs are ahead of the catch.
        double coins = coins(stint.activity) - stint.base;
        long time = clock.millis() - stint.from;
        if (stint.activity == null || !settings.get(PROFIT) || coins < 1 || time < MINUTE) {
            card.clear();
            earned.clear();
        } else {
            card.set(new Card(stint.activity, Math.round(coins), time / MINUTE));
            earned.set(new Earned(stint.activity, Math.round(coins)));
        }
    }

    @Override
    public String run(String input) {
        if (input.isBlank()) {
            menu.open();
            return "";
        }
        if (input.strip().equalsIgnoreCase("auto")) {
            doing.pick(Optional.empty());
            return "Shows what fits what you do";
        }
        var activity = Activity.of(input).orElseThrow(() ->
                new IllegalArgumentException("Say what you are doing, like /sbu doing trees or /sbu doing auto"));
        doing.pick(Optional.of(activity));
        return "";
    }

    @Override
    public List<String> suggest(String typed) {
        return Stream.concat(Stream.of("auto"), Arrays.stream(Activity.values()).map(Activity::id)).toList();
    }
}
