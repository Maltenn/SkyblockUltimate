package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Which place is next, over open ground: a way is a straight line, a round the nearest first. */
class RoundLeadTest {
    private static final Vec3 A = new Vec3(0, 70, 0), B = new Vec3(100, 70, 0);
    private int rounds;
    private final RoundLead<Vec3> lead = new RoundLead<>(new OpenGround(), at -> at, at -> at, 6);

    private Vec3 at(double x, Vec3... places) {
        var feet = new Vec3(x, 70, 0);
        var next = lead.next(feet, List.of(places));
        lead.follow(feet);
        return next;
    }

    @Test void theLastPlaceVisitedInVainIsAskedForOnce() {
        assertEquals(A, at(10, A));
        assertEquals(A, at(1, A));
        assertEquals(A, at(20, A), "the only one there is");
        int before = rounds;
        for (int i = 0; i < 50; i++) assertEquals(A, at(20, A));
        assertEquals(before, rounds, "a round is a search over the whole island");
    }

    @Test void aNewRoundDoesNotBeginWithThePlaceJustLeft() {
        assertEquals(A, at(10, A, B));
        assertEquals(A, at(0, A, B));
        assertEquals(B, at(16, A, B), "A was visited in vain");
        for (int i = 0; i < 2; i++) assertEquals(B, at(99, A, B));
        for (int i = 0; i < 5; i++) assertEquals(A, at(84, A, B), "B too, so A gets another try");
        for (int i = 0; i < 2; i++) assertEquals(A, at(1, A, B));
        for (int i = 0; i < 5; i++) assertEquals(B, at(16, A, B));
    }

    private final class OpenGround implements WalkedPaths {
        @Override public Subscription learn(Id owner) { return () -> {}; }
        @Override public Subscription mapped(Id owner) { return () -> {}; }
        @Override public boolean here() { return true; }
        @Override public long known() { return 0; }
        @Override public boolean forget() { return false; }

        @Override public Trail trail() {
            return new Trail() {
                private Route route = Route.NONE;

                @Override public Route to(Vec3 feet, Vec3 target) {
                    if (feet.distanceTo(target) <= 3) return route = Route.NONE;
                    var next = new Route(List.of(feet, target), true, target);
                    return next.equals(route) ? route : (route = next);
                }

                @Override public Route to(Vec3 feet, double x, double z) { return to(feet, new Vec3(x, feet.y(), z)); }
            };
        }

        @Override public Round round() {
            return new Round() {
                private List<Vec3> places = List.of();
                private List<Integer> order;

                @Override public void over(List<Vec3> next, List<Integer> before) {
                    rounds++;
                    places = next;
                    order = null;
                }

                @Override public List<Integer> from(Vec3 feet) {
                    if (order == null) order = IntStream.range(0, places.size()).boxed()
                            .sorted(Comparator.comparingDouble(i -> places.get(i).distanceTo(feet))).toList();
                    return order;
                }
            };
        }
    }
}
