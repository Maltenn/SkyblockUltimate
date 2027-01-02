package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

@RegisterFeature(id = "dungeons.rare_rewards", islands = {"dungeon", "dungeon_hub"})
public final class RareRewards implements Feature {
    private static final String PREFIX = "dungeons.rare_rewards.";
    public static final Setting<String> OWN = Setting.choice(PREFIX + "own", "notice", "notice", "line", "off");
    public static final Setting<String> PARTY = Setting.choice(PREFIX + "party", "line", "line", "off");
    public static final Setting<Long> MIN_VALUE = Setting.wholeNumber(PREFIX + "min_value", 5_000_000, 0, 10_000_000_000L);
    /** Which chest rewards of other players stay in the chat. The player's own always do. */
    public static final Setting<String> OTHERS = Setting.choice(PREFIX + "others", "rare", "rare", "all", "none");
    public static final Setting<Long> OTHERS_VALUE = Setting.wholeNumber(PREFIX + "others_value", 50_000_000, 0, 10_000_000_000L).onlyIf(OTHERS, "rare");
    public static final Setting<String> ITEMS = Setting.text(PREFIX + "items", RareRewardList.DEFAULTS);
    public static final Setting<Boolean> SHOW_VALUE = Setting.toggle(PREFIX + "show_value", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);

    public static final ValueKey<Long> SESSION = ValueKey.of("dungeon.rare_rewards_session", Long.class);
    public static final ValueKey<String> LAST = ValueKey.of("dungeon.rare_reward_last", String.class);
    public static final ValueKey<Long> VALUE = ValueKey.of("dungeon.rare_reward_value_session", Long.class);
    private static final Id REWARD = Id.of("dungeon.rare_reward");

    private final RewardWindow window = new RewardWindow();
    /** The session's totals: every island change starts the feature again. */
    private static final class Kept {
        RewardBook book = new RewardBook();
        String profile = "";
    }

