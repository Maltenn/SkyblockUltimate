package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;

class KeyShareTest {
    private static final KeyPlan PLAN = new KeyPlan(List.of(KeyVariant.parse("shift do warp garden")), "pv");

    @Test
    void roundTripAndConfirmOnlySelectedKeys() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var book = new KeyBook(new SettingsStore(thread));
        book.put(2, new KeyPlan(List.of(), "is"));
        String text = KeyShare.export(Map.of(1, PLAN, 2, KeyPlan.EMPTY));
        assertTrue(text.matches("SBU-KEYS1:[A-Za-z0-9_-]+"));
        var pending = new KeyShare.Pending();
        var preview = pending.preview(text, 0);
        assertEquals(text, KeyShare.export(preview.keys()));
        assertTrue(book.plan(1).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> pending.confirm(book, 60_000));
        pending.preview(text, 0);
        pending.cancel();
        assertThrows(IllegalArgumentException.class, () -> pending.confirm(book, 1));
        pending.preview(text, 0);
        assertEquals(1, pending.confirm(book, 59_999));
        assertThrows(IllegalArgumentException.class, () -> pending.confirm(book, 59_999));
        assertEquals("pv", book.plan(1).otherwise());
        assertEquals("shift", book.plan(1).variants().getFirst().condition().source());
        assertEquals("warp garden", book.plan(1).variants().getFirst().command());
        assertEquals("is", book.plan(2).otherwise());
    }

    @Test
    void filtersBothFallbacksAndVariants() {
        var risky = new ArrayList<>(List.of("coopadd", "trade", "gift", "give", "msg", "w", "tell", "r", "reply",
                "pc", "gc", "oc", "ac", "cc", "chat", "guild leave", "g leave", "pk", "pt", "rpt", "pd"));
        for (String group : List.of("p", "party", "g", "guild")) {
            for (String action : List.of("transfer", "kick", "disband", "chat")) {
                risky.add(group + " " + action);
            }
        }
        for (String prefix : risky) {
            String command = prefix + " someone";
            assertTrue(KeyShare.risk("/" + command.toUpperCase(java.util.Locale.ROOT)).isPresent());
            var plan = new KeyPlan(List.of(KeyVariant.parse("true do " + command)), command);
            var result = KeyShare.read(KeyShare.export(Map.of(1, plan)));
            assertTrue(result.keys().isEmpty(), prefix);
            assertEquals(2, result.skipped().size());
            assertTrue(result.skipped().stream().allMatch(s -> !s.reason().isBlank()));
        }
        for (String safe : List.of("warp garden", "pv", "wardrobe", "p warp", "pt", "pw", "sbmenu", "is")) {
            var plan = new KeyPlan(List.of(), safe);
            assertEquals(plan, KeyShare.read(KeyShare.export(Map.of(2, plan))).keys().get(2));
        }
    }

    @Test
    void damagedOrUnsupportedShares() throws IOException {
        error("bad", "no keys code");
        error(KeyShare.PREFIX + "***", "damaged");
        error(KeyShare.PREFIX + "AAAA", "damaged");
        error(pack("{"), "damaged");
        error(pack(" ".repeat(KeyShare.MAX_BYTES + 1)), "too long");
        error(pack("{\"format\":2}"), "newer version");
    }

    @Test
    void damagedFallbackDoesNotHideUsableVariants() throws IOException {
        var result = KeyShare.read(pack("""
                {"format":1,"keys":{"2":{"otherwise":false,"when":[{"if":"shift","do":"is"}]}}}
                """));
        assertEquals("is", result.keys().get(2).variants().getFirst().command());
        assertEquals(1, result.problems().size());
    }

    @Test
    void keepsUsableEntries() throws IOException {
        String row = "{\"if\":\"shift\",\"do\":\"pv\"}";
        var result = KeyShare.read(pack("""
                {"format":1,"keys":{"1":{"when":[%s]},"11":{"otherwise":"is"},
                "3":{"otherwise":"is","when":[{"if":"x ==","do":"pv"},{"if":"true","do":"bad\\ncommand"}]}}}
                """.formatted(String.join(",", java.util.Collections.nCopies(9, row)))));
        assertEquals(8, result.keys().get(1).variants().size());
        assertFalse(result.keys().containsKey(11));
        assertEquals("is", result.keys().get(3).otherwise());
        assertTrue(result.keys().get(3).variants().isEmpty());
        assertEquals(4, result.problems().size());
    }

    private static void error(String text, String expected) {
        assertTrue(assertThrows(IllegalArgumentException.class, () -> KeyShare.read(text))
                .getMessage().contains(expected));
    }

    private static String pack(String json) throws IOException {
        var out = new ByteArrayOutputStream();
        try (var gzip = new GZIPOutputStream(out)) {
            gzip.write(json.getBytes(StandardCharsets.UTF_8));
        }
        return KeyShare.PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
    }
    @Test
    void restrictDynamicImportsOnly() {
        for (String verb : List.of("plottp", "warp", "viewrecipe")) {
            var plan = new KeyPlan(List.of(KeyVariant.parse("true do visit {plot}")), verb + " {plot}");
            var decoded = KeyShare.read(KeyShare.export(Map.of(1, plan)));
            assertEquals(plan.otherwise(), decoded.keys().get(1).otherwise());
            assertEquals("fills in a value", decoded.skipped().getFirst().reason());
        }
    }

    @Test
    void manyEmptyGzipMembersCannotExhaustTheStack() throws Exception {
        var empty = new ByteArrayOutputStream();
        new GZIPOutputStream(empty).close();
        var many = new ByteArrayOutputStream();
        while (many.size() + empty.size() < KeyShare.MAX_BYTES * 3 / 2 - 100) many.write(empty.toByteArray());
        String text = KeyShare.PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(many.toByteArray());
        Throwable[] thrown = new Throwable[1];
        // The stack of a client thread that is already deep in a screen.
        var thread = new Thread(null, () -> {
            try {
                KeyShare.read(text);
            } catch (Throwable e) {
                thrown[0] = e;
            }
        }, "small stack", 256 * 1024);
        thread.start();
        thread.join();
        assertInstanceOf(IllegalArgumentException.class, thrown[0]);
    }

    @Test
    void typedKeyNumbers() {
        assertEquals(List.of(1, 3), KeyBook.numbers(" 1  3 "));
        for (String wrong : List.of("abc", "0", "-1", "1 999", "99999999999", "1.5")) {
            assertEquals("choose a key from 1 to " + KeyBook.COUNT,
                    assertThrows(IllegalArgumentException.class, () -> KeyBook.numbers(wrong)).getMessage(), wrong);
        }
    }
}
