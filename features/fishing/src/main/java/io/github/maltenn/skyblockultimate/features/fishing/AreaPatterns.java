package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Unverified announcements. A match still needs an item from the current area's table. */
public final class AreaPatterns {
    private AreaPatterns() {}

    public static final TextPattern DROP = TextPattern.anchored("chat.fishing.area_drop", "DROP!",
            "^(?:\\p{Co} *)?(?<kind>(?:(?:VERY|CRAZY) )?RARE|PET) DROP! +"
                    + "(?:[\\[(] *)?(?:(?<count>[1-9][0-9]{0,8})x +)?(?:[\\[(] *)?"
                    + "(?<item>[^()\\[\\]]+?)(?: *[\\])])?"
                    + "(?: +[\\[(]\\+[0-9,]+% (?:✯ )?Magic Find[\\])])?$",
            "RARE DROP! Thunder Shard", "VERY RARE DROP! (2x Radioactive Vial)",
            "CRAZY RARE DROP! [Brimstone Handle] (+140% ✯ Magic Find)", "PET DROP! Baby Yeti");
    public static final List<TextPattern> ALL = List.of(DROP);
}
