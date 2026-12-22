package io.github.maltenn.skyblockultimate.core.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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
        int skipped = 0;
        try {
            var root = JsonParser.parseReader(reader).getAsJsonObject();
            String notice = root.get("notice").getAsString();
            for (var entry : root.getAsJsonArray("recipes")) {
                try {
                    var row = entry.getAsJsonArray();
                    String type = row.get(0).getAsString();
                    var kind = type.equals("katgrade") ? RecipeKind.KAT_UPGRADE
                            : RecipeKind.valueOf(type.toUpperCase(Locale.ROOT));
                    var output = stack(row.get(1).getAsJsonArray(), 0);
                    var inputs = new ArrayList<RecipeStack>();
                    for (var element : row.get(2).getAsJsonArray()) {
                        var part = element.getAsJsonArray();
                        inputs.add(stack(part, part.get(2).getAsBigDecimal().intValueExact()));
                    }
                    String base = type + "/" + output.key() + "/";
                    rows.add(new Recipe(base + counts.merge(base, 1, Integer::sum), kind, inputs, List.of(output),
                            row.get(3).getAsBigDecimal().longValueExact(), text(row, 4).map(Long::parseLong)
                            .map(Duration::ofSeconds), text(row, 5), text(row, 6)));
                } catch (RuntimeException malformed) {
                    skipped++;
                }
            }
            return new RecipeData(notice, List.copyOf(rows), skipped);
        } catch (RuntimeException malformed) {
            return new RecipeData("", List.of(), 1);
        }
    }

    private static RecipeStack stack(JsonArray pair, int slot) {
        return new RecipeStack(pair.get(0).getAsString(), pair.get(1).getAsBigDecimal().longValueExact(), slot);
    }

    private static Optional<String> text(JsonArray row, int index) {
        return index >= row.size() || row.get(index).isJsonNull() ? Optional.empty()
                : Optional.of(row.get(index).getAsString());
    }
}
