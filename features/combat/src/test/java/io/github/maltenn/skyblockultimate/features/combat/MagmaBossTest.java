package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.MagmaBoss.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MagmaBossTest {
    private static final String SOAK = "§7Damage Soaked:";
    private static final String KILL = "§6Kill the Magmas:";
    private static final String FORM = "§cThe boss is forming!";
    private static final String REFORM = "§cThe boss is reforming!";
    private static final String BOSS = "§7Boss: §c45%";
    private static final String HEALTH = "§7Boss Health:";
    private static final String FIFTH = "§a" + "▎".repeat(5) + "§7" + "▎".repeat(20);
    private static final String MOST = "§e" + "▎".repeat(20) + "§7" + "▎".repeat(5);
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(PHASE.id(), changes::add);
        warp("crimson_isle");
    }

    private void warp(String mode) {
        game.warp("mini1A", mode, "Lime", "691d6a3b-23ea-4541-80b5-771facc73b11");
    }

    private void board(String... lines) {
        var text = new ArrayList<GameText>();
        text.add(GameText.of("⏣ Magma Chamber"));
        for (String line : lines) text.add(GameText.of(line));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), text));
    }

    private Element card() { return values.get(CARD).orElseThrow().card(); }

    private long returns() {
        return game.said().stream().filter(s -> s.contains("Magma Boss is back")).count();
    }

    @Test
    void bossAndBarCanCoexistAndColourAloneChangesTheValue() {
        board(BOSS);
        assertEquals(Ui.card(Ui.header("Magma Boss", Ui.value("45%")), List.of()), card());
        board("§7Boss: §645%");
        board("§7Boss: §e44%");
        assertEquals(44L, values.get(PERCENT).orElseThrow());
        assertTrue(changes.isEmpty());
        board(BOSS, SOAK, MOST);
        assertEquals(Ui.card(Ui.header("Magma Boss", Ui.value("45%")), List.of(Ui.row("Damage soaked", "80%"))), card());
        assertEquals(80L, values.get(SOAKED).orElseThrow());
        board(BOSS, SOAK, "§a§7" + "▎".repeat(25));
        assertEquals(0L, values.get(SOAKED).orElseThrow());
        assertEquals(Ui.card(Ui.header("Magma Boss", Ui.value("45%")), List.of()), card());
        board(BOSS, SOAK, "§b" + "▎".repeat(25));
        assertEquals(100L, values.get(SOAKED).orElseThrow());
        assertEquals(List.of(Map.of("previous", "boss", "phase", "soaked")), changes);
        board(KILL, FIFTH);
        assertEquals(Ui.card("Magma Boss", Ui.row("Kill the magmas", "20%")), card());
        assertEquals(20L, values.get(MAGMAS).orElseThrow());
        assertTrue(values.get(SOAKED).isEmpty());
        assertTrue(values.get(PERCENT).isEmpty());
    }

    @Test
    void zeroReadingsDoNotLeaveAnEmptyCard() {
        board(HEALTH, "0/10M");
        assertTrue(values.get(CARD).isEmpty());
        board("Boss: 0%", SOAK, "§a§7" + "▎".repeat(25));
        assertEquals(0L, values.get(SOAKED).orElseThrow());
        assertEquals(0L, values.get(PERCENT).orElseThrow());
        assertTrue(values.get(CARD).isEmpty());
        board(KILL, "§7" + "▎".repeat(25));
        assertEquals(Ui.card("Magma Boss", Ui.line("Kill the magmas")), card());
    }

    @Test
    void finalHealthRequiresItsHeaderAndHandlesBothHearts() {
        board("389.6k/10M");
        board(HEALTH, "", "389.6k/10M");
        assertTrue(values.get(CARD).isEmpty());
        for (String icon : List.of("❤", "\uE010", "")) {
            board(HEALTH, "§e389.6k§f/§a10M§c" + icon);
            assertEquals(Ui.card("Magma Boss", Ui.row("Last phase", "389.6k/10M HP")), card());
        }
        board(HEALTH, "1,000,000/10M");
        assertEquals("1,000,000", values.get(CARD).orElseThrow().health());
        board(HEALTH, "1.2M/10M");
        assertEquals("last", values.get(PHASE).orElseThrow());
        assertTrue(changes.isEmpty());
    }

    @Test
    void unrelatedBarsFragmentsPlayerChatAndOtherIslandsAreSilent() {
        game.accept(new Facts.Chat(GameText.of("Player: Boss: 45%"), false));
        board(FIFTH);
        board("Other:", FIFTH);
        board(SOAK, "Other:", FIFTH);
        board(KILL, "▎".repeat(25));
        board(KILL, FIFTH + " extra");
        board("Player: Boss: 45%", FORM + " extra", HEALTH, "389.6k/10M extra");
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(changes.isEmpty());
        warp("hub");
        board(BOSS);
        assertTrue(values.get(PHASE).isEmpty());
    }

    @Test
    void formationNeedsPriorParticipationAndOptIn() {
        assertFalse(settings.get(RETURN_LINE));
        board(KILL, FIFTH);
        board(REFORM);
        assertEquals(Ui.card("Magma Boss", Ui.line("Forming")), card());
        assertTrue(values.get(MAGMAS).isEmpty());
        board(FORM);
        board(BOSS, SOAK, MOST);
        assertEquals(2, changes.size());
        assertEquals(0, returns());
        settings.set(RETURN_LINE, true);
        board(REFORM);
        board(FORM);
        board(BOSS);
        game.ticks(8);
        board("Boss: 43%");
        assertEquals(1, returns());
        assertEquals(4, changes.size());
        warp("crimson_isle");
        board("Boss: 43%");
        assertEquals(4, changes.size());
        assertEquals(1, returns());
    }

    @Test
    void leaveAndReturnDuringFormationStartsFresh() {
        settings.set(RETURN_LINE, true);
        board(KILL, FIFTH);
        board(REFORM);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Stronghold"), GameText.of(BOSS))));
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(PHASE).isEmpty());
        board(FORM);
        assertEquals(1, changes.size());
        board(HEALTH, "389.6k/10M");
        assertEquals(0, returns());
    }

    @Test
    void oneMissingUpdateDoesNotCreateAFalsePhaseOrForgetTheFight() {
        settings.set(RETURN_LINE, true);
        board(BOSS, KILL, FIFTH);
        board(BOSS, KILL);
        assertEquals("magmas", values.get(PHASE).orElseThrow());
        board(BOSS, KILL, MOST);
        assertTrue(changes.isEmpty());
        board(REFORM);
        board();
        board(HEALTH, "389.6k/10M");
        game.ticks(8);
        assertEquals(1, returns());
        assertEquals(2, changes.size());
        board();
        game.ticks(8);
        assertTrue(values.get(CARD).isEmpty());
        board(BOSS);
        assertEquals(2, changes.size());
    }
}
