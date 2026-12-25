package io.github.maltenn.skyblockultimate.core.terrain;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class TerrainBookTest {
    private static final long NOW = TerrainBook.MAX_AGE * 3;

    private static byte[] ground(int block) {
        byte[] sample = new byte[64];
        Arrays.fill(sample, 0, 32, (byte) block);
        return sample;
    }

    private static TerrainBook.Chunk chunk(int x, int z, long seen, int block) {
        return new TerrainBook.Chunk(x, z, seen, ground(block), new byte[] {(byte) x, (byte) z, (byte) block});
    }

    private static byte[] bytes(TerrainBook book) throws IOException {
        var out = new ByteArrayOutputStream();
        book.write(out, "header");
        return out.toByteArray();
    }

    private static TerrainBook later(TerrainBook book, long visit) throws IOException {
        var next = new TerrainBook(visit);
        assertTrue(next.read(new ByteArrayInputStream(bytes(book)), "header"));
        return next;
    }

    @Test
    void comesBackAsItWasLeft() throws IOException {
        var book = new TerrainBook(NOW);
        book.put(chunk(-3, 70000, NOW, 1));
        book.put(chunk(5, -1, NOW, 2));
        assertTrue(book.dirty());
        var next = later(book, NOW + 1000);
        assertFalse(book.dirty());
        assertFalse(next.dirty());
        assertEquals(2, next.size());
        assertArrayEquals(chunk(-3, 70000, NOW, 1).data(), next.get(-3, 70000).data());
        assertNull(next.get(70000, -3));
    }

    @Test
    void sameGroundNeedsNoNewFileButDoesNotGrowOld() throws IOException {
        long day = 24L * 60 * 60 * 1000;
        var book = new TerrainBook(NOW);
        var first = book.put(chunk(0, 0, NOW, 1));
        bytes(book);
        assertSame(first.data(), book.put(chunk(0, 0, NOW + 1000, 1)).data());
        assertEquals(NOW + 1000, book.get(0, 0).seen());
        assertFalse(book.dirty());
        var next = later(book, NOW + day / 2);
        next.put(chunk(0, 0, NOW + day / 2, 1));
        assertFalse(next.dirty());
        next.put(chunk(0, 0, NOW + 2 * day, 1));
        assertTrue(next.dirty());
        bytes(next);
        next.put(chunk(0, 0, NOW + 2 * day, 2));
        assertTrue(next.dirty());
    }

    @Test
    void whatIsSeenNowBeatsTheFile() throws IOException {
        var book = new TerrainBook(NOW);
        book.put(chunk(0, 0, NOW, 1));
        var next = new TerrainBook(NOW + 1000);
        next.put(chunk(0, 0, NOW + 1500, 9));
        next.read(new ByteArrayInputStream(bytes(book)), "header");
        assertEquals(NOW + 1500, next.get(0, 0).seen());
    }

    @Test
    void refusesOtherBlocksAndDamage() throws IOException {
        var book = new TerrainBook(NOW);
        for (int i = 0; i < 20; i++) book.put(chunk(i, i, NOW, 1));
        byte[] file = bytes(book);
        var next = new TerrainBook(NOW + 1);
        assertFalse(next.read(new ByteArrayInputStream(file), "other"));
        for (int at : new int[] {40, file.length / 2, file.length - 9}) {
            byte[] damaged = file.clone();
            damaged[at] ^= 0x15;
            assertThrows(IOException.class, () -> next.read(new ByteArrayInputStream(damaged), "header"), "byte " + at);
        }
        byte[] half = Arrays.copyOf(file, file.length / 2);
        assertThrows(IOException.class, () -> next.read(new ByteArrayInputStream(half), "header"));
        assertEquals(0, next.size());
    }

    @Test
    void oldAndFutureChunksStayOut() throws IOException {
        var book = new TerrainBook(NOW);
        book.put(chunk(0, 0, NOW - TerrainBook.MAX_AGE - 1, 1));
        book.put(chunk(1, 0, NOW - 1000, 1));
        book.put(chunk(2, 0, NOW + 9000, 1));
        var next = later(book, NOW);
        assertEquals(1, next.size());
        assertNotNull(next.get(1, 0));
    }

    @Test
    void aNewMapDropsTheOldOne() throws IOException {
        var book = new TerrainBook(NOW);
        for (int i = 0; i < 40; i++) book.put(chunk(i, 0, NOW, 1));
        var next = later(book, NOW + 1000);
        next.put(chunk(100, 0, NOW + 2000, 7));
        int looked = 0;
        while (!next.arrived(looked, 0, ground(7))) looked++;
        assertEquals(11, looked, "decided after twelve chunks");
        assertEquals(1, next.size());
        assertNotNull(next.get(100, 0));
        assertTrue(next.dirty());
    }

    @Test
    void aFewChangedBuildingsDoNot() throws IOException {
        var book = new TerrainBook(NOW);
        for (int i = 0; i < 40; i++) book.put(chunk(i, 0, NOW, 1));
        var next = later(book, NOW + 1000);
        for (int i = 0; i < 40; i++) assertFalse(next.arrived(i, 0, ground(i % 3 == 0 ? 7 : 1)));
        assertEquals(40, next.size());
    }

    @Test
    void emptySkyAndThisVisitProveNothing() throws IOException {
        var book = new TerrainBook(NOW);
        for (int i = 0; i < 40; i++) {
            book.put(new TerrainBook.Chunk(i, 0, NOW, new byte[64], new byte[1]));
            book.put(chunk(i, 1, NOW, 1));
        }
        for (int i = 0; i < 40; i++) assertFalse(book.arrived(i, 1, ground(7)), "seen in this visit");
        var next = later(book, NOW + 1000);
        for (int i = 0; i < 40; i++) assertFalse(next.arrived(i, 0, new byte[64]));
        assertEquals(80, next.size());
    }

    @Test
    void theOldestGoesFirst() {
        var book = new TerrainBook(0);
        for (int i = 0; i <= TerrainBook.MOST; i++) book.put(chunk(i, 0, 1000 - i % 3 + (i == 17 ? -100 : 0), 1));
        assertEquals(TerrainBook.MOST, book.size());
        assertNull(book.get(17, 0));
    }

    @Test
    void aFullFilePlusThisVisitCanBeReadAgain() throws IOException {
        var book = new TerrainBook(NOW);
        for (int i = 0; i < TerrainBook.MOST; i++) book.put(chunk(i, 0, NOW - 1 - i % 5, 1));
        var next = new TerrainBook(NOW + 1000);
        for (int i = 0; i < 50; i++) next.put(chunk(i, 9, NOW + 2000, 1));
        next.read(new ByteArrayInputStream(bytes(book)), "header");
        assertEquals(TerrainBook.MOST, next.size());
        assertNotNull(next.get(49, 9), "the newest stay");
        assertEquals(TerrainBook.MOST, later(next, NOW + 5000).size());
    }

    @Test
    void nearestFirst() {
        var book = new TerrainBook(0);
        for (int x : new int[] {9, -2, 4, 0}) book.put(chunk(x, 0, 1, 1));
        assertEquals(java.util.List.of(0, -2, 4), book.around(0, 0, 5, (x, z) -> true).stream().map(TerrainBook.Chunk::x).toList());
    }
}
