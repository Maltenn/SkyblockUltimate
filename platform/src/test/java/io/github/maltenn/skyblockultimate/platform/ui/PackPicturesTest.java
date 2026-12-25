package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import org.junit.jupiter.api.Test;

class PackPicturesTest {
    /** The loader takes a field of that name first and refuses overloads; the client game test asks the loader itself. */
    @Test
    void catharsisEntrypointNamesOneStaticMethod() throws Exception {
        var root = JsonParser.parseString(Files.readString(Path.of("src/main/resources/fabric.mod.json")));
        String[] name = root.getAsJsonObject().getAsJsonObject("entrypoints")
                .getAsJsonArray("catharsis:imc/item_id").get(0).getAsString().split("::");
        Class<?> type = Class.forName(name[0]);
        assertTrue(Arrays.stream(type.getDeclaredFields()).noneMatch(field -> field.getName().equals(name[1])));
        var methods = Arrays.stream(type.getDeclaredMethods()).filter(m -> m.getName().equals(name[1])).toList();
        assertEquals(1, methods.size());
        assertTrue(Modifier.isStatic(methods.getFirst().getModifiers()));
        assertEquals(List.of(BiConsumer.class), List.of(methods.getFirst().getParameterTypes()));
    }
}
