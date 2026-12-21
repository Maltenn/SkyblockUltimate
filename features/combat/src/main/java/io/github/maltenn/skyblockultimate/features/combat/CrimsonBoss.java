package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

enum CrimsonBoss {
    // Zones are compared with the sidebar area. Each name is in the sidebar location lists of SkyHanni
    // DiscordLocationKey.kt and skysoft SkyBlockLocationCatalog.kt; which zone each boss stands in is
    // unverified (SkyHanni CrimsonMinibossRespawnTimer.kt uses coordinate boxes instead). The two seeds
    // lie inside those boxes.
    BLADESOUL("bladesoul", "Bladesoul", "Stronghold", new Vec3(-295, 83, -518)),
    ASHFANG("ashfang", "Ashfang", "Ruins of Ashfang", new Vec3(-485, 137, -1016)),
    MAGE_OUTLAW("mage_outlaw", "Mage Outlaw", "Courtyard", null),
    BARBARIAN_DUKE_X("barbarian_duke_x", "Barbarian Duke X", "The Dukedom", null),
    MAGMA_BOSS("magma_boss", "Magma Boss", "Magma Chamber", null);

    private static final Map<String, CrimsonBoss> NAMES = new HashMap<>();
    static {
        for (var boss : values()) NAMES.put(boss.displayName.toLowerCase(Locale.ROOT), boss);
    }

    private final String id;
    private final String displayName;
    private final String zone;
    private final Vec3 seed;
    final Setting<Boolean> toggle;

    CrimsonBoss(String id, String displayName, String zone, Vec3 seed) {
        this.id = id;
        this.displayName = displayName;
        this.zone = zone;
        this.seed = seed;
        toggle = Setting.toggle("combat.crimson_minibosses." + id, true);
    }

    String id() { return id; }
    String displayName() { return displayName; }
    String zone() { return zone; }
    Optional<Vec3> seed() { return Optional.ofNullable(seed); }

    static Optional<CrimsonBoss> byName(String name) {
        return Optional.ofNullable(NAMES.get(name.strip().toLowerCase(Locale.ROOT)));
    }
}
