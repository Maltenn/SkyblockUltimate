package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.api.item.GardenIconPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;

record GardenDisc(String name, String id, String pest) {
    static final List<GardenDisc> ALL = List.of(
            new GardenDisc("Pretty Fly", "VINYL_PRETTY_FLY", "Fly"),
            new GardenDisc("Cricket Choir", "VINYL_CRICKET_CHOIR", "Cricket"),
            new GardenDisc("Cicada Symphony", "VINYL_CICADA_SYMPHONY", "Locust"),
            new GardenDisc("Rodent Revolution", "VINYL_RODENT_REVOLUTION", "Rat"),
            new GardenDisc("Buzzin' Beats", "VINYL_BUZZIN_BEATS", "Mosquito"),
            new GardenDisc("Earthworm Ensemble", "VINYL_EARTHWORM_ENSEMBLE", "Earthworm"),
            new GardenDisc("DynaMITES", "VINYL_DYNAMITES", "Mite"),
            new GardenDisc("Wings of Harmony", "VINYL_WINGS_OF_HARMONY", "Moth"),
            new GardenDisc("Slow and Groovy", "VINYL_SLOW_AND_GROOVY", "Slug"),
            new GardenDisc("Not Just a Pest", "VINYL_BEETLE", "Beetle"),
            new GardenDisc("Firefly in the Hole", "VINYL_FIREFLY", "Firefly"),
            new GardenDisc("Imagine Dragonflies", "VINYL_IMAGINE_DRAGONFLIES", "Dragonfly"),
            new GardenDisc("Pray For Me", "VINYL_PRAY_FOR_ME", "Praying Mantis"));

    String crop() { return SprayTable.target(pest, false).orElseThrow().crop(); }

    String picture() {
        String crop = crop();
        if (crop.equals("Moonflower")) return "MOONFLOWER";
        return FarmingRate.TOOLS.values().stream().filter(c -> c.name().equals(crop))
                .findFirst().orElseThrow().itemId();
    }

    static GardenDisc forPest(String pest) {
        for (var disc : ALL) if (disc.pest.equals(pest)) return disc;
        return null;
    }

    static GardenDisc named(String name) {
        for (var disc : ALL) if (disc.name.equals(name)) return disc;
        return null;
    }

    static String playing(List<String> lore) {
        var playing = new LineMatcher(PLAYING);
        for (String line : lore) {
            var match = playing.of(line.strip());
            if (match != null) return match.group("disc").strip();
        }
        return null;
    }

    static GardenDisc icon(MenuItem item) {
        if (item.skyblockId().isPresent()) {
            for (var disc : ALL) if (disc.id.equals(item.skyblockId().get())) return disc;
            return null;
        }
        // Menu buttons can lack an id. Never infer a real vinyl from wrapped item lore.
        for (String line : item.lore()) {
            var m = PEST.compiled().matcher(line.strip());
            if (m.matches()) return forPest(m.group("pest"));
        }
        return null;
    }

    static boolean active(MenuItem item) {
        for (String line : item.lore()) {
            if (ACTIVE.compiled().matcher(line.strip()).matches() || STOP.compiled().matcher(line.strip()).matches()) return true;
        }
        return false;
    }
}
