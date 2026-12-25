package io.github.maltenn.skyblockultimate.features.foraging;

import java.util.Optional;

record AxeCut(Double predicted, int sure, int maybe) {
    static AxeCut estimate(String kind, Optional<Double> expected, Optional<Double> sweep, double factor) {
        var clean = expected.or(() -> sweep.flatMap(s ->
                SweepCurve.expected(AxeTrees.curve(kind), s).stream().boxed().findFirst()));
        if (clean.isEmpty()) return new AxeCut(null, 1, 0);
        double logs = clean.get() * factor;
        int whole = (int) Math.floor(logs);
        return new AxeCut(logs, whole + 1, logs >= whole + .05 ? 1 : 0);
    }

    String label() {
        if (predicted == null) return "Logs unknown";
        long tenths = Math.round(predicted * 10);
        return "About " + tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + (tenths == 10 ? " log" : " logs");
    }
}
