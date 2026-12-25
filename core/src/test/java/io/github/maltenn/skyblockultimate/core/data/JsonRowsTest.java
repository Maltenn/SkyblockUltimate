package io.github.maltenn.skyblockultimate.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class JsonRowsTest {
    private final List<String> rows = new ArrayList<>();

    private String read(String json) throws DataFormatException {
        return JsonRows.read(json.getBytes(StandardCharsets.UTF_8), "list", "rows", (name, row) -> rows.add(name + "=" + row))
                .toString();
    }

    @Test
    void handsRowsOverAndKeepsTheRest() throws DataFormatException {
        assertEquals("{\"a\":1,\"rows\":[],\"b\":{\"rows\":[3]}}", read("{\"a\":1,\"rows\":[{\"x\":\"é\"},2],\"b\":{\"rows\":[3]}}"));
        assertEquals(List.of("null={\"x\":\"é\"}", "null=2"), rows);
        rows.clear();
        assertEquals("{\"rows\":{},\"after\":false}", read("{\"rows\":{\"A\":[1],\"B\":null},\"after\":false}"));
        assertEquals(List.of("A=[1]", "B=null"), rows);
        rows.clear();
        assertEquals("{\"rows\":7}", read("{\"rows\":7}"));
        assertEquals("{}", read("{}"));
        assertEquals(List.of(), rows);
    }

    @Test
    void refusesWhatIsNotOneWholeObject() {
        for (String bad : List.of("", "[]", "7", "{", "{\"rows\":[1", "{\"rows\":[1,}]}", "{} {}", "{\"rows\":[]} x")) {
            assertThrows(DataFormatException.class, () -> read(bad), bad);
        }
    }
}
