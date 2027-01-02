package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MetalPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.Predicate;

/** Display-only filters (#339). Hidden lines still reach every chat subscriber and rule. */
@RegisterFeature(id = "everyday.chat_filter")
public final class ChatFilters implements Feature {
    public record Category(String id, Setting<Boolean> setting, Setting<String> route,
                           List<TextPattern> patterns,
                           Set<String> onlyOn, Set<String> notOn, Set<String> usefulOn, boolean inPreset) {
        boolean active(Settings settings, String island, boolean quiet) {
            return (quiet && inPreset || settings.get(setting))
                    && (onlyOn.isEmpty() || island != null && onlyOn.contains(island))
                    && (island == null || !notOn.contains(island)
                            && !(usefulOn.contains(island) && settings.get(KEEP_USEFUL)));
        }
    }

    /** The kinds most players want gone. The settings screen shows these, the others wait under "more". */
    private static final Set<String> IN_SIGHT = Set.of("lobby_joins", "logins", "warping", "kill_combo",
            "ability_damage", "autopet", "ads");
    public static final Category WARPING = category("warping", true,
            FilterPatterns.WARPING,
            FilterPatterns.SENDING);
    public static final Category PROFILE = category("profile", true,
            FilterPatterns.PROFILE);
    public static final Category ABILITY_DAMAGE = category("ability_damage", false,
            FilterPatterns.ABILITY_DAMAGE);
    public static final Category COOLDOWNS = category("cooldowns", false,
            FilterPatterns.COOLDOWNS);
    public static final Category LOBBY_JOINS = category("lobby_joins", true,
            FilterPatterns.LOBBY_JOINS);
    public static final Category LOGINS = category("logins", false,
            FilterPatterns.LOGINS);
    public static final Category KILL_COMBO = category("kill_combo", true,
            FilterPatterns.KILL_COMBO);

    public static final Category TRANSACTIONS = category("transactions", true, FilterPatterns.TRANSACTIONS);
    public static final Category AUTOPET = category("autopet", false, FilterPatterns.AUTOPET);
    public static final Category HEALS = category("heals", false, FilterPatterns.HEALS);
    public static final Category TELEPORT_PADS = category("teleport_pads", true, FilterPatterns.TELEPORT_PADS);
    public static final Category SHOW_OFF = category("show_off", false, FilterPatterns.SHOW_OFF);
    public static final Category GUILD_EXP = category("guild_exp", true, FilterPatterns.GUILD_EXP);
    public static final Category SKY_MALL = buff("sky_mall", Set.of("gold_mine", "deep_caverns", "dwarven_mines",
            "crystal_hollows", "glacite_mineshafts"), FilterPatterns.SKY_MALL);
    public static final Category ANNOUNCEMENTS = category("announcements", true, FilterPatterns.ANNOUNCEMENTS);
    public static final Category WATCHDOG = category("watchdog", true, FilterPatterns.WATCHDOG);
    public static final Category DEATHS = category("deaths", false,
            Set.of(), Set.of("dungeon"), FilterPatterns.DEATHS);
    public static final Category DUNGEON_CLASS = category("dungeon_class", true,
            Set.of("dungeon"), Set.of(), FilterPatterns.DUNGEON_CLASS);
    public static final Category DUNGEON_NOISE = category("dungeon_noise", false,
            Set.of("dungeon"), Set.of(), FilterPatterns.DUNGEON_NOISE);
    public static final Category ACHIEVEMENTS = category("achievements", false, FilterPatterns.ACHIEVEMENTS);
    public static final Category BLANK_LINES = category("blank_lines", false, FilterPatterns.BLANK_LINES);
    public static final Category ADS = category("ads", false, FilterPatterns.ADS);

