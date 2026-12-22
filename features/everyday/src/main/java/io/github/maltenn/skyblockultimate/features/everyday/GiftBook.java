package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.features.everyday.GiftPatterns.Reward;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** One profile session. Only explicit refund messages reverse placements, never inventory gains. */
final class GiftBook {
    static final long HELD_MS = 2_000, REFUND_MS = 120_000, DUP_MS = 500;
    static final Set<String> IDS = Set.of("WHITE_GIFT", "GREEN_GIFT", "RED_GIFT", "PARTY_GIFT");
    private record Use(String id, long time) {}

    private final ArrayDeque<Use> recent = new ArrayDeque<>();
    private final Map<String, Long> seen = new HashMap<>();
    private final Map<String, Long> heldAt = new HashMap<>();
    final Map<String, Long> used = new HashMap<>();
    final Map<String, Long> rarities = new HashMap<>();
    final Map<String, Long> items = new HashMap<>();
    final Map<String, Long> itemLines = new HashMap<>();
    final Map<String, Long> skills = new HashMap<>();
    long uses, rewards, coins, xp, stars, unique, given;
    boolean synced;
    Reward last;
    private String hand = "";
    private long until = Long.MIN_VALUE;

    void held(String id, long now) {
        if (holding()) heldAt.put(hand, now);
        hand = IDS.contains(id) ? id : "";
        if (holding()) heldAt.put(hand, now);
    }

    boolean holding() {
        return !hand.isEmpty();
    }

    boolean lost(String id, int count, long now) {
        Long time = heldAt.get(id);
        if (count != 1 || time == null || now - time > HELD_MS) return false;
        touch(now);
        recent.addLast(new Use(id, now));
        used.merge(id, 1L, Long::sum);
        uses++;
        return true;
    }

    boolean refund(long now) {
        touch(now);
        var use = recent.pollLast();
        if (use == null) return false;
        used.merge(use.id(), -1L, Long::sum);
        uses--;
        return true;
    }

    boolean reward(Reward reward, long now) {
        touch(now);
        seen.values().removeIf(time -> now - time >= DUP_MS);
        if (seen.putIfAbsent(reward.line(), now) != null) return false;
        last = reward;
        rewards++;
        rarities.merge(reward.rarity(), 1L, Long::sum);
        switch (reward.kind()) {
            case "coins" -> coins += reward.amount();
            case "xp" -> {
                xp += reward.amount();
                skills.merge(reward.item(), reward.amount(), Long::sum);
            }
            default -> {
                items.merge(reward.item(), reward.amount(), Long::sum);
                itemLines.merge(reward.item(), 1L, Long::sum);
            }
        }
        return true;
    }

    void northStars(long n, long now) {
        touch(now);
        stars += n;
    }

    void unique(String name, long now) {
        touch(now);
        unique++;
        given++;
    }

    void synced(long count, long now) {
        touch(now);
        unique = count;
        synced = true;
    }

    boolean active(long now) {
        return holding() || now < until;
    }

    private void touch(long now) {
        until = now + 180_000;
        while (!recent.isEmpty() && now - recent.getFirst().time() > REFUND_MS) recent.removeFirst();
    }
}
