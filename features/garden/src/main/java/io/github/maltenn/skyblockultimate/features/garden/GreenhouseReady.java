package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.features.garden.GreenhousePlan.Spot;
import io.github.maltenn.skyblockultimate.features.garden.MutationTable.Mutation;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Layouts that come with the mod: for each mutation one with many growing spots and ten different base crops. */
final class GreenhouseReady {
    /** By the mutation's SkyBlock id, in the table's order. */
    static final Map<String, GreenhousePlan> ALL = load();

    private GreenhouseReady() {}

    private static Map<String, GreenhousePlan> load() {
        var all = new LinkedHashMap<String, GreenhousePlan>();
        try (var in = GreenhouseReady.class.getResourceAsStream("/data/garden/greenhouse_layouts.txt")) {
            new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(row -> !row.isBlank() && !row.startsWith("#"))
                    .forEach(row -> {
                        String[] part = row.split("\\|");
                        all.put(part[0], read(GreenhouseCrop.item(part[0]).orElseThrow(), part[1], part[2].split("/")));
                    });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableMap(all);
    }

    /** A letter or a star stands for the north-west block of what is there. */
    private static GreenhousePlan read(GreenhouseCrop mutation, String key, String[] rows) {
        var crops = new HashMap<Character, GreenhouseCrop>();
        for (String entry : key.split(";")) crops.put(entry.charAt(0), GreenhouseCrop.name(entry.substring(2)).orElseThrow());
        var spots = new ArrayList<Spot>();
        for (int z = 0; z < rows.length; z++) {
            for (int x = 0; x < rows[z].length(); x++) {
                char c = rows[z].charAt(x);
                if (c == '*') spots.add(new Spot(x, z, mutation, true));
                else if (c != '.') spots.add(new Spot(x, z, Objects.requireNonNull(crops.get(c)), false));
            }
        }
        return new GreenhousePlan(spots);
    }

    /** The names to type, without the mutations that do not grow from plants. */
    static List<String> names() {
        return ALL.keySet().stream().map(id -> MutationTable.BUNDLED.byId().get(id).name()).toList();
    }

    /** What to say before the layout: the ground it needs, when that is not the usual one. */
    static String ground(Mutation mutation) {
        return mutation.ground().equals("farmland") ? "" : "Put " + mutation.ground() + " where it grows. ";
    }
}
