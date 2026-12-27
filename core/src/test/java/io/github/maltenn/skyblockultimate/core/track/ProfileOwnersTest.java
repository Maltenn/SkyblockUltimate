package io.github.maltenn.skyblockultimate.core.track;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Two accounts of one co-op on one computer. */
class ProfileOwnersTest {
    private static final UUID FIRST = UUID.fromString("11111111-1111-4111-8111-111111111111");
    private static final UUID SECOND = UUID.fromString("22222222-2222-4222-8222-222222222222");
    /** What a launcher gives a name it did not sign in. */
    private static final UUID OFFLINE = UUID.nameUUIDFromBytes("OfflinePlayer:Finch".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final Id FARMING = Id.of("farming");

    @TempDir
    Path folder;
    private final List<String> problems = new ArrayList<>();

    /** One start of the game. */
    private final class Game {
        final ProfileOwners owners = new ProfileOwners(folder, problems::add);
        final TrackerStore store;

        Game(UUID account) {
            ClientThread thread = new ClientThread();
            thread.bindToCurrentThread();
            store = new TrackerStore(thread, InstantSource.fixed(Instant.ofEpochMilli(5)), folder, Runnable::run, problems::add);
            account(account);
        }

        void account(UUID id) {
            owners.account(id);
            store.setAccount(id);
        }

        double join(String profile) {
            store.setProfile(Optional.of(owners.key(profile)));
            return store.tracker(FARMING).total("xp");
        }

        Game add(double xp) {
            store.tracker(FARMING).add("xp", xp);
            return this;
        }

        void quit() { store.flush(); }
    }

    private Game played(UUID account, double xp) {
        var game = new Game(account);
        game.join(PROFILE);
        game.add(xp).quit();
        return game;
    }

    private double saved(UUID account) {
        return new Game(account).join(PROFILE);
    }

    private Path file(String name) { return folder.resolve(name); }

    @AfterEach
    void quiet() {
        assertEquals(List.of(), problems);
    }

    @Test
    void whatWasSavedBeforeTheUpdateStaysWithTheFirstAccount() throws Exception {
        Files.writeString(file(PROFILE + ".json"), "{\"version\":1,\"totals\":{\"farming\":{\"xp\":50}}}");
        assertEquals(50, saved(FIRST));
        assertEquals(PROFILE, new Game(FIRST).owners.key(PROFILE), "one account: the key it always had");
        byte[] before = Files.readAllBytes(file(PROFILE + ".json"));
        assertEquals(0, saved(SECOND));
        played(SECOND, 7);
        assertEquals(7, saved(SECOND));
        assertEquals(50, saved(FIRST));
        assertEquals(new String(before), Files.readString(file(PROFILE + ".json")), "not even written again");
    }

    @Test
    void anotherProfileOfTheSecondAccountIsItsOwn() {
        played(FIRST, 50);
        var game = new Game(SECOND);
        assertEquals("other", game.owners.key("other"));
        assertNotEquals(PROFILE, game.owners.key(PROFILE));
        assertEquals("other", game.owners.key("other"), "and stays so");
        assertTrue(Profiles.isMember(new Game(FIRST).owners.key("other")));
    }

    @Test
    void alphaIsKeptApartForBoth() {
        played(FIRST, 50);
        assertEquals("alpha-" + PROFILE, new Game(SECOND).owners.key("alpha-" + PROFILE), "nobody was there before");
        String own = new Game(FIRST).owners.key("alpha-" + PROFILE);
        assertTrue(own.startsWith("alpha-" + PROFILE + "_"), own);
        assertTrue(own.length() <= 64, "a name the store takes");
        assertTrue(Profiles.alpha(own));
        assertEquals(PROFILE, Profiles.uuid(own));
        assertEquals(PROFILE, Profiles.uuid(PROFILE));
        assertEquals("Apple", Profiles.uuid("alpha-Apple"));
    }

    @Test
    void anUnknownAccountReadsAsBeforeAndOwnsNothing() {
        for (UUID nobody : new UUID[] {null, OFFLINE}) {
            var owners = new ProfileOwners(folder, problems::add);
            owners.account(nobody);
            assertEquals(PROFILE, owners.key(PROFILE));
        }
        assertFalse(Files.exists(file(PROFILE + ".owner")));
        played(FIRST, 50);
        assertEquals(50, saved(OFFLINE));
        assertEquals(50, saved(FIRST));
    }

    @Test
    void theAccountChangesWhileTheGameRuns() {
        var game = played(FIRST, 50);
        game.add(1);
        game.account(SECOND);
        assertEquals("unknown", game.store.profile(), "nothing more goes to the first one");
        assertEquals(0, game.store.tracker(FARMING).total("xp"));
        assertEquals(0, game.store.tracker(FARMING).session("xp"));
        assertEquals(0, game.join(PROFILE));
        game.add(7);
        game.account(SECOND);
        assertEquals(7, game.store.tracker(FARMING).total("xp"), "a warp is no change");
        game.account(FIRST);
        assertEquals(51, game.join(PROFILE));
        game.account(SECOND);
        assertEquals(7, game.join(PROFILE));
        game.quit();
        assertEquals(51, saved(FIRST));
        assertEquals(7, saved(SECOND));
    }

    @Test
    void aDamagedSaveGoesToNobodyElse() throws Exception {
        played(FIRST, 50);
        played(FIRST, 1);
        Files.writeString(file(PROFILE + ".json"), "{\"totals\":");
        Files.writeString(file(PROFILE + ".json.bak"), "");
        played(SECOND, 7);
        assertEquals("{\"totals\":", Files.readString(file(PROFILE + ".json")), "left for its owner");
        assertEquals(7, saved(SECOND));
    }

    @Test
    void aDamagedNoteMixesNobodyWhoHasAFile() throws Exception {
        played(FIRST, 50);
        played(SECOND, 7);
        for (String text : new String[] {"", "\0\0\0", "nobody"}) {
            Files.writeString(file(PROFILE + ".owner"), text);
            assertEquals(7, saved(SECOND));
            assertEquals(50, saved(FIRST));
            assertEquals(FIRST.toString(), Files.readString(file(PROFILE + ".owner")));
        }
        Files.delete(file(PROFILE + ".owner"));
        assertEquals(7, saved(SECOND));
        assertEquals(50, saved(FIRST));
    }

    @Test
    void aNoteOfBytesThatAreNoTextIsWrittenAgain() throws Exception {
        played(FIRST, 50);
        played(SECOND, 7);
        Files.write(file(PROFILE + ".owner"), new byte[] {(byte) 0xFF, (byte) 0xFE, 0, (byte) 0x80});
        assertEquals(50, saved(FIRST));
        assertEquals(FIRST.toString(), Files.readString(file(PROFILE + ".owner")));
        assertEquals(7, saved(SECOND));
    }

    /** A folder in its place cannot be read as a file, on any system. */
    private void hold() throws Exception {
        Files.move(file(PROFILE + ".owner"), file("held"));
        Files.createDirectory(file(PROFILE + ".owner"));
    }

    private void release() throws Exception {
        Files.delete(file(PROFILE + ".owner"));
        Files.move(file("held"), file(PROFILE + ".owner"));
    }

    @Test
    void whileTheNoteCannotBeReadNobodyGetsTheNumbers() throws Exception {
        played(FIRST, 50);
        hold();
        var second = new Game(SECOND).owners;
        var first = new Game(FIRST).owners;
        assertNull(second.key(PROFILE), "not the numbers of the first one");
        assertNull(first.key(PROFILE), "nor new ones for their owner");
        release();
        assertEquals(PROFILE, first.key(PROFILE));
        assertTrue(Profiles.isMember(second.key(PROFILE)));
        assertEquals(2, problems.size(), "once each");
        problems.clear();
    }

    @Test
    void aNoteThatStaysUnreadableLeavesAPlayerAloneOnThisComputerTheirNumbers() throws Exception {
        played(FIRST, 50);
        hold();
        var owners = new Game(FIRST).owners;
        for (int i = 1; i < ProfileOwners.TRIES; i++) assertNull(owners.key(PROFILE));
        assertEquals(PROFILE, owners.key(PROFILE));
        owners.account(FIRST);
        assertEquals(PROFILE, owners.key(PROFILE), "and at the next warp at once");
        owners.account(SECOND);
        assertNull(owners.key(PROFILE), "another account waits again");
        problems.clear();
    }

    @Test
    void withASecondAccountItStaysOpenUntilTheNoteCanBeRead() throws Exception {
        played(FIRST, 50);
        var other = new Game(SECOND);
        other.store.setProfile(Optional.of(other.owners.key("other")));
        hold();
        for (UUID account : List.of(FIRST, SECOND)) {
            // The second one left a note on a profile of its own, the first one a file of its account.
            if (account.equals(SECOND)) Files.writeString(file("account-" + FIRST + ".json"), "{}");
            var owners = new Game(account).owners;
            for (int i = 0; i < 2 * ProfileOwners.TRIES; i++) assertNull(owners.key(PROFILE));
            assertTrue(owners.stuck(PROFILE));
        }
        release();
        assertEquals(50, saved(FIRST));
        assertEquals(0, saved(SECOND));
        problems.clear();
    }

    @Test
    void theOwnFileCountsAlsoWhenOnlyItsBackupIsLeft() throws Exception {
        played(FIRST, 50);
        played(SECOND, 7);
        played(SECOND, 1);
        Files.delete(file(PROFILE + ".owner"));
        Files.delete(file(new Game(SECOND).owners.key(PROFILE) + ".json"));
        assertEquals(7, saved(SECOND));
        assertEquals(50, saved(FIRST));
    }

    @Test
    void theSecondAccountHasAFileFromItsFirstMoment() {
        played(FIRST, 50);
        var game = new Game(SECOND);
        game.join(PROFILE);
        for (int tick = 0; tick < TrackerStore.SAVE_DELAY_TICKS; tick++) game.store.tick();
        assertTrue(game.store.saved(game.owners.key(PROFILE)));
    }

    @Test
    void theSecondAccountMayTakeACopy() throws Exception {
        played(FIRST, 50);
        var first = new Game(FIRST);
        first.join(PROFILE);
        assertFalse(first.store.copyOther(true), "its own already");
        var game = played(SECOND, 7);
        assertTrue(game.store.copyOther(true));
        assertTrue(game.store.copyOther(false));
        assertEquals(7, saved(SECOND), "changed their mind");
        assertTrue(game.store.copyOther(true));
        game.add(1).quit();
        assertEquals(50, saved(SECOND));
        played(SECOND, 3);
        assertEquals(53, saved(SECOND), "once");
        assertEquals(50, saved(FIRST));
        String own = game.owners.key(PROFILE);
        assertTrue(Files.readString(file(own + ".before-5.json")).contains("8.0"), "the own numbers are still there");
    }

    @Test
    void aCopyOfADamagedSaveLeavesTheOwnNumbers() throws Exception {
        played(FIRST, 50);
        var game = played(SECOND, 7);
        assertTrue(game.store.copyOther(true));
        Files.writeString(file(PROFILE + ".json"), "damaged");
        Files.deleteIfExists(file(PROFILE + ".json.bak"));
        assertEquals(7, saved(SECOND));
        assertEquals(1, problems.size());
        problems.clear();
    }
}
