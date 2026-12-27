package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Two Minecraft accounts in one co-op, one after the other in the same running game and over restarts. */
class SecondAccountTest {
    private static final UUID FIRST = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID SECOND = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final AcrossWarps<Object> KEPT = new AcrossWarps<>(Object::new);
    private static final Kept<Object> OF_PROFILE = new Kept<>(Object::new);

    private Instant now = Instant.parse("2026-12-27T12:00:00Z");

    private ReplayHarness start(Path folder, UUID account) {
        var game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().account(account);
        return game;
    }

    private void login(ReplayHarness game, UUID account) {
        game.accept(new Facts.Connection(false));
        game.ticks(20);
        game.services().account(account);
        game.warp("mini1", "hub", "Apple (Co-op)", PROFILE);
        second(game);
    }

    private void second(ReplayHarness game) {
        now = now.plusSeconds(1);
        game.ticks(20);
    }

    private static long auctions(ReplayHarness game) {
        return game.session().values().get(Id.of("auctions.to_collect")).map(Long.class::cast).orElse(0L);
    }

    private static void sold(ReplayHarness game, String item) {
        game.accept(new Facts.Chat(GameText.of("[Auction] Sky bought " + item + " for 5,000 coins CLICK"), false));
    }

    @Test
    void aNoteThatCannotBeReadHoldsTheProfileBack(@TempDir Path folder) throws Exception {
        var game = start(folder, FIRST);
        login(game, FIRST);
        sold(game, "Book");
        second(game);
        game.services().flush();
        Path note;
        try (var files = Files.walk(folder)) {
            note = files.filter(f -> f.getFileName().toString().equals(PROFILE + ".owner")).findFirst().orElseThrow();
        }
        byte[] text = Files.readAllBytes(note);
        Files.delete(note);
        Files.createDirectory(note);

        var later = start(folder, SECOND);
        login(later, SECOND);
        assertTrue(later.session().values().get(SkyblockValues.PROFILE_ID).isEmpty());
        assertEquals(0, auctions(later), "not the numbers of the first account");
        sold(later, "Bow");
        Files.delete(note);
        Files.write(note, text);
        second(later);
        second(later);
        assertTrue(later.session().values().get(SkyblockValues.PROFILE_ID).orElseThrow().startsWith(PROFILE + "_"));
        later.services().flush();

        var owner = start(folder, FIRST);
        login(owner, FIRST);
        assertEquals(1, auctions(owner), "as the first account left them");
    }

    @Test
    void theNumbersOfOneAreNeverTheOthers(@TempDir Path folder) {
        var game = start(folder, FIRST);
        login(game, FIRST);
        assertEquals(PROFILE, game.session().values().get(SkyblockValues.PROFILE_ID).orElseThrow());
        sold(game, "Book");
        sold(game, "Hyperion");
        second(game);
        assertEquals(2, auctions(game));
        Object kept = KEPT.of(game.session().values()), mine = OF_PROFILE.of(game.session().values());
        login(game, FIRST);
        assertSame(kept, KEPT.of(game.session().values()), "a new login of the same account");
        assertTrue(game.alerts().stream().noneMatch(line -> line.contains("Another account")));

        login(game, SECOND);
        assertEquals(0, auctions(game));
        assertNotSame(kept, KEPT.of(game.session().values()));
        assertNotSame(mine, OF_PROFILE.of(game.session().values()));
        sold(game, "Bow");
        second(game);
        assertEquals(1, auctions(game));
        login(game, SECOND);
        assertEquals(1, game.alerts().stream().filter(line -> line.startsWith("button") && line.contains("Another account")).count(),
                game.alerts().toString());

        login(game, FIRST);
        assertEquals(2, auctions(game));
        game.services().flush();

        var later = start(folder, SECOND);
        login(later, SECOND);
        assertEquals(1, auctions(later));
        assertTrue(later.alerts().stream().noneMatch(line -> line.contains("Another account")), "said once");
        login(later, FIRST);
        assertEquals(2, auctions(later));
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), later.errors());
    }
}
