package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Input;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Kind;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CalculatorTest {
    private ReplayHarness game;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        assertTrue(chat("=2+2").isEmpty());
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("calculator.applied"), events::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private Optional<Hint> chat(String text) {
        return game.services().textInputs().hint(new Input(Kind.CHAT, text, List.of(), -1));
    }

    private Optional<Hint> sign(String text) {
        return game.services().textInputs().hint(new Input(Kind.SIGN, text, List.of(text, "^^^^^^", "Enter amount", ""), 0));
    }

    @Test
    void applyOnceAndClearOnDisable() {
        var hint = chat("=2.5m/4").orElseThrow();
        assertEquals(new Hint("= 625,000 (625k) · Enter fills it in", Tone.SUCCESS, Optional.of("625000")), hint);
        var values = game.session().values();
        assertTrue(values.get(Calculator.LAST).isEmpty());
        assertTrue(events.isEmpty());
        assertTrue(chat("625000").isEmpty());
        assertEquals(Optional.of(625000d), values.get(Calculator.LAST));
        assertEquals(Optional.of("2.5m/4 = 625,000"), values.get(Calculator.LAST_TEXT));
        assertEquals(List.of(Map.of("where", "chat", "expression", "2.5m/4", "result", 625000d)), events);
        assertEquals(Optional.of("1250000"), chat("=ans*2").orElseThrow().replacement());
        settings.set(Setting.toggle("everyday.calculator.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(chat("=3s").isEmpty());
        assertTrue(values.get(Calculator.LAST).isEmpty());
        assertTrue(values.get(Calculator.LAST_TEXT).isEmpty());
    }

    @Test
    void chatFiltersAndWarnings() {
        assertTrue(chat("hello 2 3").isEmpty());
        assertTrue(chat("2.5m/4").isEmpty());
        var failure = chat("=1/0").orElseThrow();
        assertEquals(new Hint("Cannot work it out: nothing can be divided by 0 (character 3)", Tone.WARNING, Optional.empty()), failure);
        assertFalse(chat("=1+").orElseThrow().toString().contains("character"));
        settings.set(Calculator.CHAT_AUTO, true);
        assertTrue(chat("/bz 3s").isEmpty());
        assertTrue(chat("hello 2 3").isEmpty());
        assertTrue(chat("123").isEmpty());
        assertTrue(chat("2+").isEmpty());
        assertEquals(Optional.of("625000"), chat("2.5m/4").orElseThrow().replacement());
        settings.set(Calculator.CHAT, false);
        assertTrue(chat("=2s").isEmpty());
    }

    @Test
    void settingsInvalidateOffers() {
        chat("=3s");
        settings.set(Calculator.SHORT_FORM, false);
        chat("192");
        assertTrue(events.isEmpty());
        settings.set(Calculator.CHAT_PREFIX, "!!");
        assertTrue(chat("=2k").isEmpty());
        settings.set(Calculator.CHAT_REPLACE, "equation");
        var hint = chat("!!10k").orElseThrow();
        assertEquals("= 10,000 · Enter fills it in", hint.label());
        assertEquals(Optional.of("10k = 10,000"), hint.replacement());
        settings.set(Calculator.CHAT_PREFIX, "long");
        settings.set(Calculator.CHAT_REPLACE, "off");
        assertTrue(chat("=2s").orElseThrow().replacement().isEmpty());
    }

    @Test
    void onlyFirstLineOfNumberSigns() {
        assertTrue(sign("").isEmpty());
        assertTrue(sign("123.45").isEmpty());
        var registry = game.services().textInputs();
        assertTrue(registry.hint(new Input(Kind.SIGN, "3s", List.of("3s", "^^^^^^", "Search", ""), 0)).isEmpty());
        assertTrue(registry.hint(new Input(Kind.SIGN, "3s", List.of("", "^^^^^^", "Enter price", "3s"), 3)).isEmpty());
        assertEquals(Tone.WARNING, sign("1+").orElseThrow().tone());
        assertEquals(Optional.of("204"), sign("3s+12").orElseThrow().replacement());
        assertTrue(sign("204").isEmpty());
        assertEquals(List.of(Map.of("where", "sign", "expression", "3s+12", "result", 204d)), events);
        settings.set(Calculator.SIGN_ROUND, "up");
        assertEquals(Optional.of("3"), sign("5/2").orElseThrow().replacement());
        settings.set(Calculator.SIGNS, false);
        assertTrue(sign("3s").isEmpty());
    }

    private String calc(String text) {
        return game.services().modCommands().run("calc" + (text.isEmpty() ? "" : " " + text)).text();
    }

    @Test
    void theCommandAnswersAndRemembers() {
        assertEquals("2.5m / 4 = 625,000 (625k)", calc("2.5m / 4"));
        assertEquals("ans*2 = 1,250,000 (1.3M)".length(), calc("ans*2").length());
        assertEquals("sqrt(3^2 + 4^2) = 5", calc("sqrt(3^2 + 4^2)"));
        assertEquals(Map.of("where", "command", "expression", "sqrt(3^2 + 4^2)", "result", 5d), events.getLast());
        assertEquals("nothing can be divided by 0 at \"/0\"", calc("1/0"));
        assertEquals("a number is missing at the end", calc("1+"));
        assertEquals("purse not known at \"purse\"", calc("purse"));
        assertEquals("Type a sum, such as /sbu calc 2.5m / 4", calc(""));
    }

    @Test
    void amountsAfterAnItemName() {
        assertEquals(Optional.of("/gfs enchanted coal 192"), chat("/gfs enchanted coal 3*64").orElseThrow().replacement());
        assertEquals(Optional.of("/gfs ENCHANTED_COAL 192"), chat("/gfs ENCHANTED_COAL 3s").orElseThrow().replacement());
        assertEquals("= 192 · Enter fills it in", chat("/getfromsacks coal 3 * 64").orElseThrow().label());
        assertEquals(Optional.of("/getfromsacks coal 192"), chat("/getfromsacks coal 3 * 64").orElseThrow().replacement());
        assertTrue(chat("/getfromsacks coal 192").isEmpty(), "taken over");
        assertEquals(Map.of("where", "command", "expression", "3 * 64", "result", 192d), events.getLast());
        for (String plain : List.of("/gfs coal 64", "/gfs coal", "/gfs 3*64", "/gfs jacobs ticket 2", "/gfs absorbent coal",
                "/gfs coal 3*", "/gfs coal 1-5", "/msg Bob 2+2", "/bz 3s", "/gfs coal 0*4", "/gfs coal  -2*3")) {
            assertTrue(chat(plain).isEmpty(), plain);
        }
        settings.set(Calculator.COMMANDS, false);
        assertTrue(chat("/gfs coal 3*64").isEmpty());
    }
}
