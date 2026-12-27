package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Mining events (roadmap area 7, feature 5) in the Dwarven Mines and Crystal Hollows: the event
 * running now, how long it has run and what is left of it (from the tab list, also when you join halfway), the one
 * announced 20 seconds ahead, and alerts for the
 * rare moments (Golden and Diamond Goblin, Fallen Star with its place, Powder Ghast with its place,
 * a mineshaft portal, a Worm or Scatha coming).
 *
 * <p>Publishes {@code mining.event}, {@code mining.event_elapsed} and {@code mining.event_left} (seconds) and
 * {@code mining.event_soon}; fires {@code mining.event} (fields {@code name}, {@code state}:
 * {@code soon}, {@code started}, {@code ended}) and {@code mining.rare} (field {@code what}).
 * See each pattern for its source. The early warning, Fallen Star and Powder Ghast need a recording.
 */
@RegisterFeature(id = "mining.events", islands = {MiningTab.DWARVEN_MINES, MiningTab.CRYSTAL_HOLLOWS,
        MiningTab.MINESHAFT})
public final class MiningEvents implements Feature {
    public static final ValueKey<String> EVENT = ValueKey.of("mining.event", String.class);
    public static final ValueKey<Long> ELAPSED = ValueKey.of("mining.event_elapsed", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("mining.event_left", Long.class);
    public static final ValueKey<String> SOON = ValueKey.of("mining.event_soon", String.class);
    public static final Setting<Boolean> EVENT_ALERTS = Setting.toggle("mining.events.event_alerts", false);
    public static final Setting<Boolean> RARE_ALERTS = Setting.toggle("mining.events.rare_alerts", true);

    /** Gone with the Wind ended with 0.27.2 (2026-10-06, docs/game/mining.md): kept to read older recordings. */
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
            new Rare(GOLDEN_GOBLIN, "{kind} Goblin", Alerts.Sound.MOB),
            new Rare(FALLEN_STAR, "Fallen Star \u00B7 {where}", Alerts.Sound.PING),
            new Rare(POWDER_GHAST, "Powder Ghast \u00B7 {where}", Alerts.Sound.MOB),
            new Rare(MINESHAFT_PORTAL, "Mineshaft found", Alerts.Sound.MOB),
            new Rare(WORM, "Worm or Scatha coming", Alerts.Sound.WARNING));

    /**
     * Since patch 0.27.2 (2026-10-06) a Fiesta lasts the mayor's whole term, so it is no event to
     * watch: it only fires its trigger, and the event running beside it keeps its place.
     */
    static final String FIESTA = "Mining Fiesta";

    /** How long each event runs. Source: SkyHanni MiningEventsApi.kt. */
    private static final Map<String, Long> MINUTES = Map.of("Goblin Raid", 5L, "Raffle", 3L, "Mithril Gourmand", 10L,
            "Better Together", 20L, "Gone With The Wind", 20L, "2x Powder", 15L);

    /** A worm was heard and not named yet. */
    private boolean worm;
    private String event;
    private String ended = "";
    /** The {@code Ends in} row the times come from. Other widgets refresh while it still says the same. */
    private String endsRow = "";
    private long startedAt;
    private long endsAt;
    private long endedAt;
    private long soonAt;
    private ValuePublisher<String> current;
    private ValuePublisher<Long> elapsed;
    private ValuePublisher<Long> left;
    private InstantSource clock;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        ChatPatterns chat = context.service(ChatPatterns.class);
        current = context.own(values.publish(EVENT));
        elapsed = context.own(values.publish(ELAPSED));
        left = context.own(values.publish(LEFT));
        ValuePublisher<String> soon = context.own(values.publish(SOON));
        event = null;
        worm = false;

