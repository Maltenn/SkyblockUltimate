package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class FusionPatterns {
    private FusionPatterns() {}

    /** Source: SkyHanni AttributeShardsData.kt inventory.attributeshards.fusion-box; OBSERVED */
    static final TextPattern BOX = TextPattern.of("menu.fusion.box_title",
            "(?:\\((?<page>[1-9][0-9]{0,8})/(?<pages>[1-9][0-9]{0,8})\\) )?Fusion Box",
            "Fusion Box", "(1/3) Fusion Box", "(10/13) Fusion Box");
    /** Source: SkyHanni AttributeShardsData.kt inventory.attributeshards.shard-fusion; OBSERVED */
    static final TextPattern PICK = TextPattern.of("menu.fusion.pick_title",
            "Shard Fusion",
            "Shard Fusion");
    /** Source: SkyHanni AttributeShardsData.kt inventory.attributeshards.confirm-fusion; OBSERVED */
    static final TextPattern CONFIRM = TextPattern.of("menu.fusion.confirm_title",
            "Confirm Fusion",
            "Confirm Fusion");
    /** Source: SkyHanni AttributeShardsData.kt inventory.attributeshards.fuse.required.colorless; OBSERVED */
    static final TextPattern REQUIRED = TextPattern.of("menu.fusion.required",
            "Required to fuse: (?<count>[0-9]{1,9}|[0-9]{1,3}(?:,[0-9]{3}){1,2})",
            "Required to fuse: 5");
    /** Source: SkyHanni ItemResolutionQuery.kt misc.itemresolution.shard; OBSERVED */
    static final TextPattern RESULT = TextPattern.of("menu.fusion.result",
            "(?<name>[\\p{L}0-9][\\p{L}0-9 '’-]{0,59}?)(?: (?<fresh>NEW SHARD))?",
            "Condor", "Condor NEW SHARD");
    /** Source: SkyHanni FusionDisplay.kt attributeshards.pure-reptile-chat; OBSERVED */
    static final TextPattern PURE = TextPattern.anchored("chat.fusion.pure_reptile", "PURE REPTILE",
            "PURE REPTILE\\b[!:]?.{0,120}",
            "PURE REPTILE");

    static final List<TextPattern> ALL = List.of(BOX, PICK, CONFIRM, REQUIRED, RESULT, PURE);
}
