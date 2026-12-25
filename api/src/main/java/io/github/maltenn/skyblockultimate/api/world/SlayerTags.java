package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Shared names of slayer helpers that carry a boss's skull and owner line without being the boss. */
@Experimental
public final class SlayerTags {
    private SlayerTags() {}

    /** The Alpha Chief wolves of a Sven Packmaster. Source: SkyHanni WolfSlayerFeatures.kt; OBSERVED */
    public static final TextPattern CHIEF = TextPattern.of("mob.wolf_chief",
            "(?<type>Warrior|Ranger|Howling|Explosive) Wolf",
            "Warrior Wolf", "Ranger Wolf", "Howling Wolf", "Explosive Wolf");
}
