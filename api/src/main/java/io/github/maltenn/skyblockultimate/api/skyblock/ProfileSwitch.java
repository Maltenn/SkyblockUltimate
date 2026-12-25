package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.value.Values;

/**
 * Tells a real profile switch from the first profile lines after a warp. Those come seconds after the
 * tab list, sidebar, menu and items, which do not repeat themselves: forgetting them then loses them
 * for the whole visit. Saved state still has to be read again when the id arrives.
 */
@Experimental
public final class ProfileSwitch {
    private ProfileSwitch() {}

    /** Runs {@code forget} when a known profile gives way to another, never for the first name or id. */
    public static void on(FeatureContext context, Runnable forget) {
        Values values = context.service(Values.class);
        String[] known = {values.get(SkyblockValues.PROFILE_ID).orElse(null)};
        context.on(ProfileChanged.class, change -> {
            if (change.previous().isEmpty()) return;
            known[0] = null;
            forget.run();
        });
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(next -> {
            boolean other = known[0] != null && !known[0].equals(next);
            known[0] = next;
            if (other) forget.run();
        })));
    }
}
