package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.schedule.Scheduler;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Hollow Wand's Ichor Pool: a ring where it stands and the seconds it has left. Your own from the cast line, and
 * in Kuudra a teammate's from the party line other mods write. Your place can go to the party with the Share key.
 */
final class IchorPools {
    /** Source: Athen IchorPool.kt, IQ AbilityAnnounceFeature.java; OBSERVED */
    static final TextPattern CAST = TextPattern.anchored("chat.combat.ichor_cast", "Ichor Pool",
            "\\s*Casting Spell: Ichor Pool!\\s*", "Casting Spell: Ichor Pool!");
    /** Source: Athen IchorPool.kt (the line it writes and reads); OBSERVED */
    static final TextPattern PARTY = TextPattern.anchored("chat.combat.ichor_party", "Ichor pool",
            "Party > (?:\\[[^\\]]{1,16}] )?\\w{1,16}(?: [ቾ⚒])?: Ichor pool casted at"
                    + " (?<x>-?\\d{1,5}) (?<y>-?\\d{1,3}) (?<z>-?\\d{1,5})",
            "Party > [MVP+] Alex: Ichor pool casted at -101 79 -106");
    static final ValueKey<Long> SECONDS = ValueKey.of("combat.ichor_pool_seconds", Long.class);
    static final ValueKey<Boolean> INSIDE = ValueKey.of("combat.ichor_pool_inside", Boolean.class);
    /** Both from the wikis. The wand itself names only the spell and its 30 stacks (Skysoft items.json). */
    static final double RADIUS = 8;
    static final long LASTS = 20_000;
    /** Two lines about one pool, and further away than anybody fights together. */
    private static final double SAME = 3, FAR = 100;
    private static final int MOST = 5;

    private record Pool(Vec3 centre, long ends) {}

    private record Seen(List<Pool> pools, long seconds, boolean inside, int color) {}

    private final InstantSource clock;
    private final Values values;
    private final Settings settings;
    private final Scheduler scheduler;
    private final PlayerPosition player;
    private final WorldShapes.Handle shapes;
    private final ShareOffers.Handle offers;
    private final ValuePublisher<Long> seconds;
    private final ValuePublisher<Boolean> inside;
    private final AbilityAreaRing ring = new AbilityAreaRing(RADIUS);
    private final List<Pool> pools = new ArrayList<>(MOST);
    private Subscription timer;
    private Seen drawn;
    private long casts;

    IchorPools(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        scheduler = context.scheduler();
        player = context.service(PlayerPosition.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        offers = context.own(context.service(ShareOffers.class).open(context.featureId(), sent -> { }));
        seconds = context.own(values.publish(SECONDS));
        inside = context.own(values.publish(INSIDE));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), CAST, match -> cast()));
        context.own(chat.on(context.featureId(), PARTY, match -> {
            if (kuudra()) add(new Vec3(Long.parseLong(match.group("x")) + .5, Long.parseLong(match.group("y")),
                    Long.parseLong(match.group("z")) + .5));
        }));
        for (var place : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER)) {
            context.own(values.observe(place, ignored -> clear()));
        }
        context.own(settings.onChange(AbilityAreas.ICHOR, on -> {
            if (!on) clear();
        }));
        context.own(settings.onChange(AbilityAreas.ICHOR_COLOR, ignored -> {
            if (timer != null) update();
        }));
    }

    private boolean kuudra() {
        return "kuudras_hollow".equals(Islands.id(values.get(SkyblockValues.ISLAND).orElse("")));
    }

    private void cast() {
        Vec3 feet = player.feet().orElse(null);
        if (feet == null || !settings.get(AbilityAreas.ICHOR)) return;
        long x = (long) Math.floor(feet.x()), y = (long) Math.floor(feet.y()), z = (long) Math.floor(feet.z());
        Vec3 centre = new Vec3(x + .5, y, z + .5);
        // Your own line is always a new pool, also where the last one still lies.
        pools.removeIf(pool -> pool.centre.distanceTo(centre) <= SAME);
        add(centre);
        if (kuudra()) offers.set(new ShareOffers.Offer("pool" + ++casts, "Ichor Pool", ShareOffers.Channel.PARTY,
                "Ichor pool casted at " + x + " " + y + " " + z, 8_000, true));
    }

    private void add(Vec3 centre) {
        long now = clock.millis();
        Optional<Vec3> feet = player.feet();
        if (!settings.get(AbilityAreas.ICHOR) || feet.isEmpty() || feet.get().distanceTo(centre) > FAR) return;
        // Your own line comes back from the party; the pool keeps the time of the cast.
        for (Pool pool : pools) if (pool.centre.distanceTo(centre) <= SAME && pool.ends > now) return;
        if (pools.size() == MOST) pools.removeFirst();
        pools.add(new Pool(centre, now + LASTS));
        if (timer == null) timer = scheduler.every(2, this::update);
        update();
    }

    private void update() {
        long now = clock.millis();
        pools.removeIf(pool -> pool.ends <= now);
        if (pools.isEmpty()) {
            clear();
            return;
        }
        Vec3 feet = player.feet().orElse(null);
        long longest = 0, within = 0;
        for (Pool pool : pools) {
            long left = (pool.ends - now + 999) / 1000;
            longest = Math.max(longest, left);
            if (feet != null && Math.abs(feet.y() - pool.centre.y()) <= 4 && flat(feet, pool.centre) <= RADIUS) {
                within = Math.max(within, left);
            }
        }
        // The pool you stand in counts, else the one that lasts longest.
        var next = new Seen(List.copyOf(pools), within > 0 ? within : longest, within > 0, color());
        if (next.equals(drawn)) return;
        drawn = next;
        seconds.set(next.seconds);
        inside.set(next.inside);
        draw(next, now);
    }

    private static double flat(Vec3 a, Vec3 b) {
        return Math.hypot(a.x() - b.x(), a.z() - b.z());
    }

    private int color() {
        String text = settings.get(AbilityAreas.ICHOR_COLOR);
        return SupplyGuide.color(text.length() == 6 ? "FF" + text : text, AbilityAreas.ICHOR_COLOR.defaultValue());
    }

    private void draw(Seen seen, long now) {
        var picture = new ArrayList<Shape>();
        // Pale once you are in it: then it only says where the edge is.
        int argb = seen.inside ? seen.color >>> 25 << 24 | seen.color & 0xFFFFFF : seen.color;
        for (Pool pool : seen.pools) {
            picture.addAll(ring.lines(pool.centre, argb));
            picture.add(new Shape.Label(pool.centre.add(0, 1.5, 0), "Ichor · " + (pool.ends - now + 999) / 1000 + "s",
                    seen.color, false, false));
        }
        shapes.set(picture);
    }

    private void clear() {
        pools.clear();
        offers.clear();
        if (timer == null) return;
        timer.close();
        timer = null;
        drawn = null;
        shapes.set(List.of());
        seconds.clear();
        inside.clear();
    }
}
