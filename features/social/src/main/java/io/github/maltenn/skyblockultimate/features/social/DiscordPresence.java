package io.github.maltenn.skyblockultimate.features.social;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.presence.PresenceActivity;
import io.github.maltenn.skyblockultimate.api.presence.PresenceStatus;
import io.github.maltenn.skyblockultimate.api.presence.RichPresence;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

/** Opt-in desktop status. No chat or game output. */
@RegisterFeature(id = "social.discord", enabledByDefault = false)
public final class DiscordPresence implements Feature {
    private static final String PREFIX = "social.discord.";
    private static final String[] LINES = {"island", "activity", "area", "held", "purse", "bits", "level", "custom", "none"};
    public static final Setting<String> DETAILS = Setting.choice(PREFIX + "details", "island", LINES);
    public static final Setting<String> STATE = Setting.choice(PREFIX + "state", "activity", LINES);
    public static final Setting<String> CUSTOM_DETAILS = Setting.text(PREFIX + "custom_details", "").onlyIf(DETAILS, "custom");
    public static final Setting<String> CUSTOM_STATE = Setting.text(PREFIX + "custom_state", "").onlyIf(STATE, "custom");
    public static final Setting<String> PRIVACY = Setting.choice(PREFIX + "privacy", "normal",
            "normal", "no_coins", "no_location", "streamer");
    public static final Setting<String> TIMER = Setting.choice(PREFIX + "timer", "session", "session", "island", "off");
    public static final Setting<Boolean> AWAY = Setting.toggle(PREFIX + "away", true);
    public static final Setting<Boolean> SKYCRYPT = Setting.toggle(PREFIX + "skycrypt", false).onlyIfNot(PRIVACY, "streamer");
    public static final Setting<String> APP_ID = Setting.text(PREFIX + "app_id", "");
    /** Its value comes only once that feature runs, which can be after this one. The switch is there from the start. */
    private static final Setting<Boolean> STREAMER_MODE = Setting.toggle("everyday.streamer_mode.enabled", false);
    private static final Pattern ACCOUNT = Pattern.compile("[A-Za-z0-9_]{1,16}");
    static final ValueKey<String> STATUS = ValueKey.of("social.discord_status", String.class);
    static final ValueKey<Boolean> CONNECTED = ValueKey.of("social.discord_connected", Boolean.class);
    private static final ValueKey<String> FLOOR = ValueKey.of("dungeon.floor", String.class);
    private static final ValueKey<String> BOSS = ValueKey.of("slayer.boss", String.class);
    private static final ValueKey<String> CROP = ValueKey.of("garden.crop", String.class);
    private static final ValueKey<Long> MILESTONE = ValueKey.of("garden.milestone.tier", Long.class);
    private static final ValueKey<String> STACKING = ValueKey.of("items.held_stacking_enchant", String.class);
    private static final ValueKey<Long> STACKED = ValueKey.of("items.held_stacking_count", Long.class);

    // A lobby can deactivate and recreate the feature. Retain only the last arrival per client.
    private record Arrival(String island, long session, long time) {}
    private static final Map<RichPresence, Arrival> ARRIVALS = new WeakHashMap<>();
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private RichPresence presence;
    private RichPresence.Handle handle;
    private PlayerPosition position;
    private AwayClock away;
    private Party party;
    private PresenceActivity applied;
    private ValuePublisher<String> status;
    private ValuePublisher<Boolean> connected;

    @Override public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        presence = context.service(RichPresence.class);
        position = context.service(PlayerPosition.class);
        away = new AwayClock(seconds());
        party = context.service(Party.class);
        applied = activity();
        handle = context.own(presence.show(applied));
        status = context.own(values.publish(STATUS));
        connected = context.own(values.publish(CONNECTED));
        for (var setting : List.of(DETAILS, STATE, CUSTOM_DETAILS, CUSTOM_STATE, PRIVACY, TIMER, AWAY, SKYCRYPT, STREAMER_MODE)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(settings.onChange(APP_ID, ignored -> presence.retry()));
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.AREA, FLOOR, BOSS,
                CROP, MILESTONE, STACKING, STACKED, SkyblockValues.HELD_ITEM, SkyblockValues.ALPHA, DisplayMasks.STREAMER)) {
            context.own(values.observe(key, ignored -> refresh()));
        }
        context.on(ItemUsed.class, ignored -> away.used(seconds()));
        publish();
        context.scheduler().every(20, () -> {
            away.read(position.feet().orElse(null), position.look().orElse(null), seconds());
            refresh();
            publish();
        });
    }

    private long seconds() {
        return clock.instant().getEpochSecond();
    }

    private PresenceActivity activity() {
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        long session = presence.sessionStartEpochSecond();
        Arrival arrival = ARRIVALS.get(presence);
        if (arrival == null || arrival.session() != session || (!island.isEmpty() && !island.equals(arrival.island()))) {
            arrival = new Arrival(island, session, clock.instant().getEpochSecond());
            ARRIVALS.put(presence, arrival);
        }
        var snapshot = new PresenceText.Snapshot(island, values.get(SkyblockValues.AREA).orElse(""),
                values.get(FLOOR).orElse(""), values.get(BOSS).orElse(""), values.get(SkyblockValues.PROFILE_MODE).orElse(""),
                values.get(MILESTONE).isPresent() ? values.get(CROP).orElse("") : "",
                values.get(STACKED).isPresent() ? values.get(STACKING).orElse("") : "",
                values.get(SkyblockValues.HELD_ITEM).map(SkyblockItem::name).orElse(""),
                settings.get(AWAY) ? away.minutes(seconds()) : 0);
        var options = new PresenceText.Options(settings.get(DETAILS), settings.get(STATE),
                settings.get(CUSTOM_DETAILS), settings.get(CUSTOM_STATE), settings.get(PRIVACY), settings.get(TIMER));
        return PresenceText.build(snapshot, options, arrival.time(), session).with(profileLink());
    }

    /** The player's own public profile page, by account name. Nobody else's name ever gets here. */
    private List<PresenceActivity.Button> profileLink() {
        if (!settings.get(SKYCRYPT) || settings.get(PRIVACY).equals("streamer")
                || settings.get(STREAMER_MODE) || values.get(DisplayMasks.STREAMER).orElse(false)
                || values.get(SkyblockValues.ALPHA).orElse(true)) return List.of();
        return party.localName().filter(name -> ACCOUNT.matcher(name).matches())
                .map(name -> List.of(new PresenceActivity.Button("Open SkyCrypt", "https://sky.shiiyu.moe/stats/" + name)))
                .orElse(List.of());
    }

    private void refresh() {
        if (values.get(SkyblockValues.ISLAND).isEmpty()) return;
        var next = activity();
        if (!next.equals(applied)) {
            handle.set(next);
            applied = next;
        }
    }

    private void publish() {
        PresenceStatus current = presence.status();
        String name = current.name().toLowerCase(Locale.ROOT);
        if (!values.get(STATUS).orElse("").equals(name)) status.set(name);
        boolean online = current == PresenceStatus.CONNECTED;
        if (values.get(CONNECTED).orElse(!online) != online) connected.set(online);
    }
}
