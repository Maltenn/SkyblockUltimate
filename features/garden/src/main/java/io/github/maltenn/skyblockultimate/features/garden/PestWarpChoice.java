package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.features.garden.PestFinder.Plot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

record PestWarpChoice(String plot, long pests, String why) {
    record Spawn(String name, long amount, long moment, long at) {}

    static String normalize(String name) {
        String text = name.strip();
        return text.equalsIgnoreCase("The Barn") || text.equalsIgnoreCase("Barn") ? "barn" : text;
    }

    static boolean usable(String name) {
        // Same argument alphabet as core KeyTemplate. Garden depends only on api.
        return name.matches("[\\p{L}\\p{N} ._'-]{1,48}");
    }

    static boolean matches(Plot plot, String name) {
        return normalize(plot.tab()).equals(name) || normalize(plot.learned()).equals(name);
    }

    private record Candidate(String name, long pests, double distance, long moment) {}

    static PestWarpChoice pick(List<Plot> route, String here, List<Spawn> history, String mode, boolean skip) {
        List<Candidate> options = new ArrayList<>();
        for (Plot plot : route) {
            if (plot.standing() || (skip && plot.exact() && plot.pests() == 1)) continue;
            String name = normalize(plot.learned().isEmpty() ? plot.tab() : plot.learned());
            long moment = 0;
            for (Spawn spawn : history.reversed()) {
                if (matches(plot, spawn.name())) {
                    moment = spawn.moment();
                    if (plot.learned().isEmpty()) name = spawn.name();
                    break;
                }
            }
            if (usable(name) && !name.equals(here)) {
                options.add(new Candidate(name, plot.pests(), plot.distance(), moment));
            }
        }
        if (mode.equals("latest")) {
            for (Spawn spawn : history) {
                if (!spawn.name().equals(here) && usable(spawn.name())
                        && route.stream().noneMatch(p -> matches(p, spawn.name()))) {
                    options.add(new Candidate(spawn.name(), spawn.amount(), Double.POSITIVE_INFINITY, spawn.moment()));
                }
            }
        }
        var near = Comparator.comparingDouble(Candidate::distance);
        var full = Comparator.comparingLong(Candidate::pests).reversed();
        var order = switch (mode) {
            case "latest" -> Comparator.comparingLong(Candidate::moment).reversed().thenComparing(near).thenComparing(full);
            case "most" -> full.thenComparing(near);
            default -> near.thenComparing(full);
        };
        return options.stream().filter(c -> Double.isFinite(c.distance()) || mode.equals("most")
                        || (mode.equals("latest") && c.moment() > 0))
                .min(order).map(c -> new PestWarpChoice(c.name(), c.pests(),
                        mode.equals("latest") && c.moment() == 0 ? "nearest" : mode)).orElse(null);
    }
}