    public static final Category SLAYER_QUESTS = category("slayer_quests", false, FilterPatterns.SLAYER_QUESTS);
    public static final Category ORDER_SETUP = category("order_setup", false, FilterPatterns.ORDER_SETUP);
    public static final Category GIFTS = category("gifts", false, GiftPatterns.REWARD, GiftPatterns.STARS, GiftPatterns.UNIQUE,
            GiftPatterns.REFUNDED, GiftPatterns.WRONG);
    public static final Category NPC_TIPS = category("npc_tips", false, FilterPatterns.NPC_TIPS);
    public static final Category BLOCKED_ACTIONS = category("blocked_actions", false, FilterPatterns.BLOCKED_ACTIONS);
    public static final Category SNOW_CANNON = category("snow_cannon", false, FilterPatterns.SNOW_CANNON);
    public static final Category PICKAXE_ABILITY = category("pickaxe_ability", false, FilterPatterns.PICKAXE_ABILITY);
    public static final Category SMALL_NOTICES = category("small_notices", false, FilterPatterns.SMALL_NOTICES);
    public static final Category BURROWS = category("burrows", false, FilterPatterns.BURROWS);
    public static final Category CHEAP_DROPS = category("cheap_drops", false, ChatAlerts.RARE_DROP, FilterPatterns.RARE_CROP);

    public static final Category CHEST_NOTICES = category("chest_notices", false,
            FilterPatterns.UNCOVERED, FilterPatterns.PICKED, FilterPatterns.LOOTED);
    public static final Category TOOL_WARNINGS = category("tool_warnings", false, FilterPatterns.POWER);

    public static final Category METAL = category("metal", false,
            Set.of("crystal_hollows"), Set.of(), FilterPatterns.METAL);
    public static final Category SPADE = category("spade", false, Set.of("hub"), Set.of(), FilterPatterns.SPADE);
    public static final Category RADIO = category("radio", false, FilterPatterns.RADIO);

    public static final Category TREES = category("trees", false,
            Set.of("galatea", "torrhus_canyon"), Set.of(), FilterPatterns.TREES);
    public static final Category HUNTING = category("hunting", false, FilterPatterns.HUNTING);
    public static final Category CAPTURES = category("captures", false,
            Set.of("safari"), Set.of(), FilterPatterns.CAPTURES);
    public static final Category LOOT_SHARE = category("loot_share", false, FilterPatterns.LOOT_SHARE);
    public static final Category LOTTERY = buff("lottery", Set.of("the_park", "galatea", "torrhus_canyon"),
            FilterPatterns.LOTTERY);
    public static final Category HOPPITY = category("hoppity", false, FilterPatterns.EGG_SPAWN);
    public static final Category FACTORY = category("factory", false, FilterPatterns.FACTORY);
    public static final Category SACRIFICES = category("sacrifices", false, FilterPatterns.SACRIFICES);
    public static final Category PARKOUR = category("parkour", false, FilterPatterns.PARKOUR);
    public static final Category EVENT_LEVEL = category("event_level", false, FilterPatterns.EVENT_LEVEL);
    public static final Category NETWORK = category("network", false, FilterPatterns.NETWORK);
    public static final Category REMINDERS = category("reminders", false, FilterPatterns.REMINDERS);
    public static final Category VISITORS = category("visitors", false,
            Set.of("garden"), Set.of(), FilterPatterns.VISITORS);

    public static final List<Category> CATEGORIES = List.of(WARPING, PROFILE, ABILITY_DAMAGE, COOLDOWNS,
            LOBBY_JOINS, LOGINS, KILL_COMBO, TRANSACTIONS, AUTOPET, HEALS, TELEPORT_PADS, SHOW_OFF,
            SLAYER_QUESTS, ORDER_SETUP, GIFTS, NPC_TIPS, BLOCKED_ACTIONS, SNOW_CANNON, PICKAXE_ABILITY, SMALL_NOTICES,
            BURROWS, CHEAP_DROPS, GUILD_EXP,
            SKY_MALL, ANNOUNCEMENTS, WATCHDOG, DEATHS, DUNGEON_CLASS, DUNGEON_NOISE, ACHIEVEMENTS, BLANK_LINES, ADS,
            CHEST_NOTICES, TOOL_WARNINGS, METAL, SPADE, RADIO, TREES, HUNTING, CAPTURES, LOOT_SHARE, LOTTERY,
            HOPPITY, FACTORY, SACRIFICES, PARKOUR, EVENT_LEVEL, NETWORK, REMINDERS, VISITORS);

