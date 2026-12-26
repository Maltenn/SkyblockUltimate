package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.BodySeen;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What each curled Scrappy eats, told by which of the three brothers stands beside it. Pairs and distance come from Safari
 * Patron (Apache-2.0), which checked them by feeding, see {@code scrappy_meals.LICENSE.txt}.
 */
final class ScrappyMeals {
    static final String BODY = "minecraft:armadillo";
    private static final double BESIDE = 4;

    enum Food {
        LUIGI("FLAVOR_PACKED_FISH", "Flavor-packed Fish"), JASPER("LUSH_LILY_PAD", "Lush Lily Pad"),
        REEVES("WHOLESALE_WHEAT", "Wholesale Wheat");

        final String item, display;

        Food(String item, String display) {
            this.item = item;
            this.display = display;
        }
    }

    private record Guide(Food food, Vec3 position) {}

    /** By entity id: a Scrappy goes on eating the same when it or the player walks away. */
    private final Map<Integer, Food> known = new HashMap<>();

    void reset() { known.clear(); }

    /** A brother belongs to the Scrappy nearest to him, and only to one he is nearest to himself. */
    void look(List<BodySeen> scrappies, List<NameTag> names) {
        if (scrappies.stream().allMatch(body -> known.containsKey(body.id()))) return;
        var guides = names.stream().flatMap(name -> {
            var match = SafariScenePatterns.GUIDE.compiled().matcher(name.text());
            return match.matches() ? java.util.stream.Stream.of(new Guide(
                    Food.valueOf(match.group("name").toUpperCase(java.util.Locale.ROOT)), name.position())) : java.util.stream.Stream.<Guide>empty();
        }).toList();
        for (var body : scrappies) {
            if (known.containsKey(body.id())) continue;
            guides.stream().min(Comparator.comparingDouble(guide -> guide.position().distanceTo(body.position())))
                    .filter(guide -> guide.position().distanceTo(body.position()) <= BESIDE)
                    .filter(guide -> scrappies.stream().allMatch(other -> other.id() == body.id()
                            || other.position().distanceTo(guide.position()) > body.position().distanceTo(guide.position())))
                    .ifPresent(guide -> known.put(body.id(), guide.food()));
        }
    }

    Food of(int body) { return known.get(body); }
}
