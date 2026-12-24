package io.github.maltenn.skyblockultimate.features.items;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Single items a menu refuses, and what the salvage menu takes, from SkyHanni-REPO (MIT). By SkyBlock id, which a
 * reforge, a star, a Recombobulator or a new display name leaves alone. Items are missing.
 */
final class MenuFocusItems {
    private static final Map<String, Set<String>> LISTS = new HashMap<>();

    static {
        var stream = MenuFocusItems.class.getResourceAsStream("/data/items/menu_focus.tsv");
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.startsWith("#") || line.isBlank()) continue;
                String[] f = line.split("\t");
                LISTS.computeIfAbsent(f[0], menu -> new HashSet<>()).add(f[1]);
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static final Set<String> NOT_STORED = LISTS.get("storage");
    static final Set<String> NOT_TRADED = LISTS.get("trade");
    static final Set<String> NOT_AUCTIONED = LISTS.get("auction");
    static final Set<String> SALVAGED = LISTS.get("salvage");

    private MenuFocusItems() {}
}
