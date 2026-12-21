package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;

/**
 * Mining events (roadmap area 7, feature 5) in the Dwarven Mines and Crystal Hollows: the event
 * running now and how long it has run, the one announced 20 seconds ahead, and alerts for the
 * rare moments (Golden and Diamond Goblin, Fallen Star with its place, Powder Ghast with its place,
 * a mineshaft portal, a Worm or Scatha coming).
 *
 * <p>Publishes {@code mining.event}, {@code mining.event_elapsed} (seconds) and
 * {@code mining.event_soon}; fires {@code mining.event} (fields {@code name}, {@code state}:
 * {@code soon}, {@code started}, {@code ended}) and {@code mining.rare} (field {@code what}).
 * See each pattern for its source. The early warning, Fallen Star and Powder Ghast need a recording.
 */
@RegisterFeature(id = "mining.events", islands = {MiningTab.DWARVEN_MINES, MiningTab.CRYSTAL_HOLLOWS,
        MiningTab.MINESHAFT})
public final class MiningEvents implements Feature {
    public static final ValueKey<String> EVENT = ValueKey.of("mining.event", String.class);
    public static final ValueKey<Long> ELAPSED = ValueKey.of("mining.event_elapsed", Long.class);
    public static final ValueKey<String> SOON = ValueKey.of("mining.event_soon", String.class);
    public static final Setting<Boolean> EVENT_ALERTS = Setting.toggle("mining.events.event_alerts", true);
    public static final Setting<Boolean> RARE_ALERTS = Setting.toggle("mining.events.rare_alerts", true);

    private static final String EVENTS = "2X POWDER|GONE WITH THE WIND|BETTER TOGETHER|MITHRIL GOURMAND|GOBLIN RAID"
            + "|RAFFLE|MINING FIESTA";

    /** Source: no reference; UNVERIFIED */
    static final TextPattern SOON_LINE = TextPattern.anchored("chat.mining.event_soon", "event starts in 20 seconds!",
            "\\s*\u2691 The (?<event>[A-Za-z0-9 ]+?) event starts in 20 seconds!\\s*",
            "\u2691 The 2X Powder event starts in 20 seconds!", "\u2691 The Goblin Raid event starts in 20 seconds!");
    /** Source: SkyHanni MiningEventsApi.kt; OBSERVED */
    static final TextPattern STARTED = TextPattern.anchored("chat.mining.event_started", " STARTED!",
            "[^\\p{L}\\d:]*(?<event>" + EVENTS + ") STARTED!.*", "2X POWDER STARTED!", "      GONE WITH THE WIND STARTED!",
            "                    BETTER TOGETHER STARTED!");
    /** Source: SkyHanni MiningEventsApi.kt; OBSERVED */
    static final TextPattern ENDED = TextPattern.anchored("chat.mining.event_ended", " ENDED!",
            "[^\\p{L}\\d:]*(?<event>" + EVENTS + ") ENDED!.*", "2X POWDER ENDED!", "   GOBLIN RAID ENDED!",
            "                      BETTER TOGETHER ENDED!");

    /** A rare moment worth a title: its pattern and the title (with {@code {where}} for the place). */
    record Rare(TextPattern pattern, String title, Alerts.Sound sound) {
    }

    /** Source: SkyHanni MiningNotifications.kt (mineshaft.spawn); OBSERVED. The "MINESHAFT!" form has no
     * reference: it is ours and needs a playtest. */
    static final TextPattern MINESHAFT_PORTAL = TextPattern.of("chat.mining.mineshaft",
            "\\s*(?:WOW! You found a Glacite Mineshaft portal!|MINESHAFT! A mineshaft portal spawned nearby!)\\s*",
            "WOW! You found a Glacite Mineshaft portal!", "MINESHAFT! A mineshaft portal spawned nearby!");

