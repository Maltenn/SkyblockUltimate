package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.SignSuggestions;
import io.github.maltenn.skyblockultimate.api.item.SignSuggestions.Suggestion;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.Look;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Both angles for the Squeaky Mousemat's sign: the crop's own first, then where you look, then the other crops. */
final class MousematSign implements SignSuggestions.Provider {
    /** Source: SkyHanni SignUtils.kt; OBSERVED */
    static final TextPattern YAW = TextPattern.of("garden.mousemat_sign_yaw", "Set Yaw Above!", "Set Yaw Above!");
    /** Source: SkyHanni SignUtils.kt; OBSERVED */
    static final TextPattern PITCH = TextPattern.of("garden.mousemat_sign_pitch", "Set Pitch Below!", "Set Pitch Below!");

    private final BooleanSupplier enabled;
    private final Supplier<Optional<Look>> look;
    private final Supplier<String> lastCrop;
    private final BiFunction<String, Look, Look> target;
    private Look seen;
    private String crop;
    private List<Suggestion> answers = List.of();

    /** @param target the angles for a crop, facing as near as possible to the look given */
    MousematSign(BooleanSupplier enabled, Supplier<Optional<Look>> look, Supplier<String> lastCrop,
                 BiFunction<String, Look, Look> target) {
        this.enabled = enabled;
        this.look = look;
        this.lastCrop = lastCrop;
        this.target = target;
    }

    void invalidate() {
        seen = null;
    }

    @Override
    public Optional<Suggestion> suggest(List<String> lines) {
        return suggestions(lines).stream().findFirst();
    }

    @Override
    public List<Suggestion> suggestions(List<String> lines) {
        if (lines.size() < 4 || !YAW.compiled().matcher(lines.get(1).strip()).matches()
                || !PITCH.compiled().matcher(lines.get(2).strip()).matches() || !enabled.getAsBoolean()) return List.of();
        Look now = look.get().orElse(null);
        if (now == null) return List.of();
        // Asked again in every frame while the sign is open.
        if (!now.equals(seen) || !Objects.equals(crop, lastCrop.get())) {
            seen = now;
            crop = lastCrop.get();
            answers = choices(now);
        }
        return answers;
    }

    private List<Suggestion> choices(Look now) {
        var results = new ArrayList<Suggestion>();
        if (crop != null) add(results, target.apply(crop, now), crop);
        add(results, now, "Where you look now");
        for (String name : FarmGuide.LAYOUTS.keySet().stream().sorted().toList()) {
            if (!name.equals(crop)) add(results, target.apply(name, now), name);
        }
        return List.copyOf(results);
    }

    /** Crops with the same angles share a stop, as the sign shows six at most. */
    private static void add(List<Suggestion> results, Look look, String label) {
        String yaw = number(look.yaw()), pitch = number(look.pitch());
        String shown = yaw + " / " + pitch;
        for (int i = 0; i < results.size(); i++) {
            var old = results.get(i);
            if (old.text().equals(yaw) && old.last().orElse("").equals(pitch)) {
                results.set(i, new Suggestion(yaw, old.label().replace(" · " + shown, "") + ", " + label + " · " + shown,
                        Optional.of(pitch)));
                return;
            }
        }
        results.add(new Suggestion(yaw, label + " · " + shown, Optional.of(pitch)));
    }

    static String number(float angle) {
        String text = String.format(Locale.ROOT, "%.1f", angle);
        if (text.endsWith(".0")) text = text.substring(0, text.length() - 2);
        return text.equals("-0") ? "0" : text;
    }
}
