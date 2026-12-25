package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.WarpList.Warp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;
import java.util.regex.Pattern;

/** Manual overrides are a separate setting. Only observed data belongs in the book on disk. */
final class LandingBook {
    enum Access { LOCKED, UNLOCKED }

    /** @param seen how often the player landed there, 0 for one that comes with the mod */
    record Landing(String id, String island, int x, int y, int z, int seen) {
        Vec3 center() {
            return new Vec3(x + .5, y + .5, z + .5);
        }

        boolean near(Landing other) {
            return other != null && center().distanceTo(other.center()) <= 4;
        }

        Landing confirmed() {
            return new Landing(id, island, x, y, z, seen == Integer.MAX_VALUE ? seen : seen + 1);
        }

        String coordinates() {
            return x + " " + y + " " + z;
        }
    }

    private static final Pattern SPACE = Pattern.compile("\\s+");
    static final String ACCESS = "access";
    /** Whether the text itself said what is locked. */
    private boolean told;
    private final Map<String, Access> access = new HashMap<>();
    private final Map<String, Landing> learned = new HashMap<>();
    private final Map<String, Landing> candidates = new HashMap<>();
    private final Map<String, Landing> manual = new HashMap<>();

    Access access(String id) { return access.get(id); }

    void access(String id, Access state) {
        access.put(id, state);
    }

    boolean learned(String id) {
        return learned.containsKey(id);
    }

    /** Unlocked here, or the player landed there and this profile has not said otherwise. */
    boolean used(String id) {
        return access.get(id) == Access.UNLOCKED || learned(id) && access.get(id) != Access.LOCKED;
    }

    /** What the player set or saw. */
    Landing landing(String id) {
        return manual.getOrDefault(id, learned.get(id));
    }

    /** The player's own landings, and the ones that come with the mod for warps the player can be expected to have. */
    List<Landing> usable(String island) {
        return WarpList.BUNDLED.on(island).stream().filter(warp -> access.get(warp.id()) != Access.LOCKED).map(warp -> {
            Landing own = landing(warp.id());
            return own != null || !warp.common() && access.get(warp.id()) != Access.UNLOCKED ? own : warp.landing();
        }).filter(Objects::nonNull).toList();
    }

    /** Returns true only when a second observation confirms a move. */
    boolean learn(Warp warp, int x, int y, int z) {
        String id = warp.id();
        access(id, Access.UNLOCKED);
        Landing point = new Landing(id, warp.island(), x, y, z, 1);
        Landing old = learned.get(id);
        Landing candidate = candidates.remove(id);
        if (old == null) learned.put(id, point);
        else if (point.near(old)) learned.put(id, old.confirmed());
        else if (point.near(candidate)) {
            learned.put(id, candidate.confirmed());
            return true;
        } else candidates.put(id, point);
        return false;
    }

    void manual(String text) {
        manual.clear();
        read(text, true);
    }

    /** The landings are the same for everyone; which warps are locked belongs to a profile. */
    static LandingBook load(Settings settings, Tracker profile) {
        var book = decode(settings.get(WarpSuggest.LEARNED));
        var own = profile.label(ACCESS);
        // Until a profile has its own list, one saved with the landings by an older version counts.
        if (own.isPresent() || !book.told) {
            book.access.clear();
            own.ifPresent(text -> book.read(text, false));
        }
        return book;
    }

    String encode() {
        String places = landings();
        String own = locks();
        return places + (places.isEmpty() || own.isEmpty() ? "" : ";") + own;
    }

    String locks() {
        var records = new StringJoiner(";");
        for (Warp warp : WarpList.BUNDLED.all()) {
            if (access.containsKey(warp.id())) records.add(warp.id() + " " + access.get(warp.id()));
        }
        return records.toString();
    }

    // Separate records let one damaged entry fail without losing the rest, even for the same warp.
    String landings() {
        var records = new StringJoiner(";");
        for (Warp warp : WarpList.BUNDLED.all()) {
            String id = warp.id();
            Landing point = learned.get(id);
            if (point != null) records.add(id + " " + point.coordinates() + " " + point.seen());
            if (candidates.containsKey(id)) records.add(id + " ? " + candidates.get(id).coordinates());
        }
        return records.toString();
    }

    static LandingBook decode(String text) {
        var book = new LandingBook();
        book.read(text, false);
        return book;
    }

    private void read(String text, boolean overrides) {
        if (text == null || text.isBlank()) return;
        for (String record : text.split(";")) {
            String[] fields = SPACE.split(record.strip());
            Warp warp = WarpList.BUNDLED.resolve(fields[0]).orElse(null);
            if (warp == null) continue;
            String id = warp.id();
            try {
                if (!overrides && fields.length == 2) {
                    access(id, Access.valueOf(fields[1]));
                    told = true;
                    continue;
                }
                if (fields.length != (overrides ? 4 : 5)) continue;
                boolean candidate = !overrides && fields[1].equals("?");
                int offset = candidate ? 2 : 1;
                int seen = overrides || candidate ? 1 : Integer.parseInt(fields[4]);
                if (seen < 1) continue;
                Landing point = new Landing(id, warp.island(), Integer.parseInt(fields[offset]),
                        Integer.parseInt(fields[offset + 1]), Integer.parseInt(fields[offset + 2]), seen);
                if (overrides) manual.put(id, point);
                else if (candidate) candidates.put(id, point);
                else {
                    learned.put(id, point);
                    access.putIfAbsent(id, Access.UNLOCKED);
                }
            } catch (IllegalArgumentException invalid) {
                // Unknown access state, bad count or non-integer coordinate.
            }
        }
    }
}
