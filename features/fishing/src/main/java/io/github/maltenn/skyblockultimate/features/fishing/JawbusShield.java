package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/**
 * Whether one Lord Jawbus can be hurt. He shields himself at 60, 40 and 20 percent of his health until his followers
 * are dead (Minecraft Wiki). Only followers seen beside him make a shield; how long it takes to fall is an estimate.
 */
final class JawbusShield {
    static final String SPECIES = "lord_jawbus";
    /** Source: Feesh EntityUtils.kt (whole tag), HpTrackableSeaCreatureTypes.kt; OBSERVED */
    static final String FOLLOWER = "Jawbus Follower";
    private static final int[] SHIELDS = {60, 40, 20};
    /** Percent of health above a shield from which it is named. */
    private static final int SOON = 5;
    private static final double BESIDE = 8, IN_SIGHT = 30;
    private static final long LOST_MILLIS = 600, FALLING_MILLIS = 2000;

    private static final class Follower {
        Instant last;
        /** Seen dying, or so close to the player that vanishing means dead. */
        boolean near;
    }

    private final Map<Integer, Follower> followers = new HashMap<>();
    private Instant falling;
    /** One of these followers left our sight alive, as far as we know. */
    private boolean unseen;

    static boolean follower(Mob mob) {
        return FOLLOWER.equalsIgnoreCase(mob.name().strip());
    }

    /** {@code nearby} are followers closer to this Jawbus than to any other. */
    void read(Vec3 jawbus, List<Mob> nearby, Vec3 player, Instant now) {
        for (Mob mob : nearby) {
            Follower known = followers.get(mob.id());
            if (mob.health().orElse(1) == 0) {
                if (known != null) known.near = true;
                continue;
            }
            if (known == null) {
                if (mob.position().distanceTo(jawbus) > BESIDE) continue;
                followers.put(mob.id(), known = new Follower());
                falling = null;
            }
            known.last = now;
            known.near = player != null && player.distanceTo(mob.position()) <= IN_SIGHT;
        }
        advance(now);
    }

    void advance(Instant now) {
        if (followers.isEmpty()) return;
        for (var it = followers.values().iterator(); it.hasNext();) {
            Follower follower = it.next();
            if (Duration.between(follower.last, now).toMillis() < LOST_MILLIS) continue;
            unseen |= !follower.near;
            it.remove();
        }
        // One that only left our sight says nothing about the shield.
        if (!followers.isEmpty()) return;
        if (!unseen) falling = now;
        unseen = false;
    }

    /** What to know now, or empty. */
    String text(Instant now) {
        if (!followers.isEmpty()) {
            return "shielded · " + followers.size() + (followers.size() == 1 ? " follower" : " followers");
        }
        if (falling != null) {
            long left = FALLING_MILLIS - Duration.between(falling, now).toMillis();
            if (left > 0) return "shield ends ~" + (left + 999) / 1000 + "s";
            falling = null;
        }
        return "";
    }

    /** The shield that comes next, once it is close. The three marks are the wiki's, not checked live. */
    static String soon(OptionalLong health, OptionalLong maximum) {
        if (health.isEmpty() || maximum.orElse(0) <= 0) return "";
        double percent = 100.0 * health.getAsLong() / maximum.getAsLong();
        for (int shield : SHIELDS) {
            if (percent > shield && percent <= shield + SOON) {
                return "shield near " + FishingProfit.compact(maximum.getAsLong() * shield / 100).replace(".0M", "M");
            }
        }
        return "";
    }
}
