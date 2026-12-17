package io.github.maltenn.skyblockultimate.features.combat;

import java.util.HashSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;

/** A replacement body can carry on the same fight. Only a new run forgets the peak and steps. */
final class KuudraHealthBook {
    private final Set<Integer> fired = new HashSet<>();
    private double peak;
    private double health;
    private OptionalDouble attribute = OptionalDouble.empty();

    void update(int id, double health, OptionalDouble attributeMax) {
        this.health = health;
        peak = Math.max(peak, health);
        attribute = attributeMax;
    }

    double max() {
        return Math.max(peak, attribute.orElse(0));
    }

    boolean exact() {
        return attribute.isPresent() && attribute.getAsDouble() >= peak;
    }

    double percent() {
        return max() > 0 ? Math.clamp(100 * health / max(), 0, 100) : 0;
    }

    List<Integer> crossed(List<Integer> steps) {
        double current = percent();
        return steps.stream().filter(step -> current <= step && fired.add(step)).toList();
    }

    void reset() {
        peak = health = 0;
        attribute = OptionalDouble.empty();
        fired.clear();
    }
}
