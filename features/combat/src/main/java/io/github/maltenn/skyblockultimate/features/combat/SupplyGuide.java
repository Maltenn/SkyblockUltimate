package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

record SupplyGuide(List<Shape> shapes, Target target) {
    enum Kind { PILE, DROP, NONE }
    record Target(Kind kind, Vec3 position, double distance) {}
    record Options(boolean markers, boolean nearest, boolean drops, boolean fuel, boolean line,
                   int pileColor, int targetColor, int dropColor) {}

    private static final Pattern ARGB = Pattern.compile("[a-fA-F0-9]{8}");
    private static final SupplyGuide EMPTY = new SupplyGuide(List.of(), new Target(Kind.NONE, null, 0));

    static int color(String text, String fallback) {
        return BossHighlight.color(ARGB.matcher(text).matches() ? text : fallback);
    }

    static SupplyGuide draw(SupplyRun.Snapshot run, Vec3 player, Options options) {
        boolean fuel = run.phase() == SupplyRun.Phase.FUEL;
        if (!run.phase().hauling() || fuel && !options.fuel()) return EMPTY;
        boolean drop = run.carrying();
        List<Vec3> points = run.piles();
        if (drop) {
            if (!options.drops()) return EMPTY;
            points = fuel ? run.ballista().stream().toList() : run.open();
        }
        if (points.isEmpty()) return EMPTY;
        var sorted = points.stream().sorted(Comparator.comparingDouble(player::distanceTo)).toList();
        Vec3 first = sorted.getFirst();
        var target = new Target(drop ? Kind.DROP : Kind.PILE, first, player.distanceTo(first));
        if (!options.markers()) return new SupplyGuide(List.of(), target);

        var shapes = new ArrayList<Shape>();
        if (options.line()) shapes.add(new Shape.Line(player.add(0, 1.5, 0), first, options.targetColor(), true));
        String label = drop ? "Drop here" : fuel ? "Fuel" : "Supply";
        for (int i = 0; i < sorted.size(); i++) {
            Vec3 point = sorted.get(i);
            if (i > 0 && drop) {
                shapes.add(new Shape.Label(point, label, options.dropColor(), true, false));
                continue;
            }
            if ((i > 0 && options.nearest()) || shapes.size() >= 12) break;
            int color = i == 0 ? options.targetColor() : options.pileColor();
            // Keep the sixth label when a line takes one of the twelve slots.
            if (shapes.size() < 11) shapes.add(new Shape.Beam(point, color));
            shapes.add(new Shape.Label(point, label, color, true, true));
        }
        return new SupplyGuide(List.copyOf(shapes), target);
    }
}