    public static final Setting<String> PRESET = Setting.choice("everyday.chat_filter.preset", "off", "off", "quiet");
    // Listed in this order: what most players hide, then the rest, then where each kind goes instead.
    public static final Setting<Boolean> LOBBY_JOINS_ON = LOBBY_JOINS.setting();
    public static final Setting<Boolean> LOGINS_ON = LOGINS.setting();
    public static final Setting<Boolean> WARPING_ON = WARPING.setting();
    public static final Setting<Boolean> KILL_COMBO_ON = KILL_COMBO.setting();
    public static final Setting<Boolean> ABILITY_DAMAGE_ON = ABILITY_DAMAGE.setting();
    public static final Setting<Boolean> AUTOPET_ON = AUTOPET.setting();
    public static final Setting<Boolean> ADS_ON = ADS.setting();
    public static final Setting<Boolean> REPEATS_ON = ChatRepeat.ON;
    public static final Setting<Boolean> PROFILE_ON = PROFILE.setting();
    public static final Setting<Boolean> COOLDOWNS_ON = COOLDOWNS.setting();
    public static final Setting<Boolean> TRANSACTIONS_ON = TRANSACTIONS.setting();
    public static final Setting<Boolean> HEALS_ON = HEALS.setting();
    public static final Setting<Boolean> TELEPORT_PADS_ON = TELEPORT_PADS.setting();
    public static final Setting<Boolean> SHOW_OFF_ON = SHOW_OFF.setting();
    public static final Setting<Boolean> GUILD_EXP_ON = GUILD_EXP.setting();
    public static final Setting<Boolean> SKY_MALL_ON = SKY_MALL.setting();
    public static final Setting<Boolean> ANNOUNCEMENTS_ON = ANNOUNCEMENTS.setting();
    public static final Setting<Boolean> WATCHDOG_ON = WATCHDOG.setting();
    public static final Setting<Boolean> DEATHS_ON = DEATHS.setting();
    public static final Setting<Boolean> DUNGEON_CLASS_ON = DUNGEON_CLASS.setting();
    public static final Setting<Boolean> DUNGEON_NOISE_ON = DUNGEON_NOISE.setting();
    public static final Setting<Boolean> ACHIEVEMENTS_ON = ACHIEVEMENTS.setting();
    public static final Setting<Boolean> BLANK_LINES_ON = BLANK_LINES.setting();
    public static final Setting<String> ROUTE_LOBBY_JOINS = LOBBY_JOINS.route();
    public static final Setting<String> ROUTE_LOGINS = LOGINS.route();
    public static final Setting<String> ROUTE_WARPING = WARPING.route();
    public static final Setting<String> ROUTE_KILL_COMBO = KILL_COMBO.route();
    public static final Setting<String> ROUTE_ABILITY_DAMAGE = ABILITY_DAMAGE.route();
    public static final Setting<String> ROUTE_AUTOPET = AUTOPET.route();
    public static final Setting<String> ROUTE_ADS = ADS.route();
    public static final Setting<String> ROUTE_PROFILE = PROFILE.route();
    public static final Setting<String> ROUTE_COOLDOWNS = COOLDOWNS.route();
    public static final Setting<String> ROUTE_TRANSACTIONS = TRANSACTIONS.route();
    public static final Setting<String> ROUTE_HEALS = HEALS.route();
    public static final Setting<String> ROUTE_TELEPORT_PADS = TELEPORT_PADS.route();
    public static final Setting<String> ROUTE_SHOW_OFF = SHOW_OFF.route();
    public static final Setting<String> ROUTE_GUILD_EXP = GUILD_EXP.route();
    public static final Setting<String> ROUTE_SKY_MALL = SKY_MALL.route();
    public static final Setting<String> ROUTE_ANNOUNCEMENTS = ANNOUNCEMENTS.route();
    public static final Setting<String> ROUTE_WATCHDOG = WATCHDOG.route();
    public static final Setting<String> ROUTE_DEATHS = DEATHS.route();
    public static final Setting<String> ROUTE_DUNGEON_CLASS = DUNGEON_CLASS.route();
    public static final Setting<String> ROUTE_DUNGEON_NOISE = DUNGEON_NOISE.route();
    public static final Setting<String> ROUTE_ACHIEVEMENTS = ACHIEVEMENTS.route();
    public static final Setting<String> ROUTE_BLANK_LINES = BLANK_LINES.route();
    public static final Setting<Boolean> SLAYER_QUESTS_ON = SLAYER_QUESTS.setting();
    public static final Setting<Boolean> ORDER_SETUP_ON = ORDER_SETUP.setting();
    public static final Setting<Boolean> GIFTS_ON = GIFTS.setting();
    public static final Setting<Boolean> NPC_TIPS_ON = NPC_TIPS.setting();
    public static final Setting<Boolean> BLOCKED_ACTIONS_ON = BLOCKED_ACTIONS.setting();
    public static final Setting<Boolean> SNOW_CANNON_ON = SNOW_CANNON.setting();
    public static final Setting<Boolean> PICKAXE_ABILITY_ON = PICKAXE_ABILITY.setting();
    public static final Setting<Boolean> SMALL_NOTICES_ON = SMALL_NOTICES.setting();
    public static final Setting<Boolean> BURROWS_ON = BURROWS.setting();
    public static final Setting<Boolean> CHEAP_DROPS_ON = CHEAP_DROPS.setting();
    /** Coins for the whole line, so three cheap ones can stay. */
    public static final Setting<Long> CHEAP_DROPS_BELOW =
            Setting.wholeNumber("everyday.chat_filter.cheap_drops_below", 10_000, 100, 10_000_000).more().onlyIf(CHEAP_DROPS_ON);
    public static final Setting<String> ROUTE_SLAYER_QUESTS = SLAYER_QUESTS.route();
    public static final Setting<String> ROUTE_ORDER_SETUP = ORDER_SETUP.route();
    public static final Setting<String> ROUTE_GIFTS = GIFTS.route();
    public static final Setting<String> ROUTE_NPC_TIPS = NPC_TIPS.route();
    public static final Setting<String> ROUTE_BLOCKED_ACTIONS = BLOCKED_ACTIONS.route();
    public static final Setting<String> ROUTE_SNOW_CANNON = SNOW_CANNON.route();
    public static final Setting<String> ROUTE_PICKAXE_ABILITY = PICKAXE_ABILITY.route();
    public static final Setting<String> ROUTE_SMALL_NOTICES = SMALL_NOTICES.route();
    public static final Setting<String> ROUTE_BURROWS = BURROWS.route();
    public static final Setting<String> ROUTE_CHEAP_DROPS = CHEAP_DROPS.route();
    public static final Setting<Boolean> CHEST_NOTICES_ON = CHEST_NOTICES.setting();
    public static final Setting<Boolean> TOOL_WARNINGS_ON = TOOL_WARNINGS.setting();
    public static final Setting<String> ROUTE_CHEST_NOTICES = CHEST_NOTICES.route();
    public static final Setting<String> ROUTE_TOOL_WARNINGS = TOOL_WARNINGS.route();
    public static final Setting<Boolean> METAL_ON = METAL.setting();
    public static final Setting<Boolean> SPADE_ON = SPADE.setting();
    public static final Setting<String> ROUTE_METAL = METAL.route();
    public static final Setting<String> ROUTE_SPADE = SPADE.route();
    public static final Setting<Boolean> RADIO_ON = RADIO.setting();
    public static final Setting<String> ROUTE_RADIO = RADIO.route();
    public static final Setting<Boolean> TREES_ON = TREES.setting();
    public static final Setting<Boolean> HUNTING_ON = HUNTING.setting();
    public static final Setting<Boolean> CAPTURES_ON = CAPTURES.setting();
    public static final Setting<Boolean> LOOT_SHARE_ON = LOOT_SHARE.setting();
    public static final Setting<Boolean> LOTTERY_ON = LOTTERY.setting();
    public static final Setting<Boolean> HOPPITY_ON = HOPPITY.setting();
    public static final Setting<Boolean> FACTORY_ON = FACTORY.setting();
    public static final Setting<Boolean> SACRIFICES_ON = SACRIFICES.setting();
    public static final Setting<Boolean> PARKOUR_ON = PARKOUR.setting();
    public static final Setting<Boolean> EVENT_LEVEL_ON = EVENT_LEVEL.setting();
    public static final Setting<Boolean> NETWORK_ON = NETWORK.setting();
    public static final Setting<Boolean> REMINDERS_ON = REMINDERS.setting();
    public static final Setting<Boolean> VISITORS_ON = VISITORS.setting();
    /** Sky Mall, Lottery and Beekeeper stay in chat where their buff does something. Off, since Sky Mall was hidden everywhere before. */
    public static final Setting<Boolean> KEEP_USEFUL = Setting.toggle("everyday.chat_filter.keep_useful", false).more();
    public static final Setting<String> ROUTE_TREES = TREES.route();
    public static final Setting<String> ROUTE_HUNTING = HUNTING.route();
    public static final Setting<String> ROUTE_CAPTURES = CAPTURES.route();
    public static final Setting<String> ROUTE_LOOT_SHARE = LOOT_SHARE.route();
    public static final Setting<String> ROUTE_LOTTERY = LOTTERY.route();
    public static final Setting<String> ROUTE_HOPPITY = HOPPITY.route();
    public static final Setting<String> ROUTE_FACTORY = FACTORY.route();
    public static final Setting<String> ROUTE_SACRIFICES = SACRIFICES.route();
    public static final Setting<String> ROUTE_PARKOUR = PARKOUR.route();
    public static final Setting<String> ROUTE_EVENT_LEVEL = EVENT_LEVEL.route();
    public static final Setting<String> ROUTE_NETWORK = NETWORK.route();
    public static final Setting<String> ROUTE_REMINDERS = REMINDERS.route();
    public static final Setting<String> ROUTE_VISITORS = VISITORS.route();
    /** The other kinds that the chat's look and Compact chat hid with switches of their own until 2026-12-28. */
    public static final Setting<Long> REPEATS_WINDOW = ChatRepeat.WINDOW;
    public static final Setting<Boolean> REPEATS_ADJACENT = ChatRepeat.ADJACENT;
    public static final Setting<Boolean> REPEATS_BLANK_LINES = ChatRepeat.BLANK_LINES;
    public static final Setting<Boolean> REPEATS_KEEP_HOVER = ChatRepeat.KEEP_HOVER;
    public static final Setting<Long> REPEATS_MIN_LENGTH = ChatRepeat.MIN_LENGTH;
    public static final Setting<Long> REPEATS_BURST = ChatRepeat.BURST;
    /** Of the reminders that Compact chat puts in one line. */
    public static final Setting<Boolean> STASH_REPEATS =
            Setting.toggle("everyday.chat_filter.stash_repeats", true).more().onlyIf(ChatCompact.STASH);
    public static final Setting<Long> STASH_MIN =
            Setting.wholeNumber("everyday.chat_filter.stash_min", 0, 0, 1_000_000_000).more().onlyIf(ChatCompact.STASH);
    /** Read by the chat's look (ChatStyle in platform), which has the tabs. Only the System tab shows these kinds. */
    public static final Setting<Boolean> TAB_SEPARATORS = systemTab("separators");
    public static final Setting<Boolean> TAB_LOBBY = systemTab("lobby");
    public static final Setting<Boolean> TAB_ABILITY = systemTab("ability");
    public static final Setting<Boolean> TAB_ADS = systemTab("ads");
    public static final Setting<Boolean> TAB_SKY_MALL = systemTab("sky_mall");
    public static final Setting<Boolean> TAB_SACKS = systemTab("sacks");
    public static final Setting<Boolean> TAB_TRAVEL = systemTab("travel");
    public static final Setting<Boolean> TAB_PRESENCE = systemTab("presence");
    public static final Setting<Boolean> HUD = Setting.toggle("everyday.chat_filter.hud", false).more();

