package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

@Experimental
public record Recipe(String id, RecipeKind kind, List<RecipeStack> inputs, List<RecipeStack> outputs,
                     long coins, Optional<Duration> time, Optional<String> where, Optional<String> requirement) {
    public Recipe {
        inputs = List.copyOf(inputs);
        outputs = List.copyOf(outputs);
        if (id.isBlank() || outputs.isEmpty() || coins < 0 || time.filter(Duration::isNegative).isPresent())
            throw new IllegalArgumentException("Invalid recipe");
    }
}