    /** Ticks the claimed item may take to reach the inventory, where the Collection log sees it. */
    static final int ARRIVES = 10;
    private static final Setting<Boolean> ENABLED = Setting.toggle("dungeons.rare_rewards.enabled", true);
    private static final AcrossWarps<Kept> KEPT = new AcrossWarps<>(Kept::new);
    private Kept kept;
    private RewardBook book;
    private RareRewardList list;
    private InstantSource clock;
    private Settings settings;
    private Alerts alerts;
    private OneVoice voice;
    private Scheduler scheduler;
    private Prices prices;
    private Triggers triggers;
    private ValuePublisher<Long> session;
    private ValuePublisher<String> last;
    private ValuePublisher<Long> value;
    private String floor = "";
    private Subscription plain;
    private Subscription expiry;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        voice = OneVoice.of(context);
        scheduler = context.scheduler();
        prices = context.service(Prices.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        session = context.own(values.publish(SESSION));
        last = context.own(values.publish(LAST));
        value = context.own(values.publish(VALUE));
        kept = KEPT.of(values);
        book = kept.book;
        values.get(SkyblockValues.PROFILE_ID).ifPresent(this::identify);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(this::identify)));
        context.own(() -> {
            if (!settings.get(ENABLED)) kept.book = new RewardBook();
        });
        if (book.total() > 0) publish();
        list = new RareRewardList(settings.get(ITEMS));
        context.own(settings.onChange(ITEMS, items -> list = new RareRewardList(items)));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own(triggers.listen(Id.of("dungeon.run_finished"), fields -> {
            if (Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("dungeon")) {
                floor = fields.getOrDefault("floor", "").toString();
            }
        }));

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), RareRewardPatterns.OWN,
                m -> reward(m.group("item"), "", window.tier(clock.millis()), true)));
        context.own(chat.on(context.featureId(), RareRewardPatterns.PARTY,
                m -> announced(context, m.group("item"), m.group("player"), m.group("tier"))));
        context.own(context.service(ChatFilter.class).add(context.featureId(), line -> hides(context, line)
                ? ChatFilter.Decision.HIDE : ChatFilter.Decision.KEEP));
        context.own((Subscription) this::reset);
        var state = context.service(SkyblockState.class);
        context.on(MenuChanged.class, event -> menu(context, state));
        menu(context, state);
    }

    private void reset() {
        floor = "";
        book.clearRecent();
        window.reset();
        stopListening();
    }

    private void publish() {
        last.set(book.last());
        value.set(book.coins());
        session.set(book.total());
    }

    private void identify(String id) {
        if (!kept.profile.isEmpty() && !kept.profile.equals(id)) {
            book = kept.book = new RewardBook();
            last.clear();
            value.clear();
            session.clear();
        }
        kept.profile = id;
    }

    private void stopListening() {
        if (plain != null) plain.close();
        if (expiry != null) expiry.close();
        plain = null;
        expiry = null;
    }

    private void menu(FeatureContext context, SkyblockState state) {
        long now = clock.millis();
        window.menu(state.menu().map(Menu::title).orElse(""), now);
        if (window.tier(now).isEmpty()) {
            stopListening();
        } else if (plain == null) {
            plain = context.service(ChatPatterns.class).on(context.featureId(), RareRewardPatterns.PLAIN, m -> {
                String tier = window.tier(clock.millis());
                if (!tier.isEmpty()) reward(m.group("item"), "", tier, false);
            });
        }
        // Tick speed can drift. The handler checks wall time even before cleanup runs.
        if (plain != null && expiry == null) {
            expiry = context.scheduler().every(60, () -> {
                if (window.tier(clock.millis()).isEmpty()) stopListening();
            });
        }
    }

    /** The announcement names whoever opened the chest, which can be you. */
    private void announced(FeatureContext context, String item, String player, String tier) {
        boolean self = context.service(Party.class).localName().filter(player::equalsIgnoreCase).isPresent();
        if (self && !book.accept(item, false, 0, clock.millis())) return;
        reward(item, self ? "" : player, tier, true);
    }

    private boolean hides(FeatureContext context, String line) {
        if (settings.get(OTHERS).equals("all") || !line.contains("RARE REWARD!")) return false;
        var m = RareRewardPatterns.PARTY.compiled().matcher(line);
        return m.matches() && context.service(Party.class).localName().filter(m.group("player")::equalsIgnoreCase).isEmpty()
                && !worthKnowing(m.group("item"));
    }

    /** Somebody else's drop that is news to everyone. Without a market price only the best known ones are. */
    private boolean worthKnowing(String item) {
        if (settings.get(OTHERS).equals("none")) return false;
        String id = itemId(item);
        OptionalDouble worth = id.isEmpty() || prices.valuation() == Valuation.NPC ? OptionalDouble.empty() : prices.worthOf(id);
        return worth.isPresent() ? worth.getAsDouble() >= settings.get(OTHERS_VALUE) : RareRewardList.GREAT.rare(item, worth, 0);
    }

    private void reward(String item, String player, String tier, boolean flagged) {
        boolean own = player.isEmpty();
        String id = itemId(item);
        OptionalDouble worth = id.isEmpty() ? OptionalDouble.empty() : prices.worthOf(id);
        if (!flagged && !list.rare(item, worth, settings.get(MIN_VALUE))) return;
        long coins = Math.round(worth.orElse(0));
        if (!book.accept(item, own, coins, clock.millis())) return;
        if (own) {
            publish();
        }
        int count = book.count(item);
        triggers.fire(REWARD, Map.of("item", item, "item_id", id, "tier", tier, "floor", floor,
                "player", player, "own", own, "flagged", flagged, "value", coins, "count_session", (long) count));

        String mode = settings.get(own ? OWN : PARTY);
        if (mode.equals("off") || !own && !settings.get(OTHERS).equals("all") && !worthKnowing(item)) return;
        String text = own ? item + (tier.isEmpty() ? "" : " · " + tier) : player + " · " + item + (tier.isEmpty() ? "" : " · " + tier);
        if (settings.get(SHOW_VALUE) && worth.isPresent()) {
            text += " · " + ChestProfitCard.number(worth.getAsDouble());
        }
        if (own && count > 1) text += " · " + ordinal(count) + " this session";
        String words = text;
        Runnable alert = () -> {
            if (mode.equals("line")) {
                alerts.line(words, 3);
            } else {
                alerts.notice(id.isEmpty() ? "minecraft:chest" : id, words, 3);
                if (settings.get(SOUND)) alerts.sound(Alerts.Sound.RARE);
            }
        };
        // A first one may get the banner of the Collection log.
        if (own) voice.unlessTold(scheduler, OneVoice.drop(item), ARRIVES, alert);
        else alert.run();
    }

    private String itemId(String item) {
        var bookName = ChestProfitPatterns.BOOK.compiled().matcher(item);
        if (!bookName.matches()) return prices.idForName(item).orElse("");
        int level = Roman.parse(bookName.group("level")).orElse(0);
        return level == 0 ? "" : ProductNames.book(bookName.group("name"), level);
    }

    private static String ordinal(int count) {
        if (count % 100 >= 11 && count % 100 <= 13) return count + "th";
        return count + switch (count % 10) {
            case 1 -> "st";
            case 2 -> "nd";
            case 3 -> "rd";
            default -> "th";
        };
    }
}
