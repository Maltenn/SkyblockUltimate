package io.github.maltenn.skyblockultimate.core.keys;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** Immutable priority order. All player-facing variant numbers start at one. */
public record KeyPlan(List<KeyVariant> variants, String otherwise) {
    public static final int MAX_VARIANTS = 8;
    public static final KeyPlan EMPTY = new KeyPlan(List.of(), "");

    public KeyPlan {
        if (variants.size() > MAX_VARIANTS) {
            throw new IllegalArgumentException("a key can have at most " + MAX_VARIANTS + " variants");
        }
        variants = List.copyOf(variants);
        otherwise = otherwise.isEmpty() ? "" : KeyVariant.checked(otherwise);
    }

    /** Zero denotes the fallback. */
    public record Choice(int variant, String command) {}

    public Optional<Choice> choose(Function<String, Object> lookup) {
        for (int i = 0; i < variants.size(); i++) {
            KeyVariant variant = variants.get(i);
            if (variant.condition().test(lookup)) {
                return Optional.of(new Choice(i + 1, variant.command()));
            }
        }
        return otherwise.isEmpty() ? Optional.empty() : Optional.of(new Choice(0, otherwise));
    }

    public boolean isEmpty() {
        return variants.isEmpty() && otherwise.isEmpty();
    }

    public KeyPlan with(KeyVariant variant) {
        var copy = new ArrayList<>(variants);
        copy.add(variant);
        return new KeyPlan(copy, otherwise);
    }

    private int index(int number) {
        if (number < 1 || number > variants.size()) {
            throw new IllegalArgumentException("no variant " + number + " on this key");
        }
        return number - 1;
    }

    public KeyPlan without(int number) {
        var copy = new ArrayList<>(variants);
        copy.remove(index(number));
        return new KeyPlan(copy, otherwise);
    }

    public KeyPlan moved(int from, int to) {
        var copy = new ArrayList<>(variants);
        copy.add(index(to), copy.remove(index(from)));
        return new KeyPlan(copy, otherwise);
    }
}
