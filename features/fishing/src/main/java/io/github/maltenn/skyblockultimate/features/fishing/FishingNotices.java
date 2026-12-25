package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.FishingPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.GroundItem;
import io.github.maltenn.skyblockultimate.api.world.GroundItems;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "fishing.notices")
public final class FishingNotices implements Feature {
    public static final Setting<Boolean> BUCKET = Setting.toggle("fishing.notices.bucket", true);
    public static final Setting<String> LIGHT = Setting.choice("fishing.notices.light", "bait", "bait", "always", "off");
    public static final Setting<Boolean> KILLED = Setting.toggle("fishing.notices.killed", true);
    public static final Setting<Boolean> WORM = Setting.toggle("fishing.notices.worm", true);
    public static final Setting<Boolean> SOUND = Setting.toggle("fishing.notices.sound", false);
    public static final ValueKey<Boolean> NIGHT = ValueKey.of("fishing.night", Boolean.class);

    /** Source: Feesh PlayerDeathAlert.kt, SkyHanni PlayerDeathManager.kt; OBSERVED */
    static final TextPattern OWN_DEATH = TextPattern.anchored("chat.fishing.own_death", "You were killed by ",
            "\\s*☠ You were killed by (?<name>[A-Za-z][A-Za-z' -]{1,40})\\.",
            " ☠ You were killed by Thunder.", " ☠ You were killed by Lord Jawbus.",
            " ☠ You were killed by Jawbus Follower.", " ☠ You were killed by Wiki Tiki Laser Totem.");
    /** What a boss brings along, and whose it is (Feesh PlayerDeathAlert.kt). */
    private static final Map<String, String> HELPERS = Map.of("Jawbus Follower", "Lord Jawbus",
            "Wiki Tiki Laser Totem", "Wiki Tiki");
    /** Feesh WormTheFishCaughtAlert.kt looks for its name; the id is in its FishingProfitDrops.kt; OBSERVED */
    private static final String WORM_THE_FISH = "WORM_THE_FISH";

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private RecentFishing fishing;
    private ValuePublisher<Boolean> night;
    private GroundItems ground;
    private Subscription reading;
    private List<GroundItem> read = List.of();
    private final Set<Integer> worms = new HashSet<>();
    private Boolean previous;
    private long last;

    @Override
    public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        clock = ctx.service(InstantSource.class);
        fishing = new RecentFishing(ctx, () -> {}, () -> previous = null);
        night = ctx.own(values.publish(NIGHT));
        previous = null;
        readClock();
        ctx.own(values.observe(SkyblockValues.TIME, ignored -> readClock()));
        ctx.own(values.observe(SkyblockValues.TIME_VISIBLE, ignored -> readClock()));
        var chat = ctx.service(ChatPatterns.class);
        ctx.own(chat.on(ctx.featureId(), FishingPatterns.CHUM, match -> returned(match.group("bucket"))));
        ctx.own(chat.on(ctx.featureId(), FishingPatterns.CHUMCAP, match -> returned(match.group("bucket"))));
        ctx.own(chat.on(ctx.featureId(), OWN_DEATH, match -> killed(match.group("name"))));
        ground = ctx.service(GroundItems.class);
        worms.clear();
        ctx.own(this::stopReading);
        ctx.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> dirtRod()));
        ctx.own(settings.onChange(WORM, ignored -> dirtRod()));
        ctx.scheduler().every(5, this::worm);
        dirtRod();
    }

    /** The common ones share their names with mobs on land, so those need a cast shortly before. */
    private void killed(String name) {
        String creature = HELPERS.getOrDefault(name, name);
        var species = SeaCreatureCatalog.byName(creature);
        if (species.isEmpty() || !species.get().rare() && !fishing.active()) return;
        triggers.fire(Id.of("fishing.killed"), Map.of("name", name, "creature", species.get().name(),
                "species", species.get().key(), "rarity", species.get().rarity()));
        if (settings.get(KILLED)) line(name + " killed you");
    }

    /** Dropped items are only read while a Dirt Rod is in hand: nothing else brings the fish up. */
    private void dirtRod() {
        boolean want = settings.get(WORM) && values.get(SkyblockValues.HELD_ITEM)
                .filter(item -> item.id().equals("DIRT_ROD")).isPresent();
        if (!want) stopReading();
        else if (reading == null) reading = ground.need();
    }

    private void stopReading() {
        if (reading != null) reading.close();
        reading = null;
        read = List.of();
    }

    private void worm() {
        if (reading == null) return;
        var now = ground.current();
        if (now == read) return;
        read = now;
        for (GroundItem each : now) {
            if (!each.item().id().equals(WORM_THE_FISH) || !worms.add(each.id())) continue;
            triggers.fire(Id.of("fishing.worm_the_fish"), Map.of());
            line("Worm the Fish · pick it up");
        }
    }

    private void returned(String bucket) {
        triggers.fire(Id.of("fishing.bucket_returned"), Map.of("bucket", bucket));
        if (settings.get(BUCKET) && fishing.active()) line(bucket + " is back · place it again");
    }

    private void readClock() {
        Optional<String> time = values.get(SkyblockValues.TIME);
        if (time.isEmpty() || !values.get(SkyblockValues.TIME_VISIBLE).orElse(true)) {
            night.clear();
            return;
        }
        // sidebar.time already supplies h:mmam or h:mmpm without the weather icon.
        String text = time.get();
        int hour = Integer.parseInt(text, 0, text.indexOf(':'), 10) % 12 + (text.endsWith("pm") ? 12 : 0);
        boolean dark = hour < 6 || hour >= 19;
        long now = clock.millis();
        boolean changed = previous != null && previous != dark && now >= last && now - last <= 60_000;
        previous = dark;
        last = now;
        night.set(dark);
        if (!changed || !fishing.active()) return;

        String phase = dark ? "Night" : "Day";
        triggers.fire(Id.of("fishing.light_changed"), Map.of("phase", phase));
        String mode = settings.get(LIGHT);
        if (mode.equals("off")) return;
        String bait = values.get(FishingBait.TYPE).orElse("");
        if (bait.equals(dark ? "Light Bait" : "Dark Bait")) {
            line(phase + " · switch to " + (dark ? "Dark Bait" : "Light Bait"));
        } else if (mode.equals("always")) {
            line(phase + " started");
        }
    }

    private void line(String text) {
        alerts.line(text, 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }
}
