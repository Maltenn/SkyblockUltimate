package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.GuideLines;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;

/**
 * The Crystal Hollows pass: how long the one bought from Gwendolyn lasts, a word before it ends, and the way to her when
 * Hypixel says there is none. It never buys anything. Who has the free pass (Heart of the Mountain 7 and Dulin's quest)
 * hears nothing at all.
 */
@RegisterFeature(id = "mining.hollows_pass")
public final class HollowsPass implements Feature {
    private static final String ID = "mining.hollows_pass";
    private static final String UNTIL = "until", WARNED = "warned";
    /** Real time: it also runs while the player is elsewhere. */
    static final long LASTS = Duration.ofHours(6).toMillis();
    private static final long GUIDE = Duration.ofMinutes(5).toMillis();
    private static final long LOW_MINUTES = 30;
    /** A warning colour keeps the whole Mining card on the screen, so it waits for the last minutes. */
    static final long URGENT_MINUTES = 10;
    /** Where SkyHanni-REPO (DWARVEN_MINES.json) and NotEnoughUpdates-REPO (GWENDOLYN_NPC.json), both MIT, have her. */
    static final Vec3 GWENDOLYN = new Vec3(88.5, 198, -98.5);
    static final int COLOR = 0xFF9BE28F;

    public static final Setting<Long> WARN = Setting.wholeNumber(ID + ".warn_minutes", 10, 0, 60);
    public static final Setting<Boolean> LEAD = Setting.toggle(ID + ".lead", true);

    static final ValueKey<Long> MINUTES = ValueKey.of(ID + "_minutes", Long.class);
    static final ValueKey<Boolean> LOW = ValueKey.of(ID + "_low", Boolean.class);

    /** How long the way to Gwendolyn is still shown. Kept, as the player may have to warp to her first. */
    private static final Kept<long[]> SEEKING = new Kept<>(() -> new long[1]);

    private Settings settings;
    private Values values;
    private Tracker tracker;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private PlayerPosition player;
    private Waypoints waypoints;
    private WalkedPaths.Trail trail;
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;
    private WorldShapes.Handle path;
    private GuideLines.Line ground;
    private Subscription marker;
    private long[] seeking;
    private ValuePublisher<Long> minutes;
    private ValuePublisher<Boolean> low;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        player = context.service(PlayerPosition.class);
        waypoints = context.service(Waypoints.class);
        tracker = context.service(Trackers.class).tracker(Id.of("mining_hollows_pass"));
        trail = context.service(WalkedPaths.class).trail();
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        ground = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.SEARCH, this::lead));
        minutes = context.own(values.publish(MINUTES));
        low = context.own(values.publish(LOW));
        settings.get(WARN);
        seeking = SEEKING.open(context);
        context.own((Subscription) this::unmark);

        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), HollowsPassPatterns.BOUGHT, line -> {
            seeking[0] = 0;
            start(LASTS, false);
            triggers.fire(Id.of("mining.hollows_pass_bought"), Map.of());
        }));
        context.own(chat.on(context.featureId(), HollowsPassPatterns.ENDING, line -> {
            // Hypixel says it itself, so this only sets the clock right.
            start(60_000, true);
        }));
        context.own(chat.on(context.featureId(), HollowsPassPatterns.NONE, line -> none()));
        context.on(MenuChanged.class, event -> event.menu().filter(menu -> menu.type().equals("fast_travel"))
                .ifPresent(this::travel));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            seeking = SEEKING.of(values);
            tick();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> tick()));
        context.own(settings.onChange(LEAD, ignored -> lead()));
        context.scheduler().every(10, this::tick);
        tick();
    }

    private String island() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private void start(long left, boolean warned) {
        tracker.setLabel(UNTIL, Long.toString(clock.millis() + left));
        if (warned) tracker.setLabel(WARNED, "1");
        else tracker.removeLabel(WARNED);
        tick();
    }

    private void none() {
        // Said again on every try. The way is shown for longer, the line is not repeated.
        boolean fresh = seeking[0] <= clock.millis();
        tracker.removeLabel(UNTIL);
        tracker.removeLabel(WARNED);
        if (settings.get(LEAD)) {
            seeking[0] = clock.millis() + GUIDE;
            if (fresh && !island().equals("dwarven_mines")) alerts.line("Buy a pass from Gwendolyn · /warp mines", 5);
        }
        tick();
    }

    private void travel(Menu menu) {
        var free = new LineMatcher(HollowsPassPatterns.FREE);
        for (var item : menu.items()) {
            if (item.lore().isEmpty() || !free.matches(String.join(" ", item.lore()).replaceAll("\\s+", " ").strip())) continue;
            tracker.removeLabel(UNTIL);
            tracker.removeLabel(WARNED);
            seeking[0] = 0;
            tick();
            return;
        }
    }

    private void tick() {
        long now = clock.millis();
        long until = tracker.label(UNTIL).flatMap(SavedNumbers::whole).orElse(0L);
        // A clock set back or a damaged save would promise more than a pass can last.
        if (until <= now || until > now + LASTS) {
            minutes.clear();
            low.clear();
        } else {
            long left = (until - now + 59_999) / 60_000;
            minutes.set(left);
            low.set(left <= LOW_MINUTES);
            long warn = settings.get(WARN);
            if (left <= warn && island().equals(MiningTab.CRYSTAL_HOLLOWS) && tracker.label(WARNED).isEmpty()) {
                tracker.setLabel(WARNED, "1");
                alerts.line("Hollows pass ends in " + left + "m", 4);
                alerts.sound(Alerts.Sound.PING);
                triggers.fire(Id.of("mining.hollows_pass_low"), Map.of("minutes", left));
            }
        }
        lead();
    }

    /** The marker and the way to Gwendolyn, only in the Dwarven Mines and only for a few minutes. */
    private void lead() {
        if (island().equals(MiningTab.CRYSTAL_HOLLOWS)) seeking[0] = 0;
        boolean wanted = settings.get(LEAD) && seeking[0] > clock.millis() && island().equals("dwarven_mines");
        if (!wanted) {
            unmark();
            ground.rest();
            draw(WalkedPaths.Route.NONE);
            return;
        }
        if (marker == null) marker = waypoints.temporary(values.get(SkyblockValues.ISLAND).orElse(MiningTab.DWARVEN_MINES),
                new Waypoint("Gwendolyn", (int) Math.floor(GWENDOLYN.x()), (int) GWENDOLYN.y(),
                        (int) Math.floor(GWENDOLYN.z()), COLOR));
        Vec3 feet = player.available() ? player.feet().orElse(null) : null;
        boolean waits = ground.waits();
        boolean there = feet != null && feet.distanceTo(GWENDOLYN) < 4;
        var next = feet == null || waits || there ? WalkedPaths.Route.NONE : trail.to(feet, GWENDOLYN);
        if (!waits) ground.lead(!next.isEmpty() || there && ground.leads());
        draw(next);
    }

    private void draw(WalkedPaths.Route next) {
        if (next == way) return;
        way = next;
        path.set(next.lines(COLOR, false));
    }

    private void unmark() {
        if (marker != null) marker.close();
        marker = null;
    }

    /** {@code 4h 12m} or {@code 24m}. */
    static String time(long minutes) {
        return minutes < 1 ? "0m" : SkyblockCalendar.countdown(minutes * 60);
    }
}
