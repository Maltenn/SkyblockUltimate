package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SignSuggestions;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

final class RancherSign implements SignSuggestions.Provider {
    private final BooleanSupplier enabled;
    private final Supplier<String> lastCrop;
    private final Map<String, Integer> tuned;
    private final ToIntFunction<String> target;
    private List<String> checked;
    private List<Suggestion> answers;

    RancherSign(BooleanSupplier enabled, Supplier<String> lastCrop, Map<String, Integer> tuned,
                ToIntFunction<String> target) {
        this.enabled = enabled;
        this.lastCrop = lastCrop;
        this.tuned = tuned;
        this.target = target;
    }

    void invalidate() {
        checked = null;
    }

    /** Source: SkyHanni SignUtils.kt, Skyblocker AbstractSignEditScreenMixin.java; OBSERVED */
    static final TextPattern PROMPT = TextPattern.of("garden.rancher_sign",
            "(?i)(?:(?:enter|set|select|choose) (?:your )?)?(?:max(?:imum)? speed(?: cap)?|speed cap|speed limit)[:!]?",
            "Set your speed cap", "Enter max speed", "Maximum Speed", "Set your speed cap!", "speed cap!");

    @Override
    public Optional<Suggestion> suggest(List<String> lines) {
        return suggestions(lines).stream().findFirst();
    }

    @Override
    public List<Suggestion> suggestions(List<String> lines) {
        if (!enabled.getAsBoolean()) return List.of();
        // PriceSign rechecks the same lines each frame while the sign is open.
        if (!lines.equals(checked)) {
            answers = matches(lines) ? choices() : List.of();
            checked = List.copyOf(lines);
        }
        return answers;
    }

    private List<Suggestion> choices() {
        var results = new ArrayList<Suggestion>();
        String crop = lastCrop.get();
        int first = 0;
        if (crop != null) {
            Integer learned = tuned.get(crop);
            if (learned != null) results.add(new Suggestion(learned.toString(), "Tuned for " + crop));
            first = target.applyAsInt(crop);
            results.add(new Suggestion(Integer.toString(first), crop + " speed"));
        }
        // The registry shows six choices. Avoid a second stop for the same layout speed.
        var groups = new TreeMap<Integer, List<String>>();
        for (String name : FarmGuide.LAYOUTS.keySet()) {
            int speed = target.applyAsInt(name);
            if (speed != first) groups.computeIfAbsent(speed, ignored -> new ArrayList<>()).add(name);
        }
        groups.forEach((speed, names) -> {
            names.sort(String::compareTo);
            results.add(new Suggestion(speed.toString(), String.join(", ", names)));
        });
        return List.copyOf(results);
    }

    private static boolean matches(List<String> lines) {
        String previous = "";
        for (String line : lines) {
            String text = line.strip();
            if (PROMPT.compiled().matcher(text).matches()
                    || PROMPT.compiled().matcher(previous + " " + text).matches()) return true;
            previous = text;
        }
        return false;
    }
}
