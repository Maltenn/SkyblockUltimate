package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * An outline on the Diana mobs that are not rare. Their own name tag names them, so they get no label. Whose a mob
 * is comes from the dig line and the place: ranges and times from SBO (DianaMobDetect.kt, Apache-2.0).
 */
final class CommonMarks {
    private static final double NEAR = 8;
    /** The mob may be there this long before its line, and this long after. */
    private static final long BEFORE = 1500, AFTER = 3000;
    /** A cocooned mob comes back as a new one at its place; combat.cocoons never expects more than 15 seconds. */
    private static final long HATCH = 16_000;
    /** One that left your sight stays yours this long. */
    private static final long KEPT = 60_000;

    private static final class Dig {
        final String species;
        final Vec3 where;
        final long from, until;
        int left;

        Dig(String species, Vec3 where, long from, long until, int left) {
            this.species = species;
            this.where = where;
            this.from = from;
            this.until = until;
            this.left = left;
        }
    }

    private record Seen(String species, Vec3 where, long first, long last) {}

    private final FeatureContext context;
    private final Settings settings;
    private final PlayerPosition position;
    private final InstantSource clock;
    private final DianaHunter hunter;
    private final WorldShapes.Handle shapes;
    private final CreatureCatalog catalog = new CreatureCatalog(Set.of());
    private final List<Dig> digs = new ArrayList<>();
    /** The common mobs in sight, and which of them are the player's. */
    private Map<Integer, Seen> seen = new HashMap<>();
    private final Set<Integer> own = new HashSet<>();
    private List<Shape> drawn = List.of();
    private Subscription chat;
    private boolean first = true;
    private long scanned;

    CommonMarks(FeatureContext context, DianaHunter hunter) {
        this.context = context;
        this.hunter = hunter;
        settings = context.service(Settings.class);
        position = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own((Subscription) this::stop);
    }

    /** Cheap to repeat. With the marks off nothing is read. */
    void start() {
        if (settings.get(DianaRare.COMMON).equals("off")) {
            stop();
            return;
        }
        if (chat != null) return;
        var patterns = context.service(ChatPatterns.class);
        var dug = patterns.on(context.featureId(), RarePatterns.DUG, line -> dug(line.group("name")));
        var caught = patterns.on(context.featureId(), TimePatterns.CAUGHT, line -> cocooned(line.group("name")));
        chat = () -> {
            dug.close();
            caught.close();
        };
    }

    void stop() {
        if (chat != null) chat.close();
        chat = null;
        digs.clear();
        seen.clear();
        own.clear();
        first = true;
        show(List.of());
    }

    private String species(String name) {
        var known = catalog.resolve(name);
        return known.rare() || !catalog.bundled(known) ? null : known.key();
    }

    private void dug(String name) {
        String species = species(name);
        Vec3 here = position.feet().orElse(null);
        if (species == null || here == null) return;
        long now = clock.millis();
        digs.add(new Dig(species, here, now - BEFORE, now + AFTER, species.equals("siamese_lynxes") ? 2 : 1));
    }

    private void cocooned(String name) {
        String species = species(name);
        if (species == null) return;
        long now = clock.millis();
        Seen gone = null;
        for (int id : own) {
            Seen mob = seen.get(id);
            if (!mob.species.equals(species) || now - mob.last > AFTER) continue;
            // The one that vanished went into the cocoon, not its twin that still stands there.
            boolean vanished = mob.last < scanned;
            if (gone == null || vanished && gone.last == scanned
                    || vanished == (gone.last < scanned) && mob.last > gone.last) gone = mob;
        }
        if (gone != null) digs.add(new Dig(species, gone.where, now, now + HATCH, 1));
    }

    void scan(List<Mob> read, Vec3 player, Set<String> extras) {
        if (chat == null) return;
        long now = clock.millis();
        var next = new HashMap<Integer, Seen>();
        var bodies = new ArrayList<Mob>();
        for (Mob mob : read) {
            // Every one of them shows its level. That leaves pets, players and summons unread.
            if (mob.level().isEmpty()) continue;
            String species = species(mob.name());
            if (species == null || RareKind.match(mob.name(), extras).isPresent()) continue;
            Seen old = seen.get(mob.id());
            // What stood there on arrival was dug up by somebody before.
            long since = old != null ? old.first : first ? Long.MIN_VALUE : now;
            next.put(mob.id(), new Seen(species, mob.position(), since, now));
            bodies.add(mob);
        }
        first = false;
        scanned = now;
        digs.removeIf(dig -> now > dig.until);
        for (Dig dig : digs) claim(dig, next);
        digs.removeIf(dig -> dig.left == 0);
        seen.forEach((id, old) -> {
            if (own.contains(id) && now - old.last <= KEPT) next.putIfAbsent(id, old);
        });
        seen = next;
        own.retainAll(next.keySet());
        draw(bodies, player);
    }

    private void claim(Dig dig, Map<Integer, Seen> mobs) {
        while (dig.left > 0) {
            int nearest = 0;
            double best = NEAR;
            boolean found = false;
            for (var entry : mobs.entrySet()) {
                Seen mob = entry.getValue();
                if (!mob.species.equals(dig.species) || mob.first < dig.from || own.contains(entry.getKey())) continue;
                double blocks = mob.where.distanceTo(dig.where);
                if (blocks > best) continue;
                best = blocks;
                nearest = entry.getKey();
                found = true;
            }
            if (!found) return;
            own.add(nearest);
            dig.left--;
        }
    }

    private void draw(List<Mob> mobs, Vec3 player) {
        boolean all = settings.get(DianaRare.COMMON).equals("all") && hunter.present();
        int color = ColorCode.of(settings.get(DianaRare.COLOR_COMMON), DianaRare.COLOR_COMMON);
        long range = settings.get(DianaRare.RANGE);
        var next = new ArrayList<Shape>();
        for (Mob mob : mobs) {
            if (!all && !own.contains(mob.id()) || mob.box().isEmpty()
                    || mob.position().distanceTo(player) > range) continue;
            // Inside the outline of the lynx that can be hit, which has the same body.
            next.add(new Shape.Outline(mob.box().get().grow(.02), color, false, false));
        }
        show(next);
    }

    private void show(List<Shape> next) {
        if (drawn.equals(next)) return;
        drawn = List.copyOf(next);
        shapes.set(drawn);
    }
}
