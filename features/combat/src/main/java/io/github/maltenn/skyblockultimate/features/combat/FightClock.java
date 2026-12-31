package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.Tier;
import java.util.Optional;

/** One quest. Only the kill message confirms an end, even if a body dies between phases. */
final class FightClock {
    /** In tenths of a second, as it is shown: a best is never "1.2s, was 1.2s". */
    record Fight(Tier tier, long millis, boolean clean) {
        Fight {
            millis = Math.round(millis / 100.0) * 100;
        }
    }

    private Tier tier;
    private boolean armed, clean, checkedTimer;
    /** The sidebar began the clock: its line comes about a second before the boss itself (178 of Marc's kills, 2026-12-30). */
    private boolean early;
    /** The name tag stands at 0 health: the kill message follows only 1.4 seconds later. */
    private boolean fallen;
    private long start = -1, missing = -1, death = -1;
    private int body = -1;
    private long sighting = -1;
    /** The last kill: for a moment its body and the sidebar's boss line are still there. */
    private long slainAt = Long.MIN_VALUE;
    private int slainBody = -1;
    private boolean oldLine;
    /** While the boss is in its cocoon the sidebar has no quest, and the fight goes on. */
    private long cocoonedAt = -1;

    private boolean justSlain(long now) {
        return now >= slainAt && slainAt != Long.MIN_VALUE && now - slainAt <= 5000;
    }

    Tier tier(long now) {
        if (missing >= 0 && now - missing > (inCocoon() ? SlayerTracker.COCOON_MILLIS : 5000)) reset();
        return tier;
    }

    private boolean inCocoon() {
        return cocoonedAt >= 0 && Math.abs(missing - cocoonedAt) <= 5000;
    }

    void cocooned(long now) {
        if (tier(now) != null) cocoonedAt = now;
    }

    Optional<Fight> running(long now) {
        if (tier(now) == null || start < 0) return Optional.empty();
        long end = fallen && now >= death && now - death <= 3000 ? death : now;
        return Optional.of(new Fight(tier, Math.max(0, end - start), clean && now >= start));
    }

    void sidebar(Optional<SlayerTracker.Quest> quest, long now) {
        tier(now);
        if (quest.isEmpty()) {
            if (tier != null && missing < 0) missing = now;
            return;
        }
        var next = Tier.parse(quest.get().boss());
        if (next == null) return;
        if (!next.equals(tier)) reset();
        tier = next;
        missing = -1;
        if (start >= 0) return;
        String progress = quest.get().progress();
        oldLine &= SlayerTracker.fighting(progress);
        if (oldLine) return;
        if (SlayerTracker.fighting(progress)) {
            // A body seen before any progress line can improve the estimate, never earn a record.
            start = sighting >= 0 && now - sighting <= 2000 ? sighting : now;
            clean = early = armed && sighting < 0;
        } else if (!progress.isBlank()) {
            armed = true;
        }
    }

    void ownBoss(int id, Optional<String> timerTag, long now) {
        if (tier(now) == null || id == slainBody && (armed || oldLine) && justSlain(now)) return;
        if (start < 0) {
            if (!armed) {
                if (sighting < 0) sighting = now;
            } else {
                start = sighting < 0 ? now : sighting;
                clean = sighting < 0;
            }
        } else if (early && now - start <= 2000) {
            start = now;
        }
        early = false;
        if (body != id) {
            body = id;
            // At 0 health the tag can move to another id; health() takes the end back if this body has some.
            if (!fallen) death = -1;
        }
        if (clean && !checkedTimer && timerTag.isPresent()) {
            checkedTimer = true;
            String tag = timerTag.get();
            int colon = tag.indexOf(':');
            int left = Integer.parseInt(tag.substring(0, colon)) * 60 + Integer.parseInt(tag.substring(colon + 1));
            int full = switch (tier.line()) {
                case ZOMBIE, SPIDER -> 180;
                case WOLF, ENDERMAN -> 240;
                case BLAZE, VAMPIRE -> 0;
            };
            if (left < full - 5) clean = false;
        }
    }

    void bossDied(int id, long now) {
        if (tier(now) != null && body == id && start >= 0 && !fallen) death = now;
    }

    /** Health on the boss's own name tag. A boss that gets health back was not dead. */
    void health(int id, long health, long now) {
        if (tier(now) == null || body != id || start < 0 || fallen == (health == 0)) return;
        fallen = health == 0;
        death = fallen ? now : -1;
    }

    Optional<Fight> slain(long now) {
        long end = death >= start && death >= 0 && death <= now && now - death <= 3000 ? death : now;
        Optional<Fight> result = tier(now) == null ? Optional.empty() : running(end);
        oldLine = true;
        slainAt = now;
        slainBody = body;
        reset();
        return result;
    }

    void failed(long now) {
        reset();
    }

    void reset() {
        tier = null;
        armed = clean = checkedTimer = early = fallen = false;
        start = missing = death = sighting = cocoonedAt = -1;
        body = -1;
    }
}
