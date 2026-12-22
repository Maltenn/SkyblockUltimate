package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Map;

/** Restyles or hides existing markers without adding shapes, revealing new information or sending data. */
@Experimental
public interface MarkerLooks {
    /** Apply a category map until closed. Unknown keys are illegal. Last update wins. */
    Handle apply(Map<String, MarkerLook> looks);

    /** Effective appearance, KEEP for null, unknown or missing categories. */
    default MarkerLook look(String category) {
        return MarkerLook.KEEP;
    }

    /** Close to restore the previous active map. */
    @Experimental
    interface Handle extends Subscription {
        /** Replace this map with one keyed by supported categories. */
        void set(Map<String, MarkerLook> looks);
    }
}
