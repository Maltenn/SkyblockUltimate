package io.github.maltenn.skyblockultimate.core.item;

import com.google.gson.JsonArray;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.core.data.DataFormatException;
import io.github.maltenn.skyblockultimate.core.data.JsonRows;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public record RecipeData(String notice, List<Recipe> recipes, int skipped) {
    private static final class Bundle {
        static final RecipeData DATA = readBundle();
    }

    public static RecipeData bundled() { return Bundle.DATA; }

    private static RecipeData readBundle() {
        try (var stream = RecipeData.class.getResourceAsStream("/skyblockultimate/recipes.json")) {
            if (stream != null) return parse(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException ignored) {
            // Absent or unreadable optional catalogue.
        }
        return new RecipeData("", List.of(), 1);
    }

    public static RecipeData parse(Reader reader) {
        var rows = new ArrayList<Recipe>();
        var counts = new HashMap<String, Integer>();
        var parts = new HashMap<RecipeStack, RecipeStack>();
        int[] skipped = {0};
        try {
            var root = JsonRows.read(reader, "recipes", "recipes", (none, entry) -> {
                try {
                    var row = entry.getAsJsonArray();
                    String type = row.get(0).getAsString();
                    var kind = type.equals("katgrade") ? RecipeKind.KAT_UPGRADE
                            : RecipeKind.valueOf(type.toUpperCase(Locale.ROOT));
                    var output = stack(parts, row.get(1).getAsJsonArray(), 0);
                    var inputs = new ArrayList<RecipeStack>();
                    for (var element : row.get(2).getAsJsonArray()) {
                        var part = element.getAsJsonArray();
                        inputs.add(stack(parts, part, part.get(2).getAsBigDecimal().intValueExact()));
                    }
                    String base = type + "/" + output.key() + "/";
                    rows.add(new Recipe(base + counts.merge(base, 1, Integer::sum), kind, inputs, List.of(output),
                            row.get(3).getAsBigDecimal().longValueExact(), text(row, 4).map(Long::parseLong)
                            .map(Duration::ofSeconds), text(row, 5), text(row, 6)));
                } catch (RuntimeException malformed) {
                    skipped[0]++;
                }
            });
            String notice = root.get("notice").getAsString();
            if (!root.get("recipes").isJsonArray()) throw new DataFormatException("no recipes");
            return new RecipeData(notice, List.copyOf(rows), skipped[0]);
        } catch (DataFormatException | RuntimeException malformed) {
            return new RecipeData("", List.of(), 1);
        }
    }

    /** The same amount in the same slot stands in many recipes: one object serves them all. */
    private static RecipeStack stack(Map<RecipeStack, RecipeStack> parts, JsonArray pair, int slot) {
        var part = new RecipeStack(pair.get(0).getAsString().intern(), pair.get(1).getAsBigDecimal().longValueExact(), slot);
        var known = parts.putIfAbsent(part, part);
        return known == null ? part : known;
    }

    private static Optional<String> text(JsonArray row, int index) {
        return index >= row.size() || row.get(index).isJsonNull() ? Optional.empty()
                : Optional.of(row.get(index).getAsString());
    }
}
