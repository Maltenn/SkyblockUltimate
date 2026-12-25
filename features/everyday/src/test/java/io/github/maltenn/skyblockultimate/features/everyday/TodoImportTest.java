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
    void aTaskThatReadsTheTabList() {
        assertEquals("tab: Commissions * DONE", read("{\"label\":\"x\",\"triggerTarget\":\"TAB_LIST\","
                + "\"triggerMatcher\":\"REGEX\",\"trigger\":\"Commissions .* DONE\"}").chat());
        assertEquals("sidebar: Boss slain", read("{\"label\":\"x\",\"triggerTarget\":\"SIDEBAR\",\"trigger\":\"Boss slain\"}").chat());
        assertEquals("bar: Fuel empty", read("{\"label\":\"x\",\"triggerTarget\":\"ACTION_BAR\",\"trigger\":\"Fuel empty\"}").chat());
    }

    @Test
    void aTaskFromSkyHanni() {
        var cakes = read("""
                {"label":"&&6Century Cakes","timer":172800,"trigger":"Yum! §r§eYou","icon":"cake","triggerTarget":"CHAT",
                "triggerMatcher":"CONTAINS","readyAt":{"Apple":5},"totalTriggers":1,"cronEnabled":false}""");
        assertEquals("century_cakes · Century Cakes · every 48h · 1 time · chat: Yum! You", cakes.description());
        var rose = read("""
                {"label":"Rose","timer":0,"trigger":"accepts your rose","isResetOffset":true,"totalTriggers":5}""");
        assertEquals("daily", rose.reset());
        assertTrue(rose.hour() == 19 || rose.hour() == 20, "midnight UTC is the evening before on Hypixel");
        assertEquals(5, rose.count());
        assertEquals("minecraft:cake", cakes.icon());
        assertEquals("1,15", read("{\"label\":\"x\",\"cronEnabled\":true,\"cronExpression\":\"0 0 5 1,15 * ?\"}").reset());
        assertEquals("31", read("{\"label\":\"x\",\"cronEnabled\":true,\"cronExpression\":\"0 0 5 L * ?\"}").reset());
        assertEquals("", read("{\"label\":\"x\",\"icon\":\"no § item\"}").icon());
        var neu = TodoBook.importShare(code("NEU:CUSTOMTODO/", """
                {"label":"Pads","timer":90,"trigger":"","isResetOffset":false}""")).tasks().getFirst();
        assertEquals("pads · Pads · every 2m · 1 time · ticked off by you", neu.description());
    }

    @Test
    void theirPatternsBecomePlainWords() {
        var jerry = read("""
                {"label":"Jerry","timer":360,"triggerMatcher":"REGEX",
                "trigger":"^ ?☺ You discovered a (Green Jerry|Golden Jerry)!$|^ ?☺ There is a (Green Jerry|Golden Jerry)!$"}""");
        assertEquals("☺ You discovered a * Jerry! | ☺ There is a * Jerry!", jerry.chat());
        assertEquals("every 6m", jerry.description().split(" · ")[2]);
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
                {"{\"label\":\"x\",\"triggerTarget\":\"BOSS_BAR\"}", "boss bar"},
                {"{\"label\":\"x\",\"cronEnabled\":true,\"cronExpression\":\"0 55 * * * ?\"}", "once a day"},
                {"{\"label\":\"x\",\"triggerMatcher\":\"REGEX\",\"trigger\":\"a.*\"}", "too broad"},
                {"[1]", "damaged"}, {"{", "damaged"}}) {
            var said = assertThrows(IllegalArgumentException.class, () -> read(bad[0]));
            assertTrue(said.getMessage().contains(bad[1]), said.getMessage());
        }
        assertEquals(0, TodoImport.hypixelHour(5, java.time.ZoneOffset.UTC, java.time.Instant.parse("2026-12-25T12:00:00Z")));
        assertEquals(5, TodoImport.hypixelHour(5, java.time.ZoneId.of("America/New_York"), java.time.Instant.now()));
        int hour = TodoImport.hypixelHour(5, java.time.ZoneId.systemDefault(), java.time.Instant.now());
        assertEquals(hour == 0 ? "daily" : "daily at " + hour + ":00", read("{\"label\":\"x\",\"cronEnabled\":true,\"cronExpression\":\"0 0 5 * * ?\"}")
                .description().split(" · ")[2]);
        assertThrows(IllegalArgumentException.class, () -> TodoBook.importShare("aGVsbG8="));
    }

    @Test
    void hostileTextIsRefusedAndNeverCrashes() {
        for (String text : List.of("(".repeat(5000), "(".repeat(2000) + "abc" + ")".repeat(2000), ".".repeat(5000),
                "(".repeat(400) + "abc" + ")".repeat(400), " ".repeat(5000) + "x", "a|".repeat(2500))) {
            String json = "{\"label\":\"x\",\"triggerMatcher\":\"REGEX\",\"trigger\":\"" + text + "\"}";
            try {
                assertTrue(read(json).chat().length() <= 1000);
            } catch (IllegalArgumentException said) {
                assertTrue(said.getMessage().contains("chat pattern"), said.getMessage());
            }
        }
        assertThrows(IllegalArgumentException.class, () -> read("[".repeat(3000)));
        assertEquals(1, read("{\"label\":\"x\",\"totalTriggers\":1e99999999,\"timer\":-5}").minutes());
    }

    @Test
    void anotherTaskWithTheSameShortIdIsStillAdded() {
        String nest = code("SH:CUSTOMTODO/", "{\"label\":\"Kill 10 special zealots in the Nest\",\"timer\":600}");
        String saved = TodoCommand.run("", "import " + nest).saved();
        saved = TodoCommand.run(saved, "import " + code("SH:CUSTOMTODO/",
                "{\"label\":\"Kill 10 special zealots in the End\",\"timer\":600}")).saved();
        assertEquals(2, new TodoBook(saved).tasks().size());
        assertTrue(TodoCommand.run(saved, "import " + nest).message().contains("already there or no room: 1"));
    }

    @Test
    void commandsAndMinutes() {
        String saved = TodoCommand.run("", "import " + code("SH:CUSTOMTODO/", "{\"label\":\"Pads\",\"timer\":600}")).saved();
        assertEquals(10, new TodoBook(saved).find("pads").minutes());
        saved = TodoCommand.run(saved, "reset pads minutes 30").saved();
        var task = new TodoBook(saved).find("pads");
        assertEquals("every 30m", task.description().split(" · ")[2]);
        assertEquals(1800, task.pause());
        assertEquals(task, TodoBook.importShare(new TodoBook(saved).share()).find("pads"));
        assertFalse(TodoWords.usable("ab | long enough"));
        assertFalse(TodoWords.usable("***"));
    }
}
