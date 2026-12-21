package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;

/** Identify rewritten tooltip lines and name their sources on Shift. */
@RegisterFeature(id = "items.modified_mark")
public final class ModifiedMark implements Feature {
    private static final String PREFIX = "items.modified_mark.";
    public static final Setting<Boolean> NOTE = Setting.toggle(PREFIX + "note", true);
    public static final Setting<Boolean> ADDED = Setting.toggle(PREFIX + "added", true);
    public static final Setting<Boolean> RECOLOURED = Setting.toggle(PREFIX + "recoloured", false);

    @Override
    public void activate(FeatureContext context) {
        // ItemHooks sees the final contributions from all features and watches these settings.
    }
}
