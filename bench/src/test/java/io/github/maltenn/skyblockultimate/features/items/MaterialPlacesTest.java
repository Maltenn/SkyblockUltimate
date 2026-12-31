package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Buttons of "Where to get it" run {@code /sbu area} and {@code /warp}, whose lists live in another module. */
class MaterialPlacesTest {
    private static List<String> lines(String path) throws IOException {
        try (var reader = new BufferedReader(new InputStreamReader(MaterialPlacesTest.class.getResourceAsStream(path), StandardCharsets.UTF_8))) {
            return reader.lines().filter(line -> !line.startsWith("#")).toList();
        }
    }

    /** {@code hub/Coal Mine}, as {@code /sbu area} lists them. */
    private static Set<String> places() throws IOException {
        var places = new HashSet<String>();
        for (String line : lines("/data/world/area_places.csv")) {
            String[] f = line.split(",", -1);
            places.add(f[0] + "/" + f[2]);
        }
        return places;
    }

    @Test
    void everyPlaceIsKnownOnItsIsland() throws IOException {
        var places = places();
        var wrong = new ArrayList<String>();
        GatherPlaces.all().forEach((item, all) -> all.stream().filter(place -> !place.place().isEmpty()).forEach(place -> {
            String name = place.place().replaceFirst(" \\(.*", "");
            if (!places.contains(place.island() + "/" + name)) wrong.add(item + ": " + place.island() + "/" + name);
        }));
        assertEquals(List.of(), wrong);
    }

    /** Every shop of the bundled recipes that gets a button. A part of a name is enough for {@code /sbu area}. */
    @Test
    void everySellerIsKnown() throws IOException {
        var names = new HashSet<String>();
        places().forEach(place -> names.add(place.substring(place.indexOf('/') + 1).toLowerCase(java.util.Locale.ROOT)));
        var sources = ItemSources.bundled();
        var shops = java.util.regex.Pattern.compile("\"([^\"]+) \\((?:Rift )?NPC\\)\"").matcher(new String(
                MaterialPlacesTest.class.getResourceAsStream("/skyblockultimate/recipes.json").readAllBytes(), StandardCharsets.UTF_8));
        var wrong = new java.util.TreeSet<String>();
        while (shops.find()) {
            String shop = shops.group().replace("\"", "");
            if (sources.npc(shop).isPresent() && MuseumPanel.leads(shops.group(1)) && names.stream().noneMatch(name -> name.contains(shops.group(1).toLowerCase(java.util.Locale.ROOT))))
                wrong.add(shops.group(1));
        }
        assertEquals(Set.of(), wrong);
    }

    @Test
    void everyIslandHasItsWarp() throws IOException {
        var warps = new HashSet<String>();
        for (String line : lines("/data/world/warps.csv")) {
            String[] f = line.split(",", -1);
            warps.add(f[0] + "/" + f[2]);
        }
        MaterialWay.islands().forEach((id, island) -> {
            assertEquals(id, Islands.id(id));
            if (!island.warp().isEmpty()) assertTrue(warps.contains(island.warp() + "/"
                    + (id.equals("safari") ? "torrhus_canyon" : id)), id + " " + island.warp());
        });
    }

    @Test
    void everyIslandOfTheDropTablesHasAName() {
        for (var mob : ItemSources.bundled().mobs) {
            if (mob.place().isEmpty() || mob.place().equals("Fishing")) continue;
            assertFalse(MaterialWay.byName(mob.place()).isEmpty(), mob.name() + ": " + mob.place());
        }
    }
}
