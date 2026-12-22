package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class DevicePatterns {
    /** Source: Odin ArrowsDevice.kt; OBSERVED */
    static final TextPattern ACTIVE = TextPattern.of("nametag.dungeon.f7.device_active",
            "[\\s\\p{Co}]*Active[\\s\\p{Co}]*", "Active");
    static final List<TextPattern> ALL = List.of(ACTIVE);

    private DevicePatterns() {}
}
