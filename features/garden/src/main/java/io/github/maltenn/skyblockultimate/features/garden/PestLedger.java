package io.github.maltenn.skyblockultimate.features.garden;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Groups successive distinct items, retaining the original kill time for other rewards. */
final class PestLedger {
    static final long GROUP_MS = 1000;
    static final long RARE_MS = 3000;

    record Loot(String pest, boolean newKill) {}
    record Pending(String item, long time) {}

    private final Set<String> items = new HashSet<>();
    private final List<Pending> pending = new ArrayList<>();
    private String previous;
    private long lastLine;
    private long killed;

    static String pestId(String name) {
        return GardenPatterns.PEST.compiled().matcher(name).matches()
                ? name.toLowerCase(Locale.ROOT).replace(' ', '_') : "unknown";
    }

    Loot loot(String pest, String item, long count, long now) {
        boolean fresh = !pest.equals(previous) || now - lastLine > GROUP_MS || items.contains(item);
        if (fresh) {
            items.clear();
            killed = now;
        }
        previous = pest;
        lastLine = now;
        items.add(item);
        return new Loot(pestId(pest), fresh);
    }

    boolean recentKill(long now, long windowMs) {
        return previous != null && now >= killed && now - killed <= windowMs;
    }

    Optional<String> rare(String item, long now) {
        if (recentKill(now, RARE_MS)) return Optional.of(pestId(previous));
        pending.add(new Pending(item, now));
        return Optional.empty();
    }

    List<Pending> claim(String pest, long now) {
        return drain(now, false);
    }

    List<Pending> expire(long now) {
        return drain(now, true);
    }

    private List<Pending> drain(long now, boolean expired) {
        List<Pending> result = new ArrayList<>();
        pending.removeIf(drop -> {
            if ((now - drop.time > RARE_MS) != expired) return false;
            result.add(drop);
            return true;
        });
        return result;
    }
}