    public static final Setting<Long> ROUTE_LINE_SECONDS =
            Setting.wholeNumber("everyday.chat_filter.route_line_seconds", 3, 1, 10);
    public static final Setting<Long> ROUTE_TOAST_SECONDS =
            Setting.wholeNumber("everyday.chat_filter.route_toast_seconds", 4, 1, 15);

    private static final AcrossWarps<FilterCounts> COUNTS = new AcrossWarps<>(FilterCounts::new);
    public static final ValueKey<Long> ROUTED = ValueKey.of("chat_filter.routed", Long.class);
    public static final ValueKey<String> LAST_ROUTE = ValueKey.of("chat_filter.last_route", String.class);
    public static final ValueKey<Long> HIDDEN = ValueKey.of("chat_filter.hidden", Long.class);
    public static final ValueKey<Long> ACTIVE = ValueKey.of("chat_filter.active", Long.class);
    public static final ValueKey<String> LAST_CATEGORY = ValueKey.of("chat_filter.last_category", String.class);
    public static final ValueKey<String> LAST_LINE = ValueKey.of("chat_filter.last_line", String.class);

    private static final ValueKey<String> VISITOR_NAMES = ValueKey.of("garden.visitor_names", String.class);
    private static final AcrossWarps<Set<String>> REMINDED = new AcrossWarps<>(HashSet::new);

