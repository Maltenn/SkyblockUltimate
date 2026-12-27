package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Only the new mob's visible tag and the received pet's own data are read. Nothing hidden is revealed.
 * Within three seconds the type replaces MiningEvents' generic title. Only Scatha adds a sound.
 * The pet title replaces the everyday drop alert silently so its bell plays just once.
 */
@RegisterFeature(id = "mining.scatha", islands = {MiningTab.CRYSTAL_HOLLOWS})
public final class Scatha implements Feature {
    private static final String ID = "mining.scatha";
    public static final Setting<Boolean> TYPE_ALERT = Setting.toggle(ID + ".type_alert", true);
    public static final Setting<Boolean> PET_TITLE = Setting.toggle(ID + ".pet_title", false);
    public static final Setting<Boolean> READY_ALERT = Setting.toggle(ID + ".ready_alert", false);
    public static final Setting<Boolean> COUNT_KILLS = Setting.toggle(ID + ".count_kills", true);
    /** Blocks before the bedrock around the Hollows, 0 for never. */
    public static final Setting<Long> EDGE = Setting.wholeNumber(ID + ".edge", 8, 0, 32).main();
    public static final Setting<Long> RANGE = Setting.wholeNumber(ID + ".range", 12, 4, 32);
    public static final Setting<Long> COOLDOWN_SECONDS = Setting.wholeNumber(ID + ".cooldown_seconds", 30, 10, 120);

    public static final ValueKey<Long> WORM_COOLDOWN = ValueKey.of("mining.worm_cooldown", Long.class);
    public static final ValueKey<String> WORM_LAST = ValueKey.of("mining.worm_last", String.class);
    public static final ValueKey<Long> WORMS_SESSION = ValueKey.of("mining.worms_session", Long.class);
    public static final ValueKey<Long> SCATHAS_SESSION = ValueKey.of("mining.scathas_session", Long.class);
    public static final ValueKey<Long> SCATHAS_TOTAL = ValueKey.of("mining.scathas_total", Long.class);
    public static final ValueKey<Long> WORMS_SINCE_SCATHA = ValueKey.of("mining.worms_since_scatha", Long.class);
    public static final ValueKey<Long> SCATHAS_SINCE_PET = ValueKey.of("mining.scathas_since_pet", Long.class);
    public static final ValueKey<Long> SCATHA_PETS_TOTAL = ValueKey.of("mining.scatha_pets_total", Long.class);
    public static final ValueKey<String> SCATHA_LAST_PET = ValueKey.of("mining.scatha_last_pet", String.class);

    private ValuePublisher<Long> wormCooldown;
    private ValuePublisher<String> wormLast;
    private ValuePublisher<Long> wormsSession;
    private ValuePublisher<Long> scathasSession;
    private ValuePublisher<Long> scathasTotal;
    private ValuePublisher<Long> wormsSinceScatha;
    private ValuePublisher<Long> scathasSincePet;
    private ValuePublisher<Long> scathaPetsTotal;
    private ValuePublisher<String> scathaLastPet;

    private record Drop(long until, long magicFind, long before, long count) {}

    private HelmetDrops helmet;
    /** The pet can arrive while the helmet still decides. */
    private Rarity early;

    private final ScathaClock clock = new ScathaClock();
    private final HollowsEdge edge = new HollowsEdge();
    private final Set<Integer> known = new HashSet<>();
    private InstantSource time;
    private Tracker tracker;
    private Mobs mobs;
    private Subscription need;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private boolean notified;
    private Drop drop;

