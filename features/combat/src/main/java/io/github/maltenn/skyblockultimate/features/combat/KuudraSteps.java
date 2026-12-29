package io.github.maltenn.skyblockultimate.features.combat;

import java.util.List;
import java.util.Locale;

final class KuudraSteps {
    /** Basic and Hot end with the Ballista: no stun and no part for bows. */
    private static final List<String> FUEL = List.of("pre", "supplies", "build", "fuel");
    /** While the tier is unknown. */
    private static final List<String> OPEN = List.of("pre", "supplies", "build", "dps");
    private static final List<String> STUN = List.of("pre", "supplies", "build", "stun");
    private static final List<String> INFERNAL = List.of("pre", "supplies", "build", "eaten", "pods", "dps", "lair");
    private static final List<String> NAMES = List.of("", "Basic", "Hot", "Burning", "Fiery", "Infernal");

    private enum Stage { IDLE, PRE, SUPPLIES, BUILD, READY, PODS, DPS, LAIR, DONE }

    private int tier;
    private Stage stage = Stage.IDLE;
    private String inside = "";

    void tier(long number) {
        if (number >= 1 && number <= 5) tier = (int) number;
    }

    static int number(String name) { return Math.max(0, NAMES.indexOf(name)); }

    int tier() { return tier; }
    String name() { return NAMES.get(tier); }
    String inside() { return inside; }

    // Ready occupies the same position even if the sidebar arrives late.
    String step() {
        return switch (stage) {
            case IDLE -> "";
            case READY -> tier == 5 ? "eaten" : tier >= 3 ? "stun" : tier >= 1 ? "fuel" : "dps";
            default -> stage.name().toLowerCase(Locale.ROOT);
        };
    }

    private List<String> route() {
        return tier == 5 ? INFERNAL : tier >= 3 ? STUN : tier >= 1 ? FUEL : OPEN;
    }

    List<String> remaining() {
        if (stage == Stage.PODS && tier != 5) return List.of("dps");
        var path = route();
        int index = path.indexOf(step());
        return index < 0 ? List.of() : path.subList(index + 1, path.size());
    }

    void phase(String phase) {
        switch (phase) {
            case "supplies" -> advance(Stage.SUPPLIES);
            case "build" -> advance(Stage.BUILD);
            case "fuel" -> advance(Stage.READY);
            case "boss" -> { if (tier == 5) advance(Stage.LAIR); }
            case "done" -> advance(Stage.DONE);
            default -> { }
        }
    }

    void elle(String line) {
        if (KuudraPrePatterns.START.compiled().matcher(line).matches()) {
            if (stage == Stage.IDLE || stage == Stage.DONE) {
                stage = Stage.PRE;
                inside = "";
            }
        } else if (KuudraPatterns.SUPPLIES.compiled().matcher(line).matches()) phase("supplies");
        else if (KuudraPatterns.COLLECTED.compiled().matcher(line).matches()) phase("build");
        else if (KuudraPatterns.READY.compiled().matcher(line).matches()) phase("fuel");
        else if (KuudraPatterns.CLEARED.compiled().matcher(line).matches()) phase(tier == 5 ? "boss" : "done");
        else if (KuudraPatterns.LAIR.compiled().matcher(line).matches()) phase("boss");
        else if (KuudraPatterns.END.compiled().matcher(line).matches()) phase("done");
    }

    void eaten(String player) {
        if (tier >= 3 && stage == Stage.READY) {
            inside = player;
            advance(Stage.PODS);
        }
    }

    void pod() {
        if (tier >= 3 && stage.compareTo(Stage.READY) >= 0) advance(Stage.DPS);
    }

    /** Whoever comes late, or back after a disconnect, starts at the step that is said next; an end alone is no run. */
    private void advance(Stage next) {
        if (stage == Stage.IDLE && next == Stage.DONE) return;
        if (stage.compareTo(next) < 0) stage = next;
    }
}
