package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

/**
 * Bee nests of the Forest, where a Honeybug can sit: the ones the player has seen and not searched on this visit.
 * The first nest they search begins a round over the others.
 */
final class SafariNests {
    static final String NEST = "minecraft:bee_nest";
    static final int COLOR = 0xFFFFC04D;
    private static final int SIGHT = 64, MOST = 12;
    private static final double HAND = 6;
    /** The line goes this long after the last nest: the player does something else by then. */
    private static final long ROUND_MS = 2 * 60_000;

    private final VisibleBlocks sight;
    private final InstantSource clock;
    private final WorldShapes.Handle path;
    private final GuideLines.Line ground;
    private final RoundLead<Vec3> lead;
    private final Set<Vec3> searched = new HashSet<>();
    private VisibleBlocks.Survey survey = VisibleBlocks.Survey.NONE;
    private boolean open;
    private List<SightedBlock> sighted = List.of();
    private WalkedPaths.Route way = WalkedPaths.Route.NONE;
    private Long lastSearch;

    SafariNests(FeatureContext context, Runnable redraw) {
        sight = context.service(VisibleBlocks.class);
        clock = context.service(InstantSource.class);
        path = context.own(context.service(WorldShapes.class).add(List.of()));
        path.category(MarkerLook.ROUTE);
        lead = new RoundLead<>(context.service(WalkedPaths.class), nest -> nest, nest -> nest.add(.5, -2, .5), HAND);
        ground = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.STARTED, redraw));
        context.own(this::reset);
    }

    void reset() {
        look(false);
        searched.clear();
        lastSearch = null;
    }

    void look(boolean wanted) {
        if (wanted == open) return;
        open = wanted;
        survey.close();
        survey = wanted ? sight.survey(Set.of(NEST), SIGHT) : VisibleBlocks.Survey.NONE;
        sighted = List.of();
    }

    /** Whether nests came in sight or went since they were drawn. */
    boolean changed() { return survey.sighted() != sighted; }

    boolean search(BlockUsed click) {
        if (!open || !NEST.equals(click.block())) return false;
        lastSearch = clock.millis();
        searched.add(click.position());
        return true;
    }

    /** Marks the nearest nests left, and leads to the next one. {@code busy} while a Hideyho search has the line. */
    void draw(Vec3 here, boolean busy, List<Shape> marks) {
        sighted = survey.sighted();
        var left = here == null ? List.<Vec3>of() : sighted.stream().map(SightedBlock::position)
                .filter(nest -> !searched.contains(nest)).sorted(Comparator.comparingDouble(here::distanceTo)).toList();
        Vec3 next = follow(here, busy, left);
        if (next == null && !left.isEmpty()) next = left.getFirst();
        int shown = 0;
        for (var nest : left) {
            boolean first = nest.equals(next);
            if (!first && shown >= MOST) continue;
            shown++;
            marks.add(new Shape.Outline(box(nest), COLOR, false, false));
            if (first) marks.add(new Shape.Label(box(nest).center().add(0, 1, 0), "Honeybug?", COLOR, false, true));
        }
    }

    /** The nest the round goes to, or null without a known way. Also for a player who stands still: ways load late. */
    private Vec3 follow(Vec3 here, boolean busy, List<Vec3> left) {
        if (busy || left.isEmpty() || !asked()) {
            lead.rest();
            ground.rest();
            line(WalkedPaths.Route.NONE);
            return null;
        }
        Vec3 next = ground.waits() ? lead.pause(here, left) : lead.next(here, left);
        var route = lead.follow(here);
        ground.lead(!route.isEmpty() || ground.leads() && lead.there(here));
        line(route);
        return next;
    }

    private boolean asked() { return lastSearch != null && clock.millis() - lastSearch <= ROUND_MS; }

    /** Whether the round has to be drawn again, also while the player stands. */
    boolean leads() { return open && asked() || !way.isEmpty(); }

    private void line(WalkedPaths.Route next) {
        if (next == way) return;
        way = next;
        path.set(ParkQuests.line(next, COLOR));
    }

    private static Box box(Vec3 nest) {
        return Box.block((int) nest.x(), (int) nest.y(), (int) nest.z()).grow(.01);
    }
}
