package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.HelpOffers;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.GameContextChanged;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.AreaChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

/** Glacite cold, and the cold of the Critter Safari's Icy Biome. See MiningApi.kt for the observed messages. */
@RegisterFeature(id = "mining.cold", islands = {MiningTab.DWARVEN_MINES, MiningTab.MINESHAFT, Cold.SAFARI})
public final class Cold implements Feature {
    public static final ValueKey<Long> LEVEL = ValueKey.of("mining.cold", Long.class);
    public static final ValueKey<Long> LEFT = ValueKey.of("mining.cold_seconds_left", Long.class);
    public static final Setting<String> THRESHOLDS = Setting.text("mining.cold.thresholds", "50, 75, 90");
    public static final Setting<Boolean> ROPE = Setting.toggle("mining.cold.rope", true);
    static final String SAFARI = "safari";
    /** The Safari's other biomes, where the sidebar can keep the last line. Source: Skysoft SafariZoneState.kt */
    private static final Set<String> WARM = Set.of("hypixel:cavern", "hypixel:forest", "hypixel:haunted", "hypixel:torrhus");
    private static final String ROPE_ID = "ASCENSION_ROPE";
    private static final Id WARNING = Id.of("mining.cold_warning");
    private static final Id RESET = Id.of("mining.cold_reset");

    /** Source: SkyHanni MiningApi.kt; OBSERVED. The chat already has a glyph for the snowflake, and the sidebar
     * loses glyphs, so a negative number counts without it. */
    static final TextPattern LINE = TextPattern.anchored("sidebar.mining.cold", "Cold",
            "\\s*Cold\\s*:\\s*(?=-|.*[❄❅])-?\\s*(?<level>100|\\d{1,2})\\s*[❄❅\uE000-\uF8FF]?\\s*",
            "Cold: -1❄", "Cold: -3❄", "Cold: -15❄", "Cold: -3 ❅", "Cold:100❄", "Cold: -15");
    /** Source: SkyHanni MiningApi.kt; OBSERVED */
    static final TextPattern CAMPFIRE = TextPattern.anchored("chat.mining.campfire", "campfire",
            "\\s*The warmth of the campfire reduced your [❄❅\uE006]\\s*Cold to 0!\\s*",
            "The warmth of the campfire reduced your \uE006 Cold to 0!",
            "The warmth of the campfire reduced your ❄ Cold to 0!");
    /** Source: SkyHanni MiningApi.kt; OBSERVED */
    static final TextPattern FROZEN = TextPattern.anchored("chat.mining.frozen", "froze",
            "\\s*☠\\s*You froze to death\\.\\s*", " ☠ You froze to death.");

    private record Sample(long time, long level) {}

    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private final LineMatcher lines = new LineMatcher(LINE);
    private final TextMemo<Long> levels = new TextMemo<>(line -> {
        Matcher match = lines.match(line);
        return match == null ? null : Long.valueOf(match.group("level"));
    });
    private static final Told TOLD = new Told(Duration.ofMinutes(1));
    private Told.News news;
    private HelpOffers.Handle help;
    private InventoryQuery inventory;
    private Settings settings;
    private InstantSource clock;
    private Values values;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> level;
    private ValuePublisher<Long> left;
    private long[] thresholds;
    private long current;
    private long ignoreUntil;
    private PlayerPosition player;
    private SkyblockState state;
    private boolean warm;

