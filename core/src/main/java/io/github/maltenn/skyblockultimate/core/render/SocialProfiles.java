package io.github.maltenn.skyblockultimate.core.render;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

/** Minecraft profile rules, independent of tab display names and server text. */
public final class SocialProfiles {
    private SocialProfiles() {}

    public static boolean accountName(String name) {
        if (name == null || name.isEmpty() || name.length() > 16) return false;
        for (int i = 0; i < name.length(); i++) {
            char ch = name.charAt(i);
            if (ch != '_' && !(ch >= 'a' && ch <= 'z') && !(ch >= 'A' && ch <= 'Z')
                    && !(ch >= '0' && ch <= '9')) return false;
        }
        return true;
    }

    /** Protected profiles always win. Prefer an account UUID over an alias, retaining unknown versions alone. */
    public static Set<UUID> excluded(Collection<UUID> ids, Function<UUID, String> names, Predicate<UUID> protectedId) {
        var winners = new HashMap<String, UUID>();
        var excluded = new HashSet<UUID>();
        for (UUID id : ids) {
            String name = names.apply(id);
            if (name == null) continue;
            boolean keep = protectedId.test(id);
            if (!keep && (!accountName(name) || id.version() == 2)) {
                excluded.add(id);
                continue;
            }
            String key = name.toLowerCase(Locale.ROOT);
            UUID prior = winners.putIfAbsent(key, id);
            if (prior == null || prior.equals(id)) continue;
            boolean priorProtected = protectedId.test(prior);
            if (keep || (!priorProtected && id.version() == 4 && prior.version() != 4)) {
                if (!priorProtected) excluded.add(prior);
                winners.put(key, id);
            } else {
                excluded.add(id);
            }
        }
        return excluded;
    }
}
