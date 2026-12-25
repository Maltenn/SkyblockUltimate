package io.github.maltenn.skyblockultimate.domain.world;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.EntityLook;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * Notes what each named NPC, boss and mob looks like, once per look and recording (issue #95), so
 * quest menus can draw it. Real players stay out: not their bodies, not a skin one of them wears
 * and not a name with one of theirs in it, such as a pet's or a summon's.
 */
public final class LookNotes {
    /** What is drawn of one body. */
    public record Body(String type, String skin, boolean slim, String head, List<EntityLook.Worn> worn) {}

    /** The real players the client knows of: their names, and the texture ids of their skins. */
    public record People(Set<String> names, Set<String> skins) {}

    /** A boss changes what it wears during a fight; more looks than this of one name add nothing. */
    static final int LOOKS_PER_NAME = 8;
    static final int LIMIT = 3000;

    /** "Player's Ender Dragon", "Throwpos' Green Jerry": the first word belongs to a player. Arachne's own mobs do not. */
    private static final Pattern OWNED = Pattern.compile("(?:^|.*\\W)(?!Arachne\\W)\\w{1,16}(?:['\u2019]s|s['\u2019]) .*");

    private final MobReader reader;
    private final Set<EntityLook> noted = new HashSet<>();
    private final Map<String, Integer> perName = new HashMap<>();

    public LookNotes(PatternCatalog patterns) {
        reader = new MobReader(patterns);
    }

    /** Forgets what was noted: every recording is complete by itself. */
    public void clear() {
        noted.clear();
        perName.clear();
    }

    /**
     * The looks seen for the first time.
     *
     * @param seen name tags and bodies; a real player's body has the kind {@code player}, every other {@code mob}
     * @param bodies the body of an entity id; empty for a real player, or while its skin is still loading
     * @param people asked for only when there is a new look
     */
    public List<EntityLook> note(Facts.Entities seen, IntFunction<Optional<Body>> bodies, Supplier<People> people) {
        List<EntityLook> news = new ArrayList<>();
        People known = null;
        for (Mob mob : reader.read(seen)) {
            if (noted.size() >= LIMIT) {
                break;
            }
            if (mob.box().isEmpty() || OWNED.matcher(mob.name()).matches()
                    || perName.getOrDefault(mob.name(), 0) >= LOOKS_PER_NAME) {
                continue;
            }
            Body body = bodies.apply(mob.id()).orElse(null);
            if (body == null) {
                continue;
            }
            EntityLook look = new EntityLook(mob.name(), body.type(), mob.boss(), body.skin(), body.slim(), body.head(),
                    body.worn());
            if (noted.contains(look)) {
                continue;
            }
            known = known == null ? people.get() : known;
            if (named(mob.name(), known.names()) || named(mob.name(), Set.of(seen.self()))
                    || body.skin() != null && known.skins().contains(body.skin())
                    || body.head() != null && known.skins().contains(body.head())) {
                continue;
            }
            noted.add(look);
            perName.merge(mob.name(), 1, Integer::sum);
            news.add(look);
        }
        return news;
    }

    /** Whether one of the players' names is a word of this name. */
    private static boolean named(String name, Set<String> players) {
        String lower = name.toLowerCase(Locale.ROOT);
        for (String player : players) {
            String who = player.toLowerCase(Locale.ROOT);
            if (!who.isEmpty() && lower.contains(who)
                    && Pattern.compile("(?<!\\w)" + Pattern.quote(who) + "(?!\\w)").matcher(lower).find()) {
                return true;
            }
        }
        return false;
    }
}
