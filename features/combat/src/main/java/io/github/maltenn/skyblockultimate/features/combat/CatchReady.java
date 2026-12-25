package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Says when to stop hitting: a Pocket Black Hole can capture a shard from a mob below 10% health, and a huntaxe
 * never kills. Works only while one of them is in hand. It knows the health, not whether the mob has a shard.
 */
@RegisterFeature(id = "combat.catch_ready")
public final class CatchReady implements Feature {
    private static final String PREFIX = "combat.catch_ready.";
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 16, 4, 32);
    public static final Setting<String> COLOR = Setting.color(PREFIX + "color", "FF55FFFF");

    /** Ids as recorded live: the five huntaxes from Worn to Prime, and the Black Holes (the small one: SkyHanni-REPO). */
    private static final Set<String> TOOLS = Set.of("VENATOR_GENESIS", "SILVA_DOMINUS", "CURSUS_FERAE", "APEX_PRAEDATOR",
            "NEX_TITANUM", "SMALL_POCKET_BLACK_HOLE", "MEDIUM_POCKET_BLACK_HOLE", "LARGE_POCKET_BLACK_HOLE");
    /** "Monsters below 10% HP can even get their Shard captured!", the same on all three Black Holes. */
    private static final int PERCENT = 10;
    private static final int MAX = 12;

    private Mobs mobs;
    private Settings settings;
    private Alerts alerts;
    private WorldShapes.Handle marks;
    private Subscription need;
    private List<Shape> shown = List.of();
    /** Seen at 10% or more with the tool in hand, so a mob that is low at first sight is no news. */
    private final Set<Integer> above = new HashSet<>();
    private final Set<Integer> struck = new HashSet<>();
    private final Set<Integer> told = new HashSet<>();

    @Override
    public void activate(FeatureContext context) {
        mobs = context.service(Mobs.class);
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        marks = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) this::rest);
        Values values = context.service(Values.class);
        context.own(values.observe(SkyblockValues.HELD_ITEM, this::hold));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> forget()));
        context.on(EntityAttacked.class, event -> {
            if (need != null) struck.add(event.id());
        });
        context.on(MobsUpdated.class, this::update);
        hold(values.get(SkyblockValues.HELD_ITEM));
    }

    private void hold(Optional<SkyblockItem> item) {
        if (item.filter(held -> TOOLS.contains(held.id())).isEmpty()) {
            rest();
        } else if (need == null) {
            need = mobs.need();
        }
    }

    private void rest() {
        if (need == null) return;
        need.close();
        need = null;
        forget();
    }

    private void forget() {
        above.clear();
        struck.clear();
        told.clear();
        draw(List.of());
    }

    private void update(MobsUpdated event) {
        if (need == null) return;
        Vec3 player = mobs.player().orElse(null);
        if (player == null) {
            forget();
            return;
        }
        long range = settings.get(RANGE);
        int color = ColorCode.of(settings.get(COLOR), COLOR);
        List<Shape> low = new ArrayList<>();
        Set<Integer> here = new HashSet<>();
        boolean news = false;
        for (Mob mob : event.mobs()) {
            // Without a maximum on the tag the share is a guess, and a wrong mark costs a Black Hole.
            if (mob.maxHealth().isEmpty() || !TargetPicker.eligible(mob, false, false)
                    || player.distanceTo(mob.position()) > range) continue;
            here.add(mob.id());
            long health = mob.health().getAsLong();
            if (health <= 0) continue;
            if (health * 100 >= mob.maxHealth().getAsLong() * PERCENT) {
                above.add(mob.id());
                continue;
            }
            if (above.remove(mob.id()) && struck.contains(mob.id())) news |= told.add(mob.id());
            if (low.size() < MAX) low.add(new Shape.Outline(mob.box().orElseThrow(), color, false, false));
        }
        above.retainAll(here);
        struck.retainAll(here);
        told.retainAll(here);
        draw(low);
        if (news && settings.get(SOUND)) alerts.sound(Alerts.Sound.BELL);
    }

    private void draw(List<Shape> next) {
        if (next.equals(shown)) return;
        shown = List.copyOf(next);
        marks.set(shown);
    }
}