        Id eventTrigger = Id.of("mining.event");
        context.own(chat.on(context.featureId(), SOON_LINE, m -> {
            String name = MiningTab.titleCase(m.group("event"));
            soon.set(name);
            soonAt = clock.instant().getEpochSecond();
            triggers.fire(eventTrigger, Map.of("name", name, "state", "soon"));
            if (settings.get(EVENT_ALERTS)) {
                alerts.notice("minecraft:clock", name + " in 20s", 2);
                alerts.sound(Alerts.Sound.PING);
            }
        }));
        context.own(chat.on(context.featureId(), STARTED, m -> {
            String name = MiningTab.titleCase(m.group("event"));
            triggers.fire(eventTrigger, Map.of("name", name, "state", "started"));
            soon.clear();
            if (name.equals(FIESTA)) {
                return;
            }
            long now = clock.instant().getEpochSecond();
            run(name, now, now + MINUTES.getOrDefault(name, 20L) * 60, now);
        }));
        context.own(chat.on(context.featureId(), ENDED, m -> {
            String name = MiningTab.titleCase(m.group("event"));
            triggers.fire(eventTrigger, Map.of("name", name, "state", "ended"));
            if (name.equals(event)) {
                forget();
            }
        }));
        // Start and end are only announced where the event runs, so a server change or a trip into a
        // mineshaft can miss them. The tab list knows better; without it the event's length decides.
        var state = context.service(SkyblockState.class);
        context.on(TabWidgetChanged.class, e -> read(state.tabList()));
        read(state.tabList());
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
                    // Worms and Scathas names the worm a moment later, so the first news is only a sound.
                    // Its count is there only while it runs, not after it stopped with errors.
                    boolean named = rare.pattern() == WORM && settings.get(Scatha.TYPE_ALERT)
                            && values.get(Scatha.WORMS_SESSION).isPresent();
                    worm |= named;
                    if (!named) alerts.notice("minecraft:clock", title, 2.5);
                    alerts.sound(rare.sound());
                }
            }));
        }
        context.own(triggers.listen(Id.of("mining.worm_type"), fields -> {
            // It never came into sight: then this is all there is to say.
            if (worm && "unknown".equals(fields.get("kind"))) alerts.notice("minecraft:clock", "Worm or Scatha coming", 2.5);
            worm = false;
        }));
        context.scheduler().every(20, () -> {
            long now = clock.instant().getEpochSecond();
            if (values.get(SOON).isPresent() && now - soonAt > 30) {
                soon.clear();
            }
            if (event == null) {
                return;
            }
            if (now > endsAt + 10) {
                forget();
            } else {
                elapsed.set(Math.max(0, now - startedAt));
                left.set(Math.max(0, endsAt - now));
            }
        });
    }

    private void run(String name, long start, long end, long now) {
        event = name;
        endsRow = "";
        startedAt = start;
        endsAt = end;
        current.set(name);
        elapsed.set(Math.max(0, now - start));
        left.set(Math.max(0, end - now));
    }

    private void forget() {
        ended = event;
        endedAt = clock.instant().getEpochSecond();
        event = null;
        current.clear();
        elapsed.clear();
        left.clear();
    }

    /**
     * What the tab list says about the running event. Joining halfway is no news, so it brings no alert and no
     * trigger. The tab list can lag behind the chat for a few seconds after a start or an end.
     */
    private void read(TabList tab) {
        long now = clock.instant().getEpochSecond();
        if (event != null && now >= startedAt && now - startedAt < 5) return;
        List<String> rows = tab.widgets().stream()
                .flatMap(widget -> Stream.concat(Stream.of(widget.header()), widget.lines().stream()))
                .map(String::strip).toList();
        for (int i = 0; i < rows.size(); i++) {
            if (GoblinPatterns.EVENT_NONE.compiled().matcher(rows.get(i)).matches()) {
                if (event != null) forget();
                return;
            }
            var running = GoblinPatterns.EVENT_WIDGET.compiled().matcher(rows.get(i));
            if (!running.matches()) continue;
            String name = MiningTab.titleCase(running.group("event").strip().toUpperCase(Locale.ROOT));
            if (name.equals(FIESTA)) continue;
            long seconds = 0;
            String row = "";
            for (int j = i + 1; j < Math.min(rows.size(), i + 3) && seconds == 0; j++) {
                var end = GoblinPatterns.EVENT_ENDS.compiled().matcher(rows.get(j));
                if (!end.matches()) continue;
                row = rows.get(j);
                seconds = MiningTab.seconds(end.group("duration")).orElse(0);
            }
            boolean same = name.equals(event);
            if (same && row.equals(endsRow)) return;
            if (event != null && !same) forget();
            boolean late = name.equals(ended) && now - endedAt < 10;
            if (seconds > 0 && MINUTES.containsKey(name) && (same || !late)) {
                run(name, now + seconds - MINUTES.get(name) * 60, now + seconds, now);
                endsRow = row;
            }
            return;
        }
    }
}
