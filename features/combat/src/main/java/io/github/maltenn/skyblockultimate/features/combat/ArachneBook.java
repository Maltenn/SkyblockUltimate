package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.features.combat.ArachneCountdown.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

final class ArachneBook {
    interface Store {
        Optional<String> label(String key);
        void setLabel(String key, String value);
    }

    private final Store store;

    ArachneBook(Store store) { this.store = store; }

    private static String key(Kind kind, boolean runic) {
        return kind.name().toLowerCase(Locale.ROOT) + (runic ? "_runic" : "");
    }

    List<Long> samples(Kind kind) {
        List<Long> times = new ArrayList<>();
        for (String token : store.label("samples_" + key(kind, false)).orElse("").split(",")) {
            try {
                long n = Long.parseLong(token);
                if (n >= 5 && n <= 90) times.add(n);
            } catch (NumberFormatException ignored) {
                // Empty or damaged label.
            }
        }
        return times;
    }

    void record(ArachneCountdown.Sample sample) {
        var times = samples(sample.kind());
        times.add(sample.seconds());
        store.setLabel("samples_" + key(sample.kind(), false), times.stream().skip(Math.max(0, times.size() - 8))
                .map(String::valueOf).collect(Collectors.joining(",")));
    }

    Long best(Kind kind, boolean runic) {
        try {
            return store.label("best_" + key(kind, runic)).map(Long::valueOf).filter(n -> n >= 0).orElse(null);
        } catch (NumberFormatException invalid) {
            return null;
        }
    }

    boolean save(ArachneFight.Result result) {
        if (!result.startKnown() || result.kind() == Kind.UNKNOWN) return false;
        String suffix = key(result.kind(), result.runic());
        String millis = Long.toString(result.millis());
        store.setLabel("last_" + suffix, millis);
        Long best = best(result.kind(), result.runic());
        if (best != null && result.millis() >= best) return false;
        store.setLabel("best_" + suffix, millis);
        return true;
    }
}
