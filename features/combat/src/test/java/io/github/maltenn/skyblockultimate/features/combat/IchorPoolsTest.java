package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Next;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IchorPoolsTest {
    private static final String CAST = "Casting Spell: Ichor Pool!";
    private ReplayHarness game;
    private Values values;
    private Instant now = Instant.EPOCH;
    private Vec3 feet = new Vec3(-100.3, 79, -105.2);

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().shareOffers().setKey("G");
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "kuudra");
        game.accept(new Facts.PartyInfo(true, List.of()));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void pass(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(2);
    }

    private List<Shape.Label> labels() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Label.class::isInstance)
                .map(Shape.Label.class::cast).filter(l -> l.text().startsWith("Ichor")).toList();
    }

    private Optional<String> offered() {
        return game.services().shareOffers().next().map(Next::text);
    }

    @Test
    void yourPoolStaysWhereYouCastItAndIsOfferedOnce() {
        chat(CAST);
        assertEquals("Ichor · 20s", labels().getFirst().text());
        assertEquals(new Vec3(-100.5, 80.5, -105.5), labels().getFirst().position());
        assertEquals(Optional.of("Ichor pool casted at -101 79 -106"), offered());
        assertTrue(values.get(IchorPools.INSIDE).orElseThrow());
        feet = feet.add(9, 0, 0);
        pass(5);
        assertFalse(values.get(IchorPools.INSIDE).orElseThrow());
        assertEquals(15L, values.get(IchorPools.SECONDS).orElseThrow());
        chat("Party > [MVP+] Me: Ichor pool casted at -101 79 -106");
        assertEquals(1, labels().size());
        assertEquals("Ichor · 15s", labels().getFirst().text());
        pass(4);
        game.ticks(20);
        assertTrue(offered().isEmpty());
        pass(11);
        assertEquals(List.of(), labels());
        assertTrue(values.get(IchorPools.SECONDS).isEmpty());
    }

    @Test
    void castingAgainOnTheSameSpotStartsTheTimeAgain() {
        chat(CAST);
        pass(15);
        chat(CAST);
        assertEquals(List.of("Ichor · 20s"), labels().stream().map(Shape.Label::text).toList());
        chat("Party > [MVP+] Me: Ichor pool casted at -101 79 -106");
        pass(6);
        assertEquals(List.of("Ichor · 14s"), labels().stream().map(Shape.Label::text).toList());
    }

    @Test
    void aTeammatesPoolCountsInKuudraOnly() {
        chat("Party > Alex ቾ: Ichor pool casted at -95 79 -100");
        chat("Alex: Ichor pool casted at -80 79 -100");
        chat("Party > Alex: Ichor pool casted at 900 79 -100");
        assertEquals(1, labels().size());
        assertTrue(offered().isEmpty());
        pass(3);
        chat(CAST);
        assertEquals(List.of("Ichor · 17s", "Ichor · 20s"), labels().stream().map(Shape.Label::text).toList());
        location("mini2B", "crimson_isle");
        assertEquals(List.of(), labels());
        assertTrue(offered().isEmpty());
        chat("Party > Alex: Ichor pool casted at -95 79 -100");
        assertEquals(List.of(), labels());
        chat(CAST);
        assertEquals(1, labels().size());
        assertTrue(offered().isEmpty());
        game.kernel().services().get(Settings.class).set(AbilityAreas.ICHOR, false);
        assertEquals(List.of(), labels());
        chat(CAST);
        assertEquals(List.of(), labels());
    }
}