    @Override
    public void activate(FeatureContext context) {
        news = TOLD.open(context);
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        player = context.service(PlayerPosition.class);
        state = context.service(SkyblockState.class);
        help = context.own(context.service(HelpOffers.class).open(context.featureId()));
        inventory = context.service(InventoryQuery.class);
        level = context.own(values.publish(LEVEL));
        left = context.own(values.publish(LEFT));
        settings = context.service(Settings.class);
        configure(settings.get(THRESHOLDS));
        context.own(settings.onChange(THRESHOLDS, this::configure));
        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), CAMPFIRE, m -> reset()));
        context.own(chat.on(context.featureId(), FROZEN, m -> reset()));
        context.on(GameContextChanged.class, e -> {
            if (e.previous().island().filter(id -> id.equals(MiningTab.DWARVEN_MINES)
                    || id.equals(MiningTab.MINESHAFT) || id.equals(SAFARI)).isPresent()) {
                reset();
            }
        });
        context.on(AreaChanged.class, e -> {
            if (MiningPatterns.CAMP.compiled().matcher(e.current()).matches()) {
                reset();
            }
        });
        level.set(0L);
        warm = warm();
        read(state.sidebar().lines());
        context.on(SidebarChanged.class, e -> read(e.sidebar().lines()));
        context.scheduler().every(20, () -> {
            boolean now = warm();
            if (now != warm) {
                warm = now;
                read(state.sidebar().lines());
            }
            estimate();
        });
    }

    private boolean on(String island) {
        return values.get(SkyblockValues.ISLAND).filter(island::equals).isPresent();
    }

    /** Only a biome that is known to be warm counts. An unknown one leaves it to the sidebar. */
    private boolean warm() {
        return on(SAFARI) && player.biome().filter(WARM::contains).isPresent();
    }

    private void configure(String text) {
        thresholds = Arrays.stream(text.split(",")).map(String::strip)
                .filter(s -> s.matches("[1-9]\\d?|100")).mapToLong(Long::parseLong).distinct().sorted().toArray();
        if (thresholds.length == 0) {
            thresholds = new long[] {50, 75, 90};
        }
    }

    private void reset() {
        // Hypixel can echo the previous sidebar once after a reset.
        ignoreUntil = clock.millis() + 1000;
        samples.clear();
        left.clear();
        help.clear();
        if (current > 0) {
            current = 0;
            level.set(0L);
            triggers.fire(RESET, Map.of());
        }
    }

    private void read(List<String> lines) {
        long now = clock.millis();
        if (now < ignoreUntil) {
            return;
        }
        long next = 0;
        levels.begin(LINE.compiled());
        if (!warm) for (String line : lines) {
            Long reading = levels.get(line);
            if (reading != null) {
                next = reading;
                break;
            }
        }
        if (next == current) {
            return;
        }
        if (next == 0) {
            reset();
            return;
        }
        long previous = current;
        current = next;
        level.set(next);
        if (next < previous) {
            samples.clear();
        }
        samples.addLast(new Sample(now, next));
        estimate();

        // Report every crossing to rules, but play only the highest warning on a jump.
        long crossed = 0;
        for (long threshold : thresholds) {
            if (previous < threshold && next >= threshold) {
                crossed = threshold;
                triggers.fire(WARNING, Map.of("level", next, "threshold", threshold));
            }
        }
        if (crossed > 0 && !news.again(String.valueOf(crossed))) {
            boolean last = crossed == thresholds[thresholds.length - 1];
            boolean leave = last && on(MiningTab.MINESHAFT);
            String text = "Cold " + next + "/100" + (leave ? " · Leave the mineshaft!" : "");
            // Only the last level is the big one: the earlier ones leave plenty of time.
            if (last) alerts.title(text, 4);
            else alerts.urgent(text, 3);
            if (last) offerRope();
            alerts.sound(last ? Alerts.Sound.WARNING : Alerts.Sound.PING);
        }
    }

    /** An Ascension Rope goes back to the Dwarven Base Camp, where it is warm. */
    private void offerRope() {
        if (!settings.get(ROPE) || on(SAFARI) || inventory.contains(item -> ROPE_ID.equals(item.id()))) return;
        values.get(SackStock.STOCK).flatMap(stock -> stock.forItem(ROPE_ID)).filter(rope -> rope.amount() > 0)
                .ifPresent(rope -> help.set(new HelpOffers.Fetch(ROPE_ID, 1),
                        "Ascension Rope · " + rope.amount() + " in sacks", 120_000));
    }

    /** Only distinct readings count. Unrelated sidebar changes must not restart the clock. */
    private void estimate() {
        long now = clock.millis();
        while (!samples.isEmpty() && now - samples.getFirst().time() > 30_000) {
            samples.removeFirst();
        }
        if (samples.size() < 2 || current == 100) {
            left.clear();
            return;
        }
        Sample first = samples.getFirst();
        Sample latest = samples.getLast();
        long elapsed = latest.time() - first.time();
        if (elapsed <= 0) {
            left.clear();
            return;
        }
        double remaining = (100 - current) * elapsed / (double) (current - first.level());
        long sinceRise = now - latest.time();
        if (sinceRise >= remaining || sinceRise >= 15_000) {
            left.clear();
        } else {
            left.set(Math.round((remaining - sinceRise) / 1000));
        }
    }
}
