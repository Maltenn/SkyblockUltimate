package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MobReaderTest {
    @Test
    void headBoxesUseOnlySizedHeadsInTheLatestRead() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var state = new MobState(reader, new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        var worn = new SeenEntity(1, SeenEntity.HEAD, "texture:a", 1, 64, 0, .25, 1);
        var held = new SeenEntity(2, SeenEntity.HELD_HEAD, "texture:b", 2, 64, 0, .5, 2);
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(worn, held,
                new SeenEntity(3, SeenEntity.HEAD, "texture:c", 3, 64, 0, 0, 0),
                new SeenEntity(4, SeenEntity.MOB, null, 4, 64, 0, .6, 2))));
        assertEquals(Box.around(new Vec3(1, 64, 0), .25, 1), state.headBox(1).orElseThrow());
        assertEquals(Box.around(new Vec3(2, 64, 0), .5, 2), state.headBox(2).orElseThrow());
        for (int id : List.of(3, 4, 5)) assertTrue(state.headBox(id).isEmpty());
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(held)));
        assertTrue(state.headBox(1).isEmpty());
        need.close();
        assertTrue(state.headBox(2).isEmpty());
    }

    @Test
    void bacteNamesWithRiftHeart() {
        for (String name : List.of("B", "Ba", "Bacte")) {
            var mob = reader.read(new Facts.Entities("Me", 0, 64, 0, List.of(
                    tag(1, "﴾ [Lv10] " + name + " 800/1,000\uE010 ﴿", 1, 66, 0)))).getFirst();
            assertEquals(name, mob.name());
            assertEquals(OptionalLong.of(800), mob.health());
            assertEquals(OptionalLong.of(1000), mob.maxHealth());
            assertTrue(mob.boss());
        }
    }

    private final MobReader reader;

    @Test
    void forceNeedsAVisibleBodyUnderTheScore() {
        var seen = new Facts.Entities("Me", 0, 64, 0, List.of(
                tag(1, "-10 pts", 1, 66, 0), tag(2, "20 pts", 5, 66, 0),
                new SeenEntity(3, SeenEntity.MOB, null, 1, 64, 0, .6, 2)));
        var mobs = reader.read(seen);
        assertEquals(1, mobs.size());
        assertEquals(List.of("-10 pts"), mobs.getFirst().lines());
        assertTrue(mobs.getFirst().box().isPresent());
    }

    @Test
    void blockHoldersNeverProvideBodiesAndWatchesOverlap() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var state = new MobState(reader, new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        var id = "minecraft:beacon";
        var first = state.watchBlocks(Set.of(id));
        var second = state.watchBlocks(Set.of(id));
        first.close();
        first.close();
        assertEquals(Set.of(id), state.watchedBlocks());
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                tag(1, "☠ Voidgloom Seraph 15M❤", 1, 66, 0),
                new SeenEntity(3, SeenEntity.CARRIED_BLOCK, id, 3, 64, 0, 1, 2, null, null, 135d, null),
                new SeenEntity(2, SeenEntity.WORN_BLOCK, id, 2, 64, 0, 1, 2),
                new SeenEntity(0, SeenEntity.BLOCK, id, 1, 64, 0, 1, 2),
                new SeenEntity(9, "future", null, 1, 64, 0, 1, 2))));
        assertEquals(List.of(
                new BlockSeen(id, new Vec3(1, 64, 0), BlockSeen.Holder.PLACED, OptionalInt.empty()),
                new BlockSeen(id, new Vec3(2, 64, 0), BlockSeen.Holder.WORN, OptionalInt.of(2)),
                new BlockSeen(id, new Vec3(3, 64, 0), BlockSeen.Holder.CARRIED, OptionalInt.of(3))), state.blocks());
        assertEquals(135, state.holderYaw(3).orElseThrow());
        assertTrue(state.holderYaw(2).isEmpty());
        assertEquals(1, state.nearby().getFirst().id());
        assertTrue(state.nearby().getFirst().box().isEmpty());
        second.close();
        assertTrue(state.watchedBlocks().isEmpty());
        need.close();
    }

    @Test
    void heldAndWornHeadsStaySeparate() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var state = new MobState(reader, new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.HELD_HEAD, "texture:hand", 1, 64, 0, .5, 2, 4L),
                new SeenEntity(2, SeenEntity.HEAD, "texture:worn", 2, 64, 0, .5, 2))));
        assertEquals(List.of("hand"), state.heldHeads().stream().map(h -> h.texture()).toList());
        assertEquals(OptionalLong.of(4), state.heldHeads().getFirst().ageTicks());
        assertEquals(List.of("worn"), state.heads().stream().map(h -> h.texture()).toList());
        need.close();
        assertTrue(state.heldHeads().isEmpty());
    }

    MobReaderTest() {
        PatternCatalog catalog = new PatternCatalog();
        MobReader.register(catalog);
        reader = new MobReader(catalog);
    }

    private static SeenEntity tag(int id, String name, double x, double y, double z) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, name, x, y, z, 0.5, 1.975);
    }

    private static SeenEntity body(int id, double x, double y, double z, double width, double height) {
        return new SeenEntity(id, SeenEntity.MOB, null, x, y, z, width, height);
    }

    private List<Mob> read(SeenEntity... entities) {
        return reader.read(new Facts.Entities("Me", 0, 64, 0, List.of(entities)));
    }

    @Test
    void bracketedBossAndHitShieldAreNotPartOfTheName() {
        var boss = read(tag(1, "﴾ [Lv400] Thunder 29M/35M ﴿", 1, 66, 0)).getFirst();
        assertEquals("Thunder", boss.name());
        assertEquals(OptionalLong.of(29_000_000), boss.health());
        assertTrue(boss.boss());
        var loose = read(new SeenEntity(3, SeenEntity.PLAYER, null, 1, 64, 0, .6, 2),
                tag(4, "﴾ Storm ﴿", 1, 66, 0));
        assertTrue(loose.isEmpty());
        var shield = read(tag(2, "[Lv655] ☠ Voidgloom Seraph IV 94 Hits", 1, 66, 0),
                tag(3, "Me's SLAYER BOSS", 1, 65.5, 0)).getFirst();
        assertTrue(shield.ownedByPlayer());
        assertEquals("Voidgloom Seraph", shield.name());
        assertEquals("[Lv655] ☠ Voidgloom Seraph IV 94 Hits", shield.lines().getFirst());
        assertTrue(shield.boss());
        assertTrue(shield.health().isEmpty());
    }

    /** The stacks as recorded on 2026-12-14 and 2026-12-17: Hypixel's own icons, no skull. */
    @Test
    void liveSlayerTagsAreBossesWithoutASkull() {
        for (String line : List.of("[Lv393] \uE078 Voidgloom Seraph II 12M/12M❤", "[Lv393] \uE078 Voidgloom Seraph II 30 Hits",
                "[Lv377] \uE084 Atoned Horror 4.1M/10M❤", "[Lv396] \uE074 Conjoined Brood 12.4M/20M❤")) {
            var boss = read(body(1, 1, 64, 0, .6, 2.9), tag(2, line, 1, 67.2, 0), tag(3, "03:59", 1, 66.9, 0),
                    tag(4, "Me's SLAYER BOSS", 1, 66.6, 0)).getFirst();
            assertTrue(boss.boss(), line);
            assertTrue(boss.ownedByPlayer(), line);
        }
        // The sidebar and chat name the second stage with its tier; on the tag that is not seen yet.
        assertEquals("Conjoined Brood", read(tag(1, "[Lv396] \uE074 Conjoined Brood V 12.4M/20M❤", 1, 66, 0)).getFirst().name());
        var other = read(tag(1, "[Lv393] \uE078 Voidgloom Seraph II 12M/12M❤", 1, 66, 0),
                tag(2, "Players' SLAYER BOSS", 1, 65.7, 0)).getFirst();
        assertTrue(other.boss());
        assertFalse(other.ownedByPlayer());
        assertTrue(read(tag(1, "[Lv393] \uE078 Voidgloom Seraph II 12M/12M❤", 1, 66, 0)).getFirst().boss());
        var arachne = read(tag(1, "[Lv300] \uE074\uE073 Arachne 20,000/20,000❤", 1, 66, 0), tag(2, "BOSS", 1, 65.7, 0))
                .getFirst();
        assertEquals("Arachne", arachne.name());
        assertTrue(arachne.boss());
        assertTrue(read(tag(1, "BOSS", 1, 66, 0)).isEmpty());
        assertFalse(read(tag(1, "[Lv90] \uE084 Atoned Revenant 2M/2M❤", 1, 66, 0), tag(2, "SLAYER MINIBOSS", 1, 65.7, 0))
                .getFirst().boss());
        assertFalse(read(tag(1, "[Lv90] Zombie 2,000/2,000❤", 1, 66, 0), tag(2, "Spawned by: Me", 1, 65.7, 0))
                .getFirst().boss());
    }

    /** The tag Feesh EntityUtils.kt quotes, and the same with today's icons. */
    @Test
    void jawbusFollowerIsReadByName() {
        for (String text : List.of("[Lv250] ♆✰☮ Jawbus Follower 3M/3M❤",
                "[Lv250] \uE07C\uE07D\uE072 Jawbus Follower 3M/3M\uE010")) {
            var follower = read(tag(1, text, 1, 66, 0)).getFirst();
            assertEquals("Jawbus Follower", follower.name());
            assertEquals(OptionalLong.of(3_000_000), follower.health());
        }
    }

    @Test
    void statusIconsAfterTheHeartDoNotHideTheMob() {
        for (String icons : List.of("", " ✯", " ✯✯Ж", " \uE01A")) {
            var jawbus = read(tag(1, "[Lv600] ♆⚙♣ Lord Jawbus 6.3M/100M❤" + icons, 1, 66, 0)).getFirst();
            assertEquals("Lord Jawbus", jawbus.name());
            assertEquals(OptionalLong.of(6_300_000), jawbus.health());
            assertEquals(OptionalLong.of(100_000_000), jawbus.maxHealth());
            var minos = read(tag(1, "[Lv1250] \uE07E\uE07B\uE077 Empyrean King Minos 100M/100M\uE010" + icons, 1, 66, 0))
                    .getFirst();
            assertEquals("Empyrean King Minos", minos.name());
            assertEquals(OptionalLong.of(100_000_000), minos.health());
            var hits = read(tag(1, "[Lv1250] \uE07E\uE07B\uE077 Empyrean King Minos 75 Hits" + icons, 1, 66, 0)).getFirst();
            assertEquals("Empyrean King Minos", hits.name());
            assertTrue(hits.health().isEmpty());
        }
    }

    @Test
    void possessiveOwnerAlsoExposesTheSharedPlayerCapture() {
        var owner = MobReader.SPAWNED_BY.compiled().matcher("cutelybarks' SLAYER BOSS");
        assertTrue(owner.matches());
        assertEquals("cutelybarks", owner.group("owner"));
        assertEquals(owner.group("owner"), owner.group("player"));
        assertFalse(MobReader.SPAWNED_BY.compiled().matcher("Spawned by: Me's SLAYER BOSS").matches());
    }

    @Test
    void runeAndMixedCaseHealthKeepTheirValues() {
        var zombie = read(tag(1, "[Lv1] Zombie ᛤ 2.1K/3k❤", 1, 66, 0)).getFirst();
        assertEquals("Zombie", zombie.name());
        assertEquals(OptionalLong.of(2100), zombie.health());
        assertEquals(OptionalLong.of(3000), zombie.maxHealth());
        assertFalse(zombie.boss());
    }

    @Test
    void headDoesNotBecomeTheBodyOfALooseTag() {
        var head = new SeenEntity(5, SeenEntity.HEAD, "SOS_FLARE", 0, 64, 0, 1, 2);
        var mob = read(head, tag(6, "[Lv55] Zealot 13,000❤", 0, 66, 0)).getFirst();
        assertEquals(6, mob.id());
        assertTrue(mob.box().isEmpty());
    }

    @Test
    void standReadIsDemandScoped() {
        var kernel = new io.github.maltenn.skyblockultimate.core.Kernel(List.of(),
                (owner, during, error) -> { throw new AssertionError(error); });
        var state = new MobState(reader, kernel.events());
        var read = new Facts.Entities("Me", 2, 64, 0, List.of(tag(1, "Radiant 29s", 1, 65, 0),
                tag(2, " ", 1, 65, 0), new SeenEntity(3, "head", "texture:abc", 1, 64, 0, 1, 2),
                new SeenEntity(4, "head", "SOS_FLARE", 1, 64, 0, 1, 2, "def", 20L)));
        state.accept(read);
        assertTrue(state.player().isEmpty());
        var demand = state.need();
        state.accept(read);
        assertEquals(2, state.player().orElseThrow().x());
        assertEquals(1, state.nameTags().size());
        assertEquals("abc", state.heads().getFirst().texture());
        assertTrue(state.heads().getFirst().item().isEmpty());
        assertEquals("SOS_FLARE", state.heads().getLast().item().orElseThrow());
        assertEquals("def", state.heads().getLast().texture());
        assertEquals(20, state.heads().getLast().ageTicks().orElseThrow());
        state.clear();
        assertTrue(state.heads().isEmpty() && state.player().isEmpty() && state.nameTags().isEmpty());
        state.accept(read);
        demand.close();
        assertTrue(state.heads().isEmpty() && state.player().isEmpty() && state.nameTags().isEmpty());
    }

    @Test
    void aBlackHoleOverAMobKeepsItsOwnerLine() {
        // Recorded on 2026-12-17: the hole pulls mobs right under its line.
        var hole = List.of(body(1, 0, 65, 0, 0.6, 1.95), tag(2, "[Lv65] Golden Ghoul 20,000/20,000❤", 0, 67.1, 0),
                tag(4, "Spawned by: Me", 0, 66.19, 0), tag(5, "Black Hole", 0, 66.69, 0));
        var ghoul = read(hole.toArray(SeenEntity[]::new)).getFirst();
        assertEquals("Golden Ghoul", ghoul.name());
        assertTrue(ghoul.spawnedBy().isEmpty());
        assertFalse(ghoul.ownedByPlayer());
        // A boss under somebody's hole keeps its own line.
        var boss = read(body(1, 0, 64, 0, 0.6, 2.9), tag(2, "☠ Voidgloom Seraph 15M❤", 0, 67.5, 0),
                tag(3, "Spawned by: Me", 0, 66.4, 0), tag(4, "Spawned by: Alex", 0, 66.19, 0),
                tag(5, "Black Hole 179s", 0, 66.69, 0)).getFirst();
        assertTrue(boss.ownedByPlayer());
        assertEquals(List.of("☠ Voidgloom Seraph 15M❤", "Spawned by: Me"), boss.lines());
    }

    @Test
    void anAlphaChiefIsNotTheBossItFightsFor() {
        var chief = read(body(1, 0, 64, 0, .6, .85), tag(2, "☠ Howling Wolf 3M/3M❤", 0, 65.2, 0),
                tag(3, "Me's SLAYER BOSS", 0, 64.9, 0)).getFirst();
        assertEquals("Howling Wolf", chief.name());
        assertFalse(chief.boss());
        assertTrue(chief.ownedByPlayer());
        // The soul inside it: the boss's own line counts, whichever of the two hangs higher.
        for (double y : new double[] {65.8, 65.0}) {
            var soul = read(body(1, 0, 64, 0, .6, .85), tag(2, "☠ Howling Wolf 3M/3M❤", 0, 65.4, 0),
                    tag(4, "☠ Packmaster Soul 41.2M/60M❤", 0, y, 0), tag(3, "Me's SLAYER BOSS", 0, 64.8, 0)).getFirst();
            assertEquals("Packmaster Soul", soul.name());
            assertTrue(soul.boss());
            assertEquals(41_200_000L, soul.health().orElseThrow());
        }
        // The same with Hypixel's own icons instead of the skull, as live slayer tags have them.
        assertFalse(read(body(1, 0, 64, 0, .6, .85), tag(2, "\uE083 Howling Wolf 3M/3M❤", 0, 65.2, 0),
                tag(3, "Me's SLAYER BOSS", 0, 64.9, 0)).getFirst().boss());
        for (double y : new double[] {65.8, 65.0}) {
            var soul = read(body(1, 0, 64, 0, .6, .85), tag(2, "\uE083 Howling Wolf 3M/3M❤", 0, 65.4, 0),
                    tag(4, "[Lv487] \uE083 Packmaster Soul 41.2M/60M❤", 0, y, 0), tag(3, "Me's SLAYER BOSS", 0, 64.8, 0))
                    .getFirst();
            assertEquals("Packmaster Soul", soul.name());
            assertTrue(soul.boss());
        }
    }

    @Test
    void groupsANameTagWithTheBodyUnderIt() {
        List<Mob> mobs = read(
                body(10, 5, 64, 5, 0.6, 1.95),
                tag(11, "[Lv90] Zombie 1,500/2,000❤", 5, 64 + 1.95 + 0.3, 5));
        assertEquals(1, mobs.size());
        Mob zombie = mobs.get(0);
        assertEquals(10, zombie.id());
        assertEquals("Zombie", zombie.name());
        assertEquals(OptionalInt.of(90), zombie.level());
        assertEquals(OptionalLong.of(1500), zombie.health());
        assertEquals(OptionalLong.of(2000), zombie.maxHealth());
        assertFalse(zombie.boss());
        assertTrue(zombie.box().isPresent());
    }

    @Test
    void boardPiecesNeverSupplyBodiesAndResetWithTheScan() {
        var kernel = new io.github.maltenn.skyblockultimate.core.Kernel(List.of(),
                (owner, during, error) -> { throw new AssertionError(error); });
        var state = new MobState(reader, kernel.events());
        var need = state.need();
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.MAP_FRAME, "map:abc", 1, 64, 0, 0, 0),
                new SeenEntity(0, SeenEntity.BUTTON, null, 2, 64, 0, 0, 0),
                tag(3, "Decoration", 1, 65, 0), tag(4, "Decoration", 2, 65, 0))));
        assertTrue(state.nearby().isEmpty());
        assertEquals("map:abc", state.mapFrames().getFirst().picture());
        assertEquals(1, state.mapFrames().getFirst().block().x());
        assertEquals(2, state.buttons().getFirst().x());
        need.close();
        assertTrue(state.mapFrames().isEmpty());
        assertTrue(state.buttons().isEmpty());
    }

    @Test
    void jerryOwners() {
        var green = tag(1, "[Lv1]  Throwpo's Green Jerry 3 Hits", 1, 66, 1);
        var mine = reader.read(new Facts.Entities("Throwpo", 0, 64, 0, List.of(green))).getFirst();
        assertEquals("Throwpo's Green Jerry", mine.name());
        assertEquals("Throwpo", mine.spawnedBy().orElseThrow());
        assertTrue(mine.ownedByPlayer());
        var other = read(green).getFirst();
        assertEquals("Throwpo", other.spawnedBy().orElseThrow());
        assertFalse(other.ownedByPlayer());
        assertTrue(read(green, tag(2, "Spawned by: Me", 1, 65, 1)).getFirst().ownedByPlayer());
        var gold = tag(2, "[Lv1]  aThunderblade73's Golden Jerrya 7 Hits", 1, 66, 1);
        assertTrue(reader.read(new Facts.Entities("Thunderblade73", 0, 64, 0, List.of(gold)))
                .getFirst().ownedByPlayer());
        assertTrue(read(tag(3, "[Lv90] Zombie 2,000/2,000❤", 1, 66, 1)).getFirst().spawnedBy().isEmpty());
        for (String reject : List.of("Jerry", "Green Jerry", "Throwpo's Jerry", "Throwpo's Red Jerry",
                "Throwpo's Green Jerry Box", "Ernor's SLAYER BOSS")) {
            assertFalse(MobReader.JERRY_OWNER.compiled().matcher(reject).matches());
        }
    }

    @Test
    void findsYourOwnSlayerBoss() {
        List<Mob> mobs = read(
                body(20, 10, 64, 10, 0.6, 2.9),
                tag(21, "☠ Voidgloom Seraph 15M❤", 10, 67.4, 10),
                tag(22, "03:59", 10, 67.1, 10),
                tag(23, "Spawned by: Me", 10, 66.8, 10),
                body(30, 20, 64, 20, 0.6, 2.9),
                tag(31, "☠ Voidgloom Seraph 2.5M❤", 20, 67.4, 20),
                tag(32, "Spawned by: Someone", 20, 66.8, 20));
        assertEquals(2, mobs.size());
        Mob mine = mobs.get(0);
        assertTrue(mine.boss());
        assertTrue(mine.ownedByPlayer());
        assertEquals("Voidgloom Seraph", mine.name());
        assertEquals(OptionalLong.of(15_000_000), mine.health());
        assertEquals(List.of("☠ Voidgloom Seraph 15M❤", "03:59", "Spawned by: Me"), mine.lines());
        assertFalse(mobs.get(1).ownedByPlayer());
    }

    @Test
    void aBossKeepsItsOwnerWhenTheLineIsMissed() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var state = new MobState(reader, new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        var boss = body(20, 10, 64, 10, 0.6, 2.9);
        var hurt = tag(21, "[Lv377] Atoned Horror 8M/10M❤", 10, 67.4, 10);
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(boss,
                tag(21, "[Lv377] Atoned Horror 9M/10M❤", 10, 67.4, 10), tag(23, "Me's SLAYER BOSS", 10, 66.8, 10))));
        for (int i = 0; i < 2; i++) {
            state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(boss, hurt)));
            Mob later = state.nearby().getFirst();
            assertTrue(later.ownedByPlayer() && later.boss());
            assertEquals(OptionalLong.of(8_000_000), later.health());
        }
        // Gone for a read: whoever has the id next is unknown.
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(boss, hurt)));
        assertFalse(state.nearby().getFirst().ownedByPlayer());
        need.close();
    }

    /** The line of a Black Hole over Arachne, read once without its timer, does not make her the player's boss for good. */
    @Test
    void onlySlayerBossesKeepAnOwner() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var state = new MobState(reader, new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        var body = body(20, 10, 64, 10, 1.4, 0.9);
        var line = tag(23, "Spawned by: Me", 10, 65.2, 10);
        for (List<SeenEntity> arachne : List.of(
                List.of(body, tag(21, "[Lv300] \uE07A Arachne 18,000/20,000❤", 10, 65.8, 10), tag(22, "BOSS", 10, 65.5, 10)),
                List.of(body, tag(21, "﴾ [Lv300] Arachne 18,000/20,000 ﴿", 10, 65.8, 10)))) {
            var both = new java.util.ArrayList<>(arachne);
            both.add(line);
            state.accept(new Facts.Entities("Me", 0, 64, 0, both));
            state.accept(new Facts.Entities("Me", 0, 64, 0, arachne));
            Mob later = state.nearby().getFirst();
            assertTrue(later.boss());
            assertTrue(later.spawnedBy().isEmpty());
        }
        need.close();
    }

    @Test
    void aPlayerInsideABossDoesNotTakeItsOwnerLine() {
        var boss = body(30, 20, 64, 20, 0.6, 2.9);
        var name = tag(31, "[Lv393] \uE078 Voidgloom Seraph II 12M/12M❤", 20, 67.4, 20);
        List<Mob> mobs = read(boss, name, body(32, 20.7, 64, 20, 0.6, 1.8), tag(33, "Me's SLAYER BOSS", 20.75, 66.8, 20));
        assertEquals(1, mobs.size());
        assertTrue(mobs.getFirst().ownedByPlayer());
        assertEquals(List.of(name.name()), mobs.getFirst().lines());
        // The line of an orb names whoever placed the orb.
        assertTrue(read(boss, name, tag(42, "Overflux 32s", 20.8, 66.5, 20), tag(43, "Spawned by: Me", 20.8, 66, 20))
                .getFirst().spawnedBy().isEmpty());
    }

    @Test
    void aNamedTagWithNoBodyStillCountsWithoutABox() {
        List<Mob> mobs = read(tag(40, "[Lv5] Yeti 1.5M/2M❤", 3, 70, 3), tag(41, "Some hologram", 30, 70, 30));
        assertEquals(1, mobs.size());
        assertEquals("Yeti", mobs.get(0).name());
        assertTrue(mobs.get(0).box().isEmpty());
        assertEquals(OptionalLong.of(1_500_000), mobs.get(0).health());
    }

    @Test
    void bodiesWithoutATagAreNotMobs() {
        assertEquals(List.of(), read(body(50, 1, 64, 1, 0.6, 1.8)));
    }

    @Test
    void nearestFirst() {
        List<Mob> mobs = read(
                body(1, 30, 64, 0, 0.6, 1.95), tag(2, "[Lv1] Far 10❤", 30, 66.2, 0),
                body(3, 3, 64, 0, 0.6, 1.95), tag(4, "[Lv1] Near 10❤", 3, 66.2, 0));
        assertEquals(List.of("Near", "Far"), mobs.stream().map(Mob::name).toList());
    }

    @Test
    void readsShortNumbers() {
        assertEquals(OptionalLong.of(2_000), MobReader.number("2,000"));
        assertEquals(OptionalLong.of(1_500), MobReader.number("1.5k"));
        assertEquals(OptionalLong.of(2_000_000_000), MobReader.number("2B"));
        assertEquals(OptionalLong.empty(), MobReader.number(null));
    }

    /** What is kept of the last read never shows: a new reader sees the same mobs. */
    @Test
    void keepingTheLastReadChangesNothing() {
        String[] texts = {"[Lv15] Zombie 100/100❤", "[Lv15] Zombie 40/100❤", "☠ Voidgloom Seraph 15M❤", "Spawned by: Me",
                "Spawned by: Other", "﴾ Storm ﴿", "-10 pts", "Throwpo's Green Jerry", "Keeper of Gold", " ", "just text",
                "[Lv1] Yeti 1.5M/2M❤ "};
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var kept = new MobReader(catalog);
        var random = new java.util.Random(11);
        List<SeenEntity> rows = new java.util.ArrayList<>();
        for (int step = 0; step < 4_000; step++) {
            for (int change = random.nextInt(4); change > 0; change--) {
                int slot = random.nextInt(24);
                rows.removeIf(e -> e.id() == slot);
                if (random.nextInt(4) > 0) {
                    double x = slot % 6 * 2 + random.nextInt(2) * .1;
                    boolean body = slot < 8;
                    rows.add(random.nextInt(rows.size() + 1), body
                            ? new SeenEntity(slot, random.nextInt(5) == 0 ? SeenEntity.PLAYER : SeenEntity.MOB, null, x, 64, 0,
                                    .6 + random.nextInt(2), 2)
                            : tag(slot, texts[random.nextInt(texts.length)], x, 65.8 + random.nextInt(4) * .3, 0));
                }
            }
            var seen = new Facts.Entities(step / 500 % 2 == 0 ? "Me" : "Other", 3, 64, step % 3, List.copyOf(rows));
            assertEquals(new MobReader(catalog).read(seen), kept.read(seen), "step " + step);
        }
        var same = new Facts.Entities("Me", 3, 64, 0, List.copyOf(rows));
        var before = kept.read(same);
        var after = kept.read(same);
        for (int i = 0; i < before.size(); i++) {
            org.junit.jupiter.api.Assertions.assertSame(before.get(i), after.get(i));
        }
    }
}