    private String island;
    private Subscription card;
    private long pickupUntil = Long.MIN_VALUE;

    private static Setting<Boolean> systemTab(String kind) {
        return Setting.toggle("everyday.chat_filter.tab_" + kind, true).more();
    }

    private static Category category(String id, boolean preset, TextPattern... patterns) {
        return category(id, preset, Set.of(), Set.of(), patterns);
    }

    /** A daily buff, with the islands where it does something. */
    private static Category buff(String id, Set<String> usefulOn, TextPattern... patterns) {
        return category(id, false, Set.of(), Set.of(), usefulOn, patterns);
    }

    private static Category category(String id, boolean preset, Set<String> onlyOn, Set<String> notOn,
                                     TextPattern... patterns) {
        return category(id, preset, onlyOn, notOn, Set.of(), patterns);
    }

    private static Category category(String id, boolean preset, Set<String> onlyOn, Set<String> notOn,
                                     Set<String> usefulOn, TextPattern... patterns) {
        Setting<Boolean> hide = Setting.toggle("everyday.chat_filter." + id, false);
        return new Category(id, IN_SIGHT.contains(id) ? hide.main() : hide.more(),
                Setting.choice("everyday.chat_filter.route_" + id, "hide", "hide", "action_bar", "toast").more(),
                List.of(patterns),
                onlyOn, notOn, usefulOn, preset);
    }

