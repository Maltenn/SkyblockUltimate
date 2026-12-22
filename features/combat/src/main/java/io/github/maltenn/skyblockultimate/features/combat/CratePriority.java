package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.CrateSpot.*;

import java.util.Optional;
import java.util.Set;

/** Party strategy from Odin NoPre.kt (BSD-3-Clause), grouped by the player's responsibility. */
final class CratePriority {
    private CratePriority() {}

    record Advice(CrateSpot pickup, Optional<CrateSpot> placeOn, Optional<CrateSpot> then,
                  Optional<CrateSpot> second) {
        static Advice go(CrateSpot spot) {
            return new Advice(spot, Optional.empty(), Optional.empty(), Optional.empty());
        }

        boolean available(Set<CrateSpot> missing) {
            return !missing.contains(pickup) && then.filter(missing::contains).isEmpty()
                    && second.filter(missing::contains).isEmpty();
        }

        String text() {
            if (then.isPresent()) return pickup.label + second.map(s -> " and " + s.label).orElse(" first")
                    + ", then " + then.get().label;
            return placeOn.map(s -> pickup.label + " → place on " + s.label).orElse("Go " + pickup.label);
        }
    }

    static Optional<Advice> advice(CrateSpot pre, CrateSpot missing, boolean advanced) {
        if (pre == null || !pre.pre() || missing == null) return Optional.empty();
        if (pre == missing) return Optional.of(new Advice(SQUARE, Optional.empty(), Optional.of(SHOP),
                advanced ? Optional.of(X_CANNON) : Optional.empty()));
        if (missing == SQUARE) return Optional.of(Advice.go(pre == X || pre == SLASH ? X_CANNON : SHOP));
        boolean cover = switch (pre) {
            case SLASH -> true;
            case EQUALS -> missing == SHOP;
            case X -> missing == X_CANNON;
            case TRIANGLE -> missing == SLASH;
            default -> false;
        };
        if (cover) return Optional.of(new Advice(SQUARE, Optional.of(missing), Optional.empty(), Optional.empty()));
        boolean shop = missing == X_CANNON || advanced && (pre == EQUALS || missing == EQUALS && pre == TRIANGLE);
        return Optional.of(Advice.go(shop ? SHOP : X_CANNON));
    }
}
