package io.github.maltenn.skyblockultimate.features.garden;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

record ComposterInputs(Map<String, Integer> matter, Map<String, Integer> fuel, Map<String, Integer> npcBuy) {
    private static final System.Logger LOG = System.getLogger(ComposterInputs.class.getName());

    static ComposterInputs load() {
        try (var reader = new InputStreamReader(ComposterInputs.class.getResourceAsStream(
                "/skyblockultimate/garden/composter_inputs.json"), StandardCharsets.UTF_8)) {
            var data = JsonParser.parseReader(reader).getAsJsonObject();
            return new ComposterInputs(table(data, "organic_matter"), table(data, "fuel"), table(data, "npc_buy"));
        } catch (IOException | RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "Cannot load composter inputs", e);
            return new ComposterInputs(Map.of(), Map.of(), Map.of());
        }
    }

    private static Map<String, Integer> table(JsonObject data, String key) {
        if (!data.has(key) || !data.get(key).isJsonObject()) {
            LOG.log(System.Logger.Level.WARNING, "Missing composter table " + key);
            return Map.of();
        }
        Map<String, Integer> result = new HashMap<>();
        data.getAsJsonObject(key).asMap().forEach((id, value) -> {
            if (id.matches("[A-Z0-9_]+") && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()
                    && value.getAsString().matches("[1-9][0-9]{0,8}")) {
                result.put(id, value.getAsInt());
            } else {
                LOG.log(System.Logger.Level.WARNING, "Invalid composter entry " + key + "/" + id);
            }
        });
        return Map.copyOf(result);
    }
}