    @Override
    public void activate(FeatureContext context) {
        Settings settings = context.service(Settings.class);
        Values values = context.service(Values.class);
        island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        context.own(values.observe(SkyblockValues.ISLAND, next -> {
            island = Islands.id(next.orElse(""));
            pickupUntil = Long.MIN_VALUE;
        }));
        context.own(settings.onChange(METAL_ON, ignored -> pickupUntil = Long.MIN_VALUE));
        var clock = context.service(InstantSource.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        FilterCounts counts = COUNTS.of(values);
        RouteDesk desk = new RouteDesk(context.service(InstantSource.class), (category, delivery) -> {
            if (delivery.destination().equals("action_bar")) {
                alerts.asked(delivery.text(), settings.get(ROUTE_LINE_SECONDS));
            } else {
                // The game centres a banner line with spaces.
                alerts.toast(label(category), delivery.text().strip().replaceAll("\\s{2,}", " "), settings.get(ROUTE_TOAST_SECONDS));
            }
            triggers.fire(ROUTED.id(), Map.of("category", category, "destination", delivery.destination(),
                    "line", delivery.text()));
        });
        context.scheduler().every(5, desk::flush);
        Prices prices = context.service(Prices.class);
        Party party = context.service(Party.class);
        RadioSignal radio = new RadioSignal();
        FilterMemory memory = new FilterMemory(REMINDED.of(values));
        memory.waiting(values.get(VISITOR_NAMES).orElse(""), clock.millis());
        context.own(values.observe(VISITOR_NAMES, names -> memory.waiting(names.orElse(""), clock.millis())));
        class Session implements ChatFilter.Filter {
            private Category last;

            @Override
            public ChatFilter.Decision decide(String line) {
                boolean pickup = pickupUntil != Long.MIN_VALUE && clock.millis() <= pickupUntil
                        && MetalPatterns.PICKUP.compiled().matcher(line).matches();
                pickupUntil = Long.MIN_VALUE;
                // Read with the category off too, so switching it on does not lose the current state.
                boolean radioDropped = radio.dropped(line);
                long now = clock.millis();
                var follows = memory.match(line, settings, island, settings.get(PRESET).equals("quiet"), now);
                var hit = pickup ? Optional.of(METAL) : follows.or(() -> match(line, settings, island,
                        drop -> cheap(drop, prices, settings.get(CHEAP_DROPS_BELOW))));
                if (hit.isEmpty() || hit.get() == BLANK_LINES && follows.isEmpty()) return ChatFilter.Decision.KEEP;
                Category category = hit.get();
                if (category == ADS && wroteIt(line, party.localName().orElse(""))) return ChatFilter.Decision.KEEP;
                if (category == RADIO && radioDropped || memory.news(category, line, now)) return ChatFilter.Decision.KEEP;
                if (category == METAL && !pickup) pickupUntil = now + 1000;
                counts.hide(category.id(), line);
                last = category;
                String destination = settings.get(category.route());
                // The prompt names nothing. Routed, it would take the place of the find it belongs to.
                if (!destination.equals("hide") && !pickup && !memory.silent()) {
                    counts.route(destination);
                    desk.route(category.id(), destination, line);
                }
                return ChatFilter.Decision.HIDE;
            }

            @Override
            public Optional<ChatFilter.Kind> kind(String line) {
                Category category = last;
                return Optional.of(new ChatFilter.Kind(label(category.id()), () -> showAgain(category, settings)));
            }
        }
        context.own(context.service(ChatFilter.class).add(context.featureId(), new Session()));
        ChatRepeat.join(context);
        // Last, so that every feature that folds a block still sees where it begins and ends.
        context.own(context.service(ChatFilter.class).addLast(context.featureId(), ChatFilter.Filter.named(
                new ChatFilter.Kind(label(BLANK_LINES.id()), () -> showAgain(BLANK_LINES, settings)), line -> {
            if (match(line, settings, island).filter(BLANK_LINES::equals).isEmpty()) return ChatFilter.Decision.KEEP;
            counts.hide(BLANK_LINES.id(), line);
            String destination = settings.get(BLANK_LINES.route());
            if (!destination.equals("hide")) {
                counts.route(destination);
                desk.route(BLANK_LINES.id(), destination, line);
            }
            return ChatFilter.Decision.HIDE;
        })));

        var routed = context.own(values.publish(ROUTED));
        var lastRoute = context.own(values.publish(LAST_ROUTE));
        var hidden = context.own(values.publish(HIDDEN));
        var active = context.own(values.publish(ACTIVE));
        var lastCategory = context.own(values.publish(LAST_CATEGORY));
        var lastLine = context.own(values.publish(LAST_LINE));
        Map<String, ValuePublisher<Long>> publishers = new HashMap<>();
        for (Category category : CATEGORIES) {
            var key = ValueKey.of("chat_filter.hidden_" + category.id(), Long.class);
            publishers.put(category.id(), context.own(values.publish(key)));
        }
        counts.again();
        context.scheduler().every(20, () -> {
            // Settings and gates can change even if no chat arrived.
            boolean quiet = settings.get(PRESET).equals("quiet");
            long enabled = 0;
            for (Category category : CATEGORIES) {
                if (category.active(settings, island, quiet)) enabled++;
            }
            if (values.get(ACTIVE).orElse(-1L) != enabled) active.set(enabled);
            if (!counts.takeDirty()) return;
            publishers.forEach((id, publisher) -> {
                long count = counts.hidden(id);
                if (count > 0) publisher.set(count);
            });
            lastCategory.set(counts.lastCategory());
            lastLine.set(counts.lastLine());
            hidden.set(counts.total());
            routed.set(counts.routed());
            if (counts.lastRoute() != null) lastRoute.set(counts.lastRoute());
        });

        Hud hud = context.service(Hud.class);
        showCard(hud, settings.get(HUD));
        context.own(() -> showCard(hud, false));
        context.own(settings.onChange(HUD, enabled -> showCard(hud, enabled)));
    }

    /** Only what has a price for this profile, and never a pet. */
    private static boolean cheap(String line, Prices prices, long limit) {
        var crop = FilterPatterns.RARE_CROP.compiled().matcher(line);
        String item;
        long count = 1;
        if (crop.matches()) {
            item = crop.group("item");
        } else {
            var match = ChatAlerts.RARE_DROP.compiled().matcher(line);
            if (!match.matches() || match.group("kind").startsWith("PET")) return false;
            item = match.group("item") != null ? match.group("item") : match.group("ditem");
            for (String name : new String[] {"count", "xcount", "dcount"}) {
                if (match.group(name) != null) count = Long.parseLong(match.group(name).replace(",", ""));
            }
        }
        var worth = prices.idForName(item.strip()).map(prices::worthOf).orElse(OptionalDouble.empty());
        return worth.isPresent() && worth.getAsDouble() * count < limit;
    }

    private static String label(String category) {
        return Character.toUpperCase(category.charAt(0)) + category.substring(1).replace('_', ' ');
    }

    /** The quiet preset hides several kinds at once: the others stay hidden by their own switches. */
    static void showAgain(Category category, Settings settings) {
        if (category.inPreset() && settings.get(PRESET).equals("quiet")) {
            for (Category other : CATEGORIES) {
                if (other.inPreset()) settings.set(other.setting(), true);
            }
            settings.set(PRESET, "off");
        }
        settings.set(category.setting(), false);
    }

    /** Hiding the player's own message would look as if it had never been sent. */
    static boolean wroteIt(String line, String self) {
        String sender = line.substring(0, line.indexOf(": ")).replaceFirst(" ♲$", "");
        return !self.isEmpty() && sender.substring(sender.lastIndexOf(' ') + 1).equalsIgnoreCase(self);
    }

    static Optional<Category> match(String line, Settings settings, String island) {
        return match(line, settings, island, drop -> false);
    }

    static Optional<Category> match(String line, Settings settings, String island, Predicate<String> cheap) {
        boolean quiet = settings.get(PRESET).equals("quiet");
        for (Category category : CATEGORIES) {
            if (!category.active(settings, island, quiet)) continue;
            for (TextPattern pattern : category.patterns()) {
                if (pattern.anchor().isPresent() && !line.contains(pattern.anchor().get())) continue;
                if (!pattern.compiled().matcher(line).matches()) continue;
                if (category == CHEAP_DROPS && !cheap.test(line)) continue;
                if (category == METAL && line.startsWith("You found Scavenged ")) continue;
                // The generic teleport cooldown group also includes the blocked-spade line.
                if (category == COOLDOWNS && SPADE.active(settings, island, quiet)
                        && FilterPatterns.SPADE.compiled().matcher(line).matches()) return Optional.of(SPADE);
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }

    private void showCard(Hud hud, boolean enabled) {
        if (card != null) card.close();
        card = enabled ? hud.add(HudWidget.builder("everyday.chat_filter").name("Chat filter")
                .placement(Placement.screen(Anchor.BOTTOM_LEFT, 4, -88)).rows(2).show(Show.WHEN_ACTIVE)
                .activity(HIDDEN).content(ChatFilters::content)
                .preview(HIDDEN, 42L).preview(LAST_CATEGORY, "transactions").build()) : null;
    }

    static Element content(ValueReader values) {
        var count = values.get(HIDDEN);
        if (count.isEmpty()) return Element.EMPTY;
        return Ui.card(Ui.row("Hidden", count.get() + (count.get() == 1 ? " line" : " lines")),
                Ui.row("Last", values.get(LAST_CATEGORY).orElse("").replace('_', ' ')));
    }
}
