package io.github.maltenn.skyblockultimate.features.social;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.presence.PresenceActivity;
import io.github.maltenn.skyblockultimate.api.presence.PresenceStatus;
import io.github.maltenn.skyblockultimate.api.presence.RichPresence;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/** Opt-in desktop status. No chat or game output. */
@RegisterFeature(id = "social.discord", enabledByDefault = false)
public final class DiscordPresence implements Feature {
    private static final String PREFIX = "social.discord.";
    private static final String[] LINES = {"island", "activity", "area", "purse", "bits", "level", "custom", "none"};
    public static final Setting<String> DETAILS = Setting.choice(PREFIX + "details", "island", LINES);
    public static final Setting<String> STATE = Setting.choice(PREFIX + "state", "activity", LINES);
    public static final Setting<String> CUSTOM_DETAILS = Setting.text(PREFIX + "custom_details", "").onlyIf(DETAILS, "custom");
    public static final Setting<String> CUSTOM_STATE = Setting.text(PREFIX + "custom_state", "").onlyIf(STATE, "custom");
    public static final Setting<String> PRIVACY = Setting.choice(PREFIX + "privacy", "normal",
            "normal", "no_coins", "no_location", "streamer");
    public static final Setting<String> TIMER = Setting.choice(PREFIX + "timer", "session", "session", "island", "off");
    public static final Setting<String> APP_ID = Setting.text(PREFIX + "app_id", "");
    static final ValueKey<String> STATUS = ValueKey.of("social.discord_status", String.class);
    static final ValueKey<Boolean> CONNECTED = ValueKey.of("social.discord_connected", Boolean.class);
    private static final ValueKey<String> FLOOR = ValueKey.of("dungeon.floor", String.class);
    private static final ValueKey<String> BOSS = ValueKey.of("slayer.boss", String.class);

    // A lobby can deactivate and recreate the feature. Retain only the last arrival per client.
    private record Arrival(String island, long session, long time) {}
    private static final Map<RichPresence, Arrival> ARRIVALS = new WeakHashMap<>();
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private RichPresence presence;
    private RichPresence.Handle handle;
    private PresenceActivity applied;
    private ValuePublisher<String> status;
    private ValuePublisher<Boolean> connected;

    @Override public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        presence = context.service(RichPresence.class);
        applied = activity();
        handle = context.own(presence.show(applied));
        status = context.own(values.publish(STATUS));
        connected = context.own(values.publish(CONNECTED));
        for (var setting : List.of(DETAILS, STATE, CUSTOM_DETAILS, CUSTOM_STATE, PRIVACY, TIMER)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(settings.onChange(APP_ID, ignored -> presence.retry()));
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.AREA, FLOOR, BOSS)) {
            context.own(values.observe(key, ignored -> refresh()));
        }
        publish();
        context.scheduler().every(20, this::publish);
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
                values.get(FLOOR).orElse(""), values.get(BOSS).orElse(""), values.get(SkyblockValues.PROFILE_MODE).orElse(""));
        var options = new PresenceText.Options(settings.get(DETAILS), settings.get(STATE),
                settings.get(CUSTOM_DETAILS), settings.get(CUSTOM_STATE), settings.get(PRIVACY), settings.get(TIMER));
        return PresenceText.build(snapshot, options, arrival.time(), session);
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
