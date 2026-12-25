package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;

class TodoImportTest {
    private static String code(String prefix, String json) {
        return Base64.getEncoder().encodeToString((prefix + json).getBytes(StandardCharsets.UTF_8));
    }

    private static TodoTask read(String json) {
        return TodoBook.importShare(code("SH:CUSTOMTODO/", json)).tasks().getFirst();
    }

    @Test
    void aTaskFromSkyHanni() {
        var cakes = read("""
                {"label":"&&6Century Cakes","timer":172800,"trigger":"Yum! §r§eYou","icon":"cake","triggerTarget":"CHAT",
                "triggerMatcher":"CONTAINS","readyAt":{"Apple":5},"totalTriggers":1,"cronEnabled":false}""");
        assertEquals("century_cakes · Century Cakes · hours 48 · 1 · chat Yum! You", cakes.description());
        var rose = read("""
                {"label":"Rose","timer":0,"trigger":"accepts your rose","isResetOffset":true,"totalTriggers":5}""");
        assertEquals("daily", rose.reset());
        assertTrue(rose.hour() == 19 || rose.hour() == 20, "midnight UTC is the evening before on Hypixel");
        assertEquals(5, rose.count());
        var neu = TodoBook.importShare(code("NEU:CUSTOMTODO/", """
                {"label":"Pads","timer":90,"trigger":"","isResetOffset":false}""")).tasks().getFirst();
        assertEquals("pads · Pads · minutes 2 · 1 · manual", neu.description());
    }

    @Test
    void theirPatternsBecomePlainWords() {
        var jerry = read("""
                {"label":"Jerry","timer":360,"triggerMatcher":"REGEX",
                "trigger":"^ ?☺ You discovered a (Green Jerry|Golden Jerry)!$|^ ?☺ There is a (Green Jerry|Golden Jerry)!$"}""");
        assertEquals("☺ You discovered a * Jerry! | ☺ There is a * Jerry!", jerry.chat());
        assertEquals("minutes 6", jerry.description().split(" · ")[2]);
        assertTrue(TodoWords.of(jerry.chat()).in(" ☺ there is a golden jerry!"));
        assertFalse(TodoWords.of(jerry.chat()).in(" ☺ there is a dog!"));
        assertEquals("+ * Mage * Reputation", TodoImport.words(".*\\+\\d+\\s+Mage\\w*\\s+Reputation.*"));
        assertEquals("You bought * Shard!", TodoImport.words("You bought (?<name>Viper Shard!|Eel Shard!)"));
        assertEquals("ab", TodoImport.words("ab(?=c)"));
        assertEquals("a*b", TodoImport.words("a[x-z]{2,3}b").replace(" ", ""));
        for (String odd : List.of("(", "a(b", "[", "\\", "a{", "(|)", "?", "")) TodoImport.words(odd);
    }

    @Test
    void whatCannotWorkHereSaysWhy() {
        for (String[] bad : new String[][] {
                {"{\"label\":\"x\",\"triggerTarget\":\"TAB_LIST\"}", "tab list"},
                {"{\"label\":\"x\",\"cronEnabled\":true,\"cronExpression\":\"0 55 * * * ?\"}", "once a day"},
                {"{\"label\":\"x\",\"triggerMatcher\":\"REGEX\",\"trigger\":\"a.*\"}", "too broad"},
                {"[1]", "damaged"}, {"{", "damaged"}}) {
            var said = assertThrows(IllegalArgumentException.class, () -> read(bad[0]));
            assertTrue(said.getMessage().contains(bad[1]), said.getMessage());
        }
        assertEquals("daily 5", read("{\"label\":\"x\",\"cronEnabled\":true,\"cronExpression\":\"0 0 5 * * ?\"}")
                .description().split(" · ")[2]);
        assertThrows(IllegalArgumentException.class, () -> TodoBook.importShare("aGVsbG8="));
    }

    @Test
    void commandsAndMinutes() {
        String saved = TodoCommand.run("", "import " + code("SH:CUSTOMTODO/", "{\"label\":\"Pads\",\"timer\":600}")).saved();
        assertEquals(10, new TodoBook(saved).find("pads").minutes());
        saved = TodoCommand.run(saved, "reset pads minutes 30").saved();
        var task = new TodoBook(saved).find("pads");
        assertEquals("minutes 30", task.description().split(" · ")[2]);
        assertEquals(1800, task.pause());
        assertEquals(task, TodoBook.importShare(new TodoBook(saved).share()).find("pads"));
        assertFalse(TodoWords.usable("ab | long enough"));
        assertFalse(TodoWords.usable("***"));
    }
}
