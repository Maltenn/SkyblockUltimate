package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Avoided;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

record RescuePlaces(String kind, String faction, Vec3 point, String place) {
    /** Our own recordings, and the data repository credited in the file that names it. */
    static final List<String> OPEN_SOURCES = List.of("RECORDED", "SKYHANNI_REPO");
    static final List<RescuePlaces> ALL = rows("rescue_places").stream().map(c -> new RescuePlaces(c[0], c[1],
            new Vec3(Double.parseDouble(c[2]), Double.parseDouble(c[3]), Double.parseDouble(c[4])), c[5])).toList();

    /** How far to stay away from the middle of a guard place. */
    private static final double GUARDED = 3;
    private static final Map<String, List<Avoided>> GUARDS = ALL.stream().filter(p -> p.kind.equals("guard"))
            .collect(Collectors.groupingBy(RescuePlaces::faction, Collectors.mapping(p -> new Avoided(p.point, GUARDED), Collectors.toList())));

    /** Known places where the mission of this faction can fail on the way to its start. Not every guard. */
    static List<Avoided> guards(String faction) {
        return GUARDS.getOrDefault(faction, List.of());
    }

    static List<String[]> rows(String name) {
        var input = RescuePlaces.class.getResourceAsStream("/data/combat/" + name + ".csv");
        try (var reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            return reader.lines().filter(s -> !s.startsWith("#") && !s.isBlank()).skip(1)
                    .map(s -> s.split(",", -1)).toList();
        } catch (IOException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    static RescuePlaces agent(String faction) {
        return ALL.stream().filter(p -> p.kind.equals("agent") && p.faction.equals(faction)).findFirst().orElse(null);
    }

    static String nearest(Vec3 feet) {
        return ALL.stream().filter(p -> p.kind.equals("recruiter") && feet.distanceTo(p.point) <= 16)
                .min(Comparator.comparingDouble(p -> feet.distanceTo(p.point))).map(RescuePlaces::faction).orElse("");
    }
}
