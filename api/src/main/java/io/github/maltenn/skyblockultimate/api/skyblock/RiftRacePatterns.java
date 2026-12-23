package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** SkyHanni RiftGunthersRace.kt, with formatting removed by chat capture. Like there, any words may follow an end. */
@Experimental
public final class RiftRacePatterns {
    private RiftRacePatterns() {}

    public static final TextPattern AREA = TextPattern.of("sidebar.world.rift_race_area",
            "^(?:West Village|Infested House)$", "West Village", "Infested House");
    public static final TextPattern START = TextPattern.anchored("chat.world.rift_race_start", "RIFT RACING",
            "^RIFT RACING Race started! Good luck!$", "RIFT RACING Race started! Good luck!");
    public static final TextPattern FINISH = TextPattern.anchored("chat.world.rift_race_finish", "RIFT RACING",
            "^RIFT RACING Race finished in (?<minutes>[0-9]{1,6}):(?<seconds>[0-5]?[0-9])\\.(?<fraction>[0-9]{1,3})!"
                    + "(?<pb> PERSONAL BEST!)?(?: .*)?$",
            "RIFT RACING Race finished in 00:36.539!",
            "RIFT RACING Race finished in 00:32.794! PERSONAL BEST!");
    public static final TextPattern CANCEL = TextPattern.anchored("chat.world.rift_race_cancel", "RIFT RACING",
            "^RIFT RACING Race cancelled!(?: .*)?$",
            "RIFT RACING Race cancelled!", "RIFT RACING Race cancelled! Time limit reached!",
            "RIFT RACING Race cancelled! You left the racing area!");
}
