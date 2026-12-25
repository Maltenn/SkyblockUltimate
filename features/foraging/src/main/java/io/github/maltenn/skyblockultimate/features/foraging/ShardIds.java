package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class ShardIds {
    private ShardIds() {}

    /**
     * Bazaar products that do not carry the name the menus show. The menu names are recorded; the products are
     * those of SkyHanni-REPO constants/Items.json (shard_name_overrides, MIT); OBSERVED
     */
    private static final Map<String, String> EXCEPTIONS = Map.ofEntries(
            Map.entry("cinderbat", "CINDER_BAT"),
            Map.entry("abyssal lanternfish", "ABYSSAL_LANTERN"),
            Map.entry("end stone protector", "ENDSTONE_PROTECTOR"),
            Map.entry("flipflopper", "FLIP_FLOPPER"),
            Map.entry("lotusfish", "LOTUS_FISH"),
            Map.entry("seashine", "SEA_SHINE"),
            Map.entry("stridersurfer", "STRIDER_SURFER"),
            Map.entry("wither spectre", "WITHER_SPECTER"),
            Map.entry("zealot bruiser", "BRUISER"),
            Map.entry("loch emperor", "SEA_EMPEROR"),
            Map.entry("bogged", "SEA_ARCHER"),
            Map.entry("inferno demonlord", "BURNINGSOUL"),
            Map.entry("inkling", "NIGHT_SQUID"),
            Map.entry("field mouse", "PEST"),
            Map.entry("earthworm", "TERMITE"),
            Map.entry("beetle", "CROPEETLE"),
            Map.entry("packrat", "PACKRAT_SKULL"));

    /** Every shard name comes back with each repaint. More names than there are shards, so it never fills in play. */
    private static final int KNOWN = 1024;
    private static final Map<String, String> IDS = new ConcurrentHashMap<>();

    static String productId(String name) {
        String known = IDS.get(name);
        if (known != null) return known;
        String id = id(name);
        if (IDS.size() < KNOWN) IDS.put(name, id);
        return id;
    }

    private static String id(String name) {
        String key = name.toLowerCase(Locale.ROOT).replaceAll("['’-]", "").strip().replaceAll(" +", " ");
        return "SHARD_" + EXCEPTIONS.getOrDefault(key, key.toUpperCase(Locale.ROOT).replace(' ', '_'));
    }
}