    @Override
    public void activate(FeatureContext context) {
        time = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        context.own(tracker.onReset(this::counts));
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        Values values = context.service(Values.class);
        wormCooldown = context.own(values.publish(WORM_COOLDOWN));
        wormLast = context.own(values.publish(WORM_LAST));
        wormsSession = context.own(values.publish(WORMS_SESSION));
        scathasSession = context.own(values.publish(SCATHAS_SESSION));
        scathasTotal = context.own(values.publish(SCATHAS_TOTAL));
        wormsSinceScatha = context.own(values.publish(WORMS_SINCE_SCATHA));
        scathasSincePet = context.own(values.publish(SCATHAS_SINCE_PET));
        scathaPetsTotal = context.own(values.publish(SCATHA_PETS_TOTAL));
        scathaLastPet = context.own(values.publish(SCATHA_LAST_PET));

        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reset()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> reset()));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> reset()));
        context.own((Subscription) this::release);
        context.own(settings.onChange(TYPE_ALERT, ignored -> refresh()));
        context.own(settings.onChange(COUNT_KILLS, ignored -> refresh()));
        refresh();
        counts();

        ChatPatterns chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), MiningEvents.WORM, ignored -> spawn()));
        context.own(chat.on(context.featureId(), ScathaPatterns.PET_DROP, match -> {
            if ("Scatha".equals(match.group("pet"))) {
                long at = time.millis();
                early = null;
                helmet.offer("Scatha", settled -> pet(match.group("mf") == null ? -1 : match.number("mf"),
                        settled.outcome().count(1), at));
            }
        }));
        context.on(MobsUpdated.class, ignored -> resolve());
        context.on(KillCredited.class, kill -> death(kill.death()));
        context.on(ItemGained.class, this::gain);
        PlayerPosition position = context.service(PlayerPosition.class);
        context.on(BlockMined.class, ignored -> edge.mined(time.millis()));
        context.scheduler().every(5, () -> position.feet().ifPresent(feet ->
                edge.walk(feet, time.millis(), settings.get(EDGE).intValue()).ifPresent(left ->
                        alerts.urgent(left == 0 ? "At the edge" : left == 1 ? "Edge in 1 block" : "Edge in " + left + " blocks", 2.5))));
        context.scheduler().every(20, this::tick);
        helmet = HelmetDrops.open(context);
    }

    private void refresh() {
        if (settings.get(TYPE_ALERT) || settings.get(COUNT_KILLS)) {
            if (need == null) need = mobs.need();
        } else {
            release();
        }
    }

    private void release() {
        if (need != null) need.close();
        need = null;
    }

    private void reset() {
        clock.clear();
        edge.clear();
        known.clear();
        drop = null;
        wormCooldown.clear();
        wormLast.clear();
        scathaLastPet.clear();
        counts();
    }

    private void counts() {
        wormsSession.set((long) tracker.session("worms"));
        scathasSession.set((long) tracker.session("scathas"));
        scathasTotal.set((long) tracker.total("scathas"));
        wormsSinceScatha.set((long) tracker.total("worms_since_scatha"));
        scathasSincePet.set((long) tracker.total("scathas_since_pet"));
        scathaPetsTotal.set((long) tracker.total("pets"));
    }

    private void spawn() {
        if (clock.pending()) typed("unknown");
        long now = time.millis();
        clock.cooldownSeconds(settings.get(COOLDOWN_SECONDS));
        clock.onSpawnLine(now);
        notified = false;
        tracker.add("spawns", 1);
        wormCooldown.set(clock.left(now));
        triggers.fire(Id.of("mining.worm_spawned"), Map.of("kind", "unknown"));
    }

    private void resolve() {
        if (!clock.pending()) return;
        if (clock.expired(time.millis())) {
            typed("unknown");
            return;
        }
        mobs.player().flatMap(player -> WormRead.sight(mobs.nearby(), mobs.nameTags(), player,
                settings.get(RANGE), known)).ifPresent(sight -> {
            known.add(sight.id());
            WormKind kind = sight.kind();
            tracker.add(kind.id() + "s", 1);
            if (kind == WormKind.SCATHA) {
                tracker.replace("worms_since_scatha", 0);
                tracker.add("scathas_since_pet", 1);
            } else {
                tracker.add("worms_since_scatha", 1);
            }
            counts();
            typed(kind.id());
            if (settings.get(TYPE_ALERT)) {
                alerts.notice("minecraft:stone", kind.title(), 2.5);
                if (kind == WormKind.SCATHA) alerts.sound(Alerts.Sound.MOB);
            }
        });
    }

    private void typed(String kind) {
        clock.resolved();
        wormLast.set(kind);
        triggers.fire(Id.of("mining.worm_type"), Map.of("kind", kind,
                "streak", (long) tracker.total("worms_since_scatha")));
    }

    private void death(MobDied event) {
        if (!settings.get(COUNT_KILLS)) return;
        WormRead.kind(event.name()).or(() -> event.lines().stream()
                .flatMap(line -> WormRead.kind(line).stream()).findFirst()).ifPresent(kind -> {
            tracker.add(kind.id() + "_kills", 1);
            triggers.fire(Id.of("mining.worm_killed"), Map.of("kind", kind.id()));
        });
    }

    private void pet(long magicFind, long count, long at) {
        if (count == 0) return;
        if (drop != null) finish(null);
        drop = new Drop(at + 5000, magicFind, (long) tracker.total("scathas_since_pet"), count);
        tracker.add("pets", count);
        tracker.replace("scathas_since_pet", 0);
        counts();
        if (early != null) finish(early);
    }

    private void gain(ItemGained item) {
        if (drop == null) {
            WormRead.petRarity(item.priceKey()).ifPresent(rarity -> early = rarity);
            return;
        }
        if (time.millis() >= drop.until()) finish(null);
        else WormRead.petRarity(item.priceKey()).ifPresent(this::finish);
    }

    private void finish(Rarity rarity) {
        Drop pending = drop;
        drop = null;
        String word = rarity == null ? "unknown" : rarity.name().toLowerCase(Locale.ROOT);
        if (rarity != null) tracker.add("pets_" + word, pending.count());
        scathaLastPet.set(word);
        if (settings.get(PET_TITLE)) alerts.notice("minecraft:stone", rarity == null ? "Scatha Pet!" : MiningTab.titleCase(rarity.name()) + " Scatha Pet!", 4);
        triggers.fire(Id.of("mining.scatha_pet"), Map.of("rarity", word, "magic_find", pending.magicFind(),
                "scathas_before", pending.before()));
    }

    private void tick() {
        long now = time.millis();
        if (drop != null && now >= drop.until()) finish(null);
        if (clock.expired(now)) typed("unknown");
        if (!clock.started() || notified) return;
        wormCooldown.set(clock.left(now));
        if (clock.ready(now)) {
            notified = true;
            triggers.fire(Id.of("mining.worm_ready"), Map.of());
            if (settings.get(READY_ALERT)) {
                alerts.notice("minecraft:stone", "Next worm can spawn", 1.5);
                alerts.sound(Alerts.Sound.PING);
            }
        }
    }
}
