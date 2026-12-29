package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "fishing.creature_routes", islands = {"foraging_2", "galatea", "lotus_atoll"})
public final class CreatureRoutes implements Feature {
    private static final String PREFIX = "fishing.creature_routes.";
    static final Setting<Boolean> ENABLED = Setting.toggle(PREFIX + "enabled", true);
    public static final Setting<Boolean> NESSIE = Setting.toggle(PREFIX + "nessie", true);
    public static final Setting<Boolean> MARKER = Setting.toggle(PREFIX + "nessie_marker", true).onlyIf(NESSIE);
    public static final Setting<Boolean> READY = Setting.toggle(PREFIX + "nessie_ready", true).onlyIf(NESSIE);
    public static final Setting<Boolean> PUDDLE = Setting.toggle(PREFIX + "puddle", true);
    public static final Setting<Long> DELAY = Setting.wholeNumber(PREFIX + "puddle_seconds", 40, 30, 50).onlyIf(PUDDLE);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Boolean> SHARE = Setting.toggle(PREFIX + "share", true);

    static final ValueKey<String> DESTINATION = ValueKey.of("fishing.nessie_destination", String.class);
    static final ValueKey<Long> SECONDS = ValueKey.of("fishing.puddle_seconds", Long.class);
    static final ValueKey<Long> HOPS = ValueKey.of("fishing.puddle_hops", Long.class);
    static final Id FOUND = Id.of("fishing.nessie_destination");
    static final Id AGAIN = Id.of("fishing.nessie_ready");
    static final Id SOON = Id.of("fishing.puddle_soon");

    private final NessieRoute route = new NessieRoute();
    private final PuddleRide rides = new PuddleRide();
    private Settings settings;
    private InstantSource clock;
    private Mobs mobs;
    private Subscription need;
    private Alerts alerts;
    private Triggers triggers;
    private WorldShapes.Handle shapes;
    private ShareOffers.Handle offers;
    private ValuePublisher<String> destination;
    private ValuePublisher<Long> seconds;
    private ValuePublisher<Long> hops;
    private boolean galatea;
    private boolean casting;
    private long until = Long.MIN_VALUE;
    private int markers;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        for (var setting : List.of(NESSIE, MARKER, READY, PUDDLE, DELAY, SOUND, SHARE)) settings.get(setting);
        clock = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        destination = context.own(values.publish(DESTINATION));
        seconds = context.own(values.publish(SECONDS));
        hops = context.own(values.publish(HOPS));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        var owner = context.featureId();
        offers = context.own(context.service(ShareOffers.class).open(owner, ignored -> {}));
        context.own(() -> request(false));
        String island = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        galatea = island.equals("galatea");
        if (galatea) {
            casting = values.get(SkyblockValues.BOBBER_TENTHS).isPresent();
            context.own(values.observe(SkyblockValues.BOBBER_TENTHS, next -> {
                if (casting == next.isPresent()) return;
                casting = next.isPresent();
                if (!casting) until = clock.millis() + 300_000;
                refresh();
            }));
            context.on(MobDied.class, death -> {
                route.died(death.id());
                refresh();
            });
        } else if (island.equals("lotus_atoll")) {
            var chat = context.service(ChatPatterns.class);
            var catchLine = SeaCreatureSpecies.PATTERNS.get(SeaCreatureCatalog.byKey("puddle_jumper").orElseThrow());
            context.own(chat.on(owner, catchLine, match -> {
                if (!settings.get(PUDDLE)) return;
                long now = clock.millis();
                rides.tick(now, settings.get(DELAY), this::warn);
                rides.caught(now);
                publishRide(now);
            }));
            context.own(chat.on(owner, CreatureRoutePatterns.LAST, match -> {
                refresh();
                rides.hooked(clock.millis(), this::warn);
            }));
            context.own(chat.on(owner, CreatureRoutePatterns.PERFECT, match -> {
                rides.perfect();
                refresh();
            }));
        }
        context.on(MobsUpdated.class, this::read);
        for (var toggle : List.of(NESSIE, MARKER, SHARE, PUDDLE)) {
            context.own(settings.onChange(toggle, ignored -> refresh()));
        }
        context.scheduler().every(4, () -> {
            if (need != null) refresh();
        });
        refresh();
    }

    private void request(boolean active) {
        if (active && need == null) need = mobs.need();
        if (!active && need != null) {
            need.close();
            need = null;
        }
    }

    private void refresh() {
        long now = clock.millis();
        if (galatea) {
            request(settings.get(NESSIE) && (casting || now < until));
            if (need == null) route.clear();
            else route.expire(now);
            if (need == null || !settings.get(SHARE)) offers.clear();
            show(now);
        } else {
            if (!settings.get(PUDDLE)) rides.clear();
            if (rides.running()) rides.tick(now, settings.get(DELAY), this::warn);
            publishRide(now);
        }
    }

    private void publishRide(long now) {
        request(rides.running());
        if (rides.running()) seconds.set(rides.seconds(now));
        else seconds.clear();
        if (rides.hops() > 0) hops.set(rides.hops());
        else hops.clear();
    }

    private void read(MobsUpdated event) {
        if (need == null) return;
        long now = clock.millis();
        if (galatea) {
            if (!casting && now >= until) {
                refresh();
                return;
            }
            for (var mob : event.mobs()) {
                var change = route.read(mob, now);
                if (change != null) {
                    show(now);
                    announce(change);
                }
            }
            // A first sighting at the entrance changes the marker without emitting news.
            show(now);
        } else {
            rides.tick(now, settings.get(DELAY), this::warn);
            rides.read(mobs.nameTags(), now, this::warn);
            publishRide(now);
        }
    }

    private void show(long now) {
        var delve = NessieRoute.DELVE;
        var dragon = NessieRoute.DRAGON;
        if (route.active(delve, now, false)) destination.set(delve.name());
        else if (route.active(dragon, now, false)) destination.set(dragon.name());
        else destination.clear();
        int next = 0;
        if (settings.get(MARKER)) {
            if (route.active(delve, now, true)) next |= 1;
            if (route.active(dragon, now, true)) next |= 2;
        }
        if (markers == next) return;
        markers = next;
        List<Shape.Label> labels = new ArrayList<>();
        if ((next & 1) != 0) labels.add(label(delve));
        if ((next & 2) != 0) labels.add(label(dragon));
        shapes.set(labels);
    }

    private static Shape.Label label(NessieRoute.Mouth mouth) {
        return new Shape.Label(mouth.point().add(0, 2, 0), "Nessie · " + mouth.name(), 0xff66ccff, false, true);
    }

    private void announce(NessieRoute.Change change) {
        String name = change.mouth().name();
        if (change.ready()) {
            if (settings.get(READY)) alerts.line("Nessie can be hit again", 2);
            triggers.fire(AGAIN, Map.of("destination", name));
            return;
        }
        alerts.notice("minecraft:prismarine_crystals", "Nessie · goes to " + name, 4);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.BELL);
        if (settings.get(SHARE)) offers.set(new ShareOffers.Offer("nessie" + change.id(), "Nessie",
                ShareOffers.Channel.PARTY, "Nessie is swimming to the " + name, 60_000, true));
        triggers.fire(FOUND, Map.of("destination", name));
    }

    private void warn(PuddleRide.Warning warning) {
        String text = warning.source().equals("landing") ? "loot in 13s" : "lands soon";
        alerts.notice("PUDDLE_JUMPER_HOOK|minecraft:lily_pad", "Puddle Jumper · " + text, 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.BELL);
        triggers.fire(SOON, Map.of("seconds", warning.seconds(), "source", warning.source()));
    }
}
