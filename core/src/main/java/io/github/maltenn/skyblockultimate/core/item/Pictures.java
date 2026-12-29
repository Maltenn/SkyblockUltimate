package io.github.maltenn.skyblockultimate.core.item;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * The real pictures of what Hypixel's item list leaves out: every pet, essence, dye, shard, trophy fish and Kuudra key,
 * the currencies, the bags of the SkyBlock Menu, and mobs ({@code ARACHNE_BOSS}, {@code YETI_SC}). Built by
 * {@code tools/icons/build_pictures.py}; sources and licences stand beside the table.
 */
public final class Pictures {
    private static final String TABLE = "/skyblockultimate/icons/pictures.tsv";

    private Pictures() {}

    /** Read once, the first time a picture is asked for. A row is only taken apart when it is drawn. */
    private static final class Table {
        static final Map<String, String> ROWS = read();

        private static Map<String, String> read() {
            Map<String, String> rows = new HashMap<>(2300);
            try (InputStream in = Pictures.class.getResourceAsStream(TABLE)) {
                if (in == null) return Map.of();
                BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String line = lines.readLine(); line != null; line = lines.readLine()) {
                    int tab = line.indexOf('\t');
                    if (tab > 0 && line.charAt(0) != '#') rows.put(line.substring(0, tab), line.substring(tab + 1));
                }
            } catch (IOException e) {
                return Map.of();
            }
            return rows;
        }
    }

    /**
     * What an icon id looks like, or empty when the table does not know it. A pet's skin ({@code PET:BEE:SKIN}) and a
     * tier or level ({@code BEE;4}, {@code BLOOD_RUNE;3}) fall back to the plain pet or rune.
     */
    public static Optional<ItemAppearance> of(String key) {
        String id = key.toUpperCase(Locale.ROOT);
        String row = Table.ROWS.get(id);
        if (row == null && id.startsWith("PET:")) {
            int skin = id.indexOf(':', 4);
            if (skin > 0) row = Table.ROWS.get(id.substring(0, skin));
        }
        int tier = id.indexOf(';');
        if (row == null && tier > 0) {
            String base = id.substring(0, tier);
            row = Table.ROWS.get(base.endsWith("_RUNE") ? base : "PET:" + base);
        }
        return Optional.ofNullable(row).map(Pictures::appearance);
    }

    /** Whether {@link #of} has a picture, without making it. */
    public static boolean has(String key) {
        return Table.ROWS.containsKey(key);
    }

    /** Every id in the table, for tests. */
    public static Iterable<String> ids() {
        return Table.ROWS.keySet();
    }

    private static ItemAppearance appearance(String row) {
        String[] cells = row.split("\t", -1);
        String skin = cells.length > 1 ? cells[1] : "";
        String model = cells.length > 3 ? cells[3] : "";
        return new ItemAppearance("minecraft:" + cells[0], skin.isEmpty() ? Optional.empty() : Optional.of(texture(skin)),
                OptionalInt.empty(), cells.length > 2 && cells[2].equals("g"),
                model.isEmpty() ? Optional.empty() : Optional.of(model));
    }

    /** The base64 {@code textures} value the game reads a head's skin from. */
    private static String texture(String hash) {
        return Base64.getEncoder().encodeToString(("{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/"
                + hash + "\"}}}").getBytes(StandardCharsets.UTF_8));
    }
}
