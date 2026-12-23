package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;

/**
 * Whether this player takes part in Diana's event: a spade in hand or a Griffin out, once on this
 * profile. Everyone else walks through the Hub during the event without a word about it (#1118).
 */
final class DianaHunter {
    private static final Kept<boolean[]> SEEN = new Kept<>(() -> new boolean[1]);

    private final Values values;
    private boolean told;

    /** @param joined runs when the player turns out to take part */
    DianaHunter(FeatureContext context, Runnable joined) {
        values = context.service(Values.class);
        context.own(values.observe(SkyblockValues.HELD_ITEM, ignored -> look(joined)));
        context.own(values.observe(DianaCreatures.PET, ignored -> look(joined)));
        // Another profile starts from nothing, also with the spade already in hand.
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> look(joined)));
        look(() -> { });
        told = present();
    }

    private void look(Runnable joined) {
        if (!present() && values.get(SkyblockValues.HELD_ITEM).filter(SpadeCheck::spade).isEmpty()
                && values.get(DianaCreatures.PET).filter(p -> RarePatterns.GRIFFIN.compiled().matcher(p).matches()).isEmpty()) {
            told = false;
            return;
        }
        remember(values);
        // Several features ask, and the first one to see the spade must not keep it from the others.
        if (told) return;
        told = true;
        joined.run();
    }

    boolean present() {
        return SEEN.of(values)[0];
    }

    static void remember(Values values) {
        SEEN.of(values)[0] = true;
    }
}
