package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.List;

record SweepSwing(double sweep, String tree, Double toughness, Double baseLogs, Double logs,
        List<Penalty> penalties, String tip, long at) {
    record Penalty(String reason, double percent, double logsAfter) {}

    SweepSwing {
        penalties = List.copyOf(penalties);
    }

    boolean thrown() {
        return penalties.stream().anyMatch(p -> p.reason().equals("throw"));
    }

    boolean wrongStyle() {
        return penalties.stream().anyMatch(p -> p.reason().equals("style"));
    }

    double lost() {
        return baseLogs == null || logs == null ? 0 : Math.max(0, baseLogs - logs);
    }

    boolean clean() {
        return penalties.isEmpty();
    }

    String penalty() {
        if (thrown()) return wrongStyle() ? "throw+style" : "throw";
        return wrongStyle() ? "style" : "";
    }
}
