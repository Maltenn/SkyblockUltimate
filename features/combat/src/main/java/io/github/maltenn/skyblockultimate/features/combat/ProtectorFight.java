package io.github.maltenn.skyblockultimate.features.combat;

import java.util.List;
import java.util.Optional;

final class ProtectorFight {
    record Result(int place, double damage, double topDamage, long zealots, long weight,
                  boolean estimated, List<String> reached) {}

    private Long baseline;
    private long kills;
    private Long sidebarHp;
    private Long mobHp;
    private long max = 5_000_000;
    private Double damage;
    private Double finalDamage;
    private int place;
    private double first;
    private Long contributed;

    long zealots(long totalKills) {
        if (baseline == null || totalKills < baseline + kills) baseline = totalKills;
        kills = totalKills - baseline;
        return kills;
    }

    long zealots() { return kills; }
    void hp(long value) { sidebarHp = value; }
    void clearSidebarHp() { sidebarHp = null; }
    Long hp() { return sidebarHp != null ? sidebarHp : mobHp; }
    long maxHp() { return max; }
    void damage(double value) { damage = value; }
    Double damage() { return damage; }

    void bodyHp(long value, long maximum) {
        mobHp = value;
        if (maximum > 0) max = maximum;
    }

    void yourLine(double value, int position) {
        finalDamage = value;
        place = position;
    }

    void damager(int position, String player, double value) {
        if (position == 1) first = value;
    }

    void zealotsLine(long value) { contributed = value; }

    Optional<Result> result() {
        if (finalDamage == null || contributed == null) return Optional.empty();
        double top = place == 1 ? finalDamage : first;
        long weight = ProtectorWeight.of(place, finalDamage, top, contributed);
        return Optional.of(new Result(place, finalDamage, top, contributed, weight,
                place > 8 || top <= 0, ProtectorWeight.reached(weight)));
    }

    void reset() {
        baseline = sidebarHp = mobHp = contributed = null;
        kills = 0;
        max = 5_000_000;
        damage = finalDamage = null;
        first = 0;
        place = 0;
    }
}
