package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.setting.Setting;

enum Channel {
    PARTY("party", true, 0xFF7AA2F7),
    GUILD("guild", false, 0xFF68D5B8),
    OFFICER("officer", false, 0xFF9ECE6A),
    COOP("coop", true, 0xFFE0AF68),
    PRIVATE("private", true, 0xFFBB9AF7),
    PUBLIC("public", false, 0xFFA9B1D6);

    final String id;
    final Setting<Boolean> setting;
    final int color;

    Channel(String id, boolean enabled, int color) {
        this.id = id;
        setting = Setting.toggle("world.chat_coords." + id, enabled);
        this.color = color;
    }
}