    /** Source: SkyHanni MiningNotifications.kt; OBSERVED */
    static final TextPattern GOLDEN_GOBLIN = TextPattern.anchored("chat.mining.golden_goblin", "Goblin has spawned!",
            "\\s*A (?<kind>Golden|Diamond) Goblin has spawned!\\s*",
            "A Golden Goblin has spawned!", "A Diamond Goblin has spawned!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern FALLEN_STAR = TextPattern.anchored("chat.mining.fallen_star", "A Fallen Star has crashed at",
            "\\s*\u272F A Fallen Star has crashed at (?<where>.+?)! Nearby ore and Powder drops are amplified!\\s*",
            "\u272F A Fallen Star has crashed at Royal Mines! Nearby ore and Powder drops are amplified!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern POWDER_GHAST = TextPattern.anchored("chat.mining.powder_ghast", "Find the Powder Ghast near the",
            "\\s*Find the Powder Ghast near the (?<where>.+?)!\\s*", "Find the Powder Ghast near the Forge Basin!");
    /** Source: SBO PartyEventHints.kt; OBSERVED */
    static final TextPattern WORM = TextPattern.anchored("chat.mining.worm", "sound of something approaching",
            "\\s*You hear the sound of something approaching\\.\\.\\.\\s*",
            "You hear the sound of something approaching...");

    static final List<Rare> RARES = List.of(
            new Rare(GOLDEN_GOBLIN, "{kind} Goblin", Alerts.Sound.BELL),
            new Rare(FALLEN_STAR, "Fallen Star \u00B7 {where}", Alerts.Sound.PING),
            new Rare(POWDER_GHAST, "Powder Ghast \u00B7 {where}", Alerts.Sound.BELL),
            new Rare(MINESHAFT_PORTAL, "Mineshaft", Alerts.Sound.BELL),
            new Rare(WORM, "Worm or Scatha", Alerts.Sound.WARNING));

    private String event;
    private long startedAt;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        InstantSource clock = context.service(InstantSource.class);
        ChatPatterns chat = context.service(ChatPatterns.class);
        ValuePublisher<String> current = context.own(values.publish(EVENT));
        ValuePublisher<Long> elapsed = context.own(values.publish(ELAPSED));
        ValuePublisher<String> soon = context.own(values.publish(SOON));
        event = null;

        Id eventTrigger = Id.of("mining.event");
        context.own(chat.on(context.featureId(), SOON_LINE, m -> {
            String name = MiningTab.titleCase(m.group("event"));
            soon.set(name);
            triggers.fire(eventTrigger, Map.of("name", name, "state", "soon"));
            if (settings.get(EVENT_ALERTS)) {
                alerts.notice("minecraft:clock", name + " in 20s", 2);
                alerts.sound(Alerts.Sound.PING);
            }
        }));
        context.own(chat.on(context.featureId(), STARTED, m -> {
            event = MiningTab.titleCase(m.group("event"));
            startedAt = clock.instant().getEpochSecond();
            current.set(event);
            elapsed.set(0L);
            soon.clear();
            triggers.fire(eventTrigger, Map.of("name", event, "state", "started"));
        }));
        context.own(chat.on(context.featureId(), ENDED, m -> {
            String name = MiningTab.titleCase(m.group("event"));
            triggers.fire(eventTrigger, Map.of("name", name, "state", "ended"));
            if (name.equals(event)) {
                event = null;
                current.clear();
                elapsed.clear();
            }
        }));
        for (Rare rare : RARES) {
            context.own(chat.on(context.featureId(), rare.pattern(), m -> {
                String title = rare.title();
                for (String group : List.of("kind", "where")) {
                    if (title.contains("{" + group + "}")) {
                        title = title.replace("{" + group + "}", m.group(group));
                    }
                }
                triggers.fire(Id.of("mining.rare"), Map.of("what", title));
                if (settings.get(RARE_ALERTS)) {
                    alerts.notice("minecraft:clock", title, 2.5);
                    alerts.sound(rare.sound());
                }
            }));
        }
        context.scheduler().every(20, () -> {
            if (event != null) {
                elapsed.set(clock.instant().getEpochSecond() - startedAt);
            }
        });
    }
}
