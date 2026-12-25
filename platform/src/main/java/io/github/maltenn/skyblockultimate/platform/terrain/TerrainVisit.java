package io.github.maltenn.skyblockultimate.platform.terrain;

import io.github.maltenn.skyblockultimate.api.render.FarTerrain.Request;
import io.github.maltenn.skyblockultimate.core.terrain.TerrainBook;
import io.github.maltenn.skyblockultimate.core.terrain.TerrainPlace;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook.Tinted;
import io.github.maltenn.skyblockultimate.platform.terrain.FarTerrainHook.Window;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One world, from joining to leaving it: which remembered chunks are in view, and what is added to the
 * island's book. Client thread, except for the tasks handed to the writer thread, which runs them in
 * order: saving one visit always ends before the next one reads.
 */
final class TerrainVisit {
    /** A chunk read from the book. {@code from} tells whether the book still holds it. */
    private record Ready(TerrainBook.Chunk from, FarColumn column) {}

    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final int SAVE_TICKS = 20 * 60 * 5;
    private static final int RESCAN_TICKS = 40;
    private static final int REST_TICKS = 20;
    private static final long SHOW_NANOS = 1_000_000;

    private final ClientLevel level;
    private final Path folder;
    private final ExecutorService worker;
    private final FarColumns columns;
    private final long began = System.currentTimeMillis();
    private final LongOpenHashSet touched = new LongOpenHashSet();
    /** Shown chunks that come from an earlier visit. */
    private final LongOpenHashSet old = new LongOpenHashSet();
    private final LongOpenHashSet loading = new LongOpenHashSet();
    private final ConcurrentLinkedQueue<Ready> ready = new ConcurrentLinkedQueue<>();
    private volatile TerrainBook book = new TerrainBook(began);
    private volatile boolean opened;
    private volatile boolean ended;
    private volatile int wantedX, wantedZ, wantedRadius;
    /** Only on the writer thread. */
    private String header;
    private TerrainPlace place;
    private Facts.Location location;
    private boolean alpha;
    private boolean store;
    private boolean opening;
    private boolean compared;
    private boolean settle;
    private boolean foreign;
    private long scanned = -1;
    private int radius = 8;
    private int ticks;

    TerrainVisit(ClientLevel level, Path folder, ExecutorService worker) {
        this.level = level;
        this.folder = folder;
        this.worker = worker;
        columns = new FarColumns(level.getMinSectionY() - 1);
    }

    ClientLevel level() { return level; }

    FarColumns columns() { return columns; }

    int known() { return book.size(); }

    boolean foreign() { return foreign; }

    /** Nobody said where this is for a while: not a Hypixel world. */
    boolean lost() { return place == null && ticks > 200; }

    boolean unplaced() { return place == null; }

    /** False when the player is somewhere else than this visit was made for. */
    boolean at(Facts.Location now, boolean onAlpha) {
        if (now != null && now == location && onAlpha == alpha) return true;
        return place == null || now != null && onAlpha == alpha && now.serverName().equals(location.serverName())
                && TerrainPlace.of(String.valueOf(now.mode()), onAlpha).equals(java.util.Optional.of(place));
    }

    /** The sidebar says "Alpha" only after the server said which island this is: then the ground is not this place's. */
    void misplaced(Facts.Location now, boolean onAlpha) {
        if (store && onAlpha && !alpha && now != null && now.serverName().equals(location.serverName())) store = false;
    }

    void place(TerrainPlace at, Facts.Location now, boolean onAlpha) {
        place = at;
        location = now;
        alpha = onAlpha;
    }

    private static Path file(Path folder, TerrainPlace place) {
        return folder.resolve(place.id() + ".bin");
    }

    /** On the writer thread. */
    private void open(TerrainBook into, TerrainPlace at) {
        if (header == null) header = TerrainCodec.header(level);
        Path file = file(folder, at);
        if (Files.exists(file)) {
            try (var in = Files.newInputStream(file)) {
                if (!into.read(in, header) && !old(into, file)) {
                    LOG.info("Remembered ground of {} is from another version and starts anew", at.id());
                }
            } catch (IOException | RuntimeException e) {
                LOG.warn("Remembered ground of {} cannot be read and starts anew: {}", at.id(), e.toString());
            }
        }
        opened = true;
    }

    private boolean old(TerrainBook into, Path file) throws IOException {
        try (var in = Files.newInputStream(file)) {
            return TerrainCodec.readOld(into, in, header, began, level.palettedContainerFactory(), level.getSectionsCount());
        }
    }

    /** On the writer thread. */
    private static void save(TerrainBook book, Path folder, TerrainPlace at, String header) {
        if (!book.dirty() || header == null) return;
        Path file = file(folder, at);
        Path part = folder.resolve(at.id() + ".tmp");
        try {
            Files.createDirectories(folder);
            try (var out = Files.newOutputStream(part)) {
                book.write(out, header);
            }
            try {
                Files.move(part, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOG.warn("Remembered ground of {} was not saved: {}", at.id(), e.toString());
        }
    }

    static void deleteAll(Path folder) {
        if (!Files.isDirectory(folder)) return;
        try (var files = Files.newDirectoryStream(folder, "*.{bin,tmp}")) {
            for (var file : files) Files.deleteIfExists(file);
        } catch (IOException e) {
            LOG.warn("Remembered ground was not deleted: {}", e.toString());
        }
    }

    void tick(ChunkPos player, Request request) {
        ticks++;
        FarColumn.tick();
        radius = request.distance();
        store = request.store() && place != null && place.fixed();
        wantedX = player.x();
        wantedZ = player.z();
        wantedRadius = radius + 1;
        if (store && !opening) {
            opening = true;
            var into = book;
            var at = place;
            worker.execute(() -> open(into, at));
        }
        if (opened && !compared) {
            compared = true;
            scanned = -1;
            for (var chunk : loaded()) compare(chunk);
        }
        long spot = ChunkPos.pack(wantedX, wantedZ) * 31 + wantedRadius;
        if (spot != scanned || ticks % RESCAN_TICKS == 0) {
            scanned = spot;
            hideFar();
            look();
        }
        show();
        if (ticks % REST_TICKS == 0) for (var column : columns.all()) column.rest();
        if (store && ticks % SAVE_TICKS == 0) {
            var saving = book;
            var at = place;
            worker.execute(() -> save(saving, folder, at, header));
        }
    }

    /** Asks for remembered chunks near the player that are neither loaded nor in view, nearest first. */
    private void look() {
        var wanted = book.around(wantedX, wantedZ, wantedRadius, (x, z) -> !columns.has(x, z) && !loading.contains(ChunkPos.pack(x, z)));
        wanted.removeIf(chunk -> shown(chunk.x(), chunk.z()));
        if (wanted.isEmpty()) return;
        for (var chunk : wanted) loading.add(ChunkPos.pack(chunk.x(), chunk.z()));
        // The game itself waits for what it builds (ready), Sodium takes it all as it comes.
        boolean all = SodiumTerrain.active();
        worker.execute(() -> {
            for (var chunk : wanted) {
                FarColumn column = null;
                boolean near = !ended && Math.abs(chunk.x() - wantedX) <= wantedRadius && Math.abs(chunk.z() - wantedZ) <= wantedRadius;
                if (near && TerrainCodec.sound(chunk.data(), level.getSectionsCount() + 2)) {
                    column = new FarColumn(level, chunk.x(), chunk.z(), chunk.data());
                    if (all) column.unpackSeen();
                }
                ready.add(new Ready(chunk, column));
            }
        });
    }

    private void show() {
        long until = System.nanoTime() + SHOW_NANOS;
        Ready next;
        while ((next = ready.poll()) != null) {
            int x = next.from.x(), z = next.from.z();
            long key = ChunkPos.pack(x, z);
            loading.remove(key);
            if (next.column == null || !near(x, z) || columns.at(x, z) != null || shown(x, z)
                    || book.get(x, z) != next.from) continue;
            next.column.fresh();
            columns.put(next.column);
            if (next.from.seen() < began) old.add(key);
            touched.add(key);
            ((Tinted) level).sbu$freshTint(x, z);
            level.setSectionRangeDirty(x, level.getMinSectionY(), z, x, level.getMaxSectionY(), z);
            if (System.nanoTime() > until) return;
        }
    }

    /**
     * Whether the game can build this section without the client thread unpacking ground for it. The
     * writer thread is asked to, and the game asks again in the next frame.
     */
    boolean ready(long section) {
        boolean all = true;
        int index = columns.index(SectionPos.y(section));
        for (int x = SectionPos.x(section) - 1; x <= SectionPos.x(section) + 1; x++) {
            for (int z = SectionPos.z(section) - 1; z <= SectionPos.z(section) + 1; z++) {
                var column = columns.at(x, z);
                if (column != null) all &= column.ready(index, worker);
            }
        }
        return all;
    }

    private boolean near(int x, int z) {
        return Math.abs(x - wantedX) <= radius + 1 && Math.abs(z - wantedZ) <= radius + 1;
    }

    private void hideFar() {
        List<FarColumn> far = null;
        for (var column : columns.all()) {
            // One chunk of slack, so walking along a border does not load and drop the same ones.
            if (Math.abs(column.x() - wantedX) <= radius + 2 && Math.abs(column.z() - wantedZ) <= radius + 2) continue;
            if (far == null) far = new ArrayList<>();
            far.add(column);
        }
        if (far != null) for (var column : far) hide(column.x(), column.z());
    }

    private void hide(int x, int z) {
        long key = ChunkPos.pack(x, z);
        if (columns.remove(x, z)) touched.add(key);
        old.remove(key);
    }

    private void hideAll() {
        if (columns.size() == 0) return;
        for (var column : List.copyOf(columns.all())) hide(column.x(), column.z());
        redraw();
    }

    /** The renderer keeps what it built for a chunk that is gone, so ground removed in sight needs this. Rare. */
    private static void redraw() {
        Minecraft.getInstance().levelExtractor.allChanged();
    }

    /** The chunk the server keeps loaded here, or null. */
    private LevelChunk real(int x, int z) {
        var chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
        if (chunk == null) return null;
        if (chunk.getClass() != LevelChunk.class) foreign = true;
        return chunk;
    }

    /**
     * The server shows this chunk itself. A chunk that left the game's window and came back into it is
     * still in the store without its light, dropped by the server: that one needs its stand-in.
     */
    private boolean shown(int x, int z) {
        return real(x, z) != null && bright(x, z);
    }

    private List<LevelChunk> loaded() {
        return loaded((x, z) -> true);
    }

    private List<LevelChunk> loaded(TerrainBook.Spot wanted) {
        var window = (Window) level.getChunkSource();
        List<LevelChunk> chunks = new ArrayList<>();
        int reach = window.sbu$radius();
        for (int z = window.sbu$centerZ() - reach; z <= window.sbu$centerZ() + reach; z++) {
            for (int x = window.sbu$centerX() - reach; x <= window.sbu$centerX() + reach; x++) {
                var chunk = wanted.test(x, z) ? real(x, z) : null;
                if (chunk != null) chunks.add(chunk);
            }
        }
        return chunks;
    }

    void arrived(LevelChunk chunk) {
        if (compared) compare(chunk);
    }

    private void compare(LevelChunk chunk) {
        var pos = chunk.getPos();
        if (!book.arrived(pos.x(), pos.z(), TerrainCodec.sample(chunk.getSections()))) return;
        LOG.info("The map of {} has changed: ground from earlier visits is forgotten", place.id());
        if (old.isEmpty()) return;
        for (long key : old.toLongArray()) hide(ChunkPos.getX(key), ChunkPos.getZ(key));
        redraw();
    }

    /** The real light is in place, so the remembered column has done its part. */
    void lit(int x, int z) {
        if (columns.at(x, z) == null || real(x, z) == null) return;
        columns.remove(x, z);
        old.remove(ChunkPos.pack(x, z));
    }

    void dropped(int x, int z) {
        if (columns.at(x, z) != null) touched.add(ChunkPos.pack(x, z));
    }

    private boolean bright(int x, int z) {
        return level.getLightEngine().lightOnInColumn(SectionPos.getZeroNode(x, z));
    }

    /** @param reachable the chunk may still come back into the window and change, so its blocks are copied */
    void unloading(LevelChunk chunk, boolean reachable) {
        var pos = chunk.getPos();
        int x = pos.x(), z = pos.z();
        if (chunk.getClass() != LevelChunk.class) return;
        // Dropped before its light came in, or long after it left the window: keep what we have.
        if (!bright(x, z)) {
            if (columns.at(x, z) != null) touched.add(pos.pack());
            return;
        }
        var column = column(chunk, reachable);
        if (near(x, z)) {
            columns.put(column);
            old.remove(pos.pack());
            touched.add(pos.pack());
        } else {
            hide(x, z);
        }
        var into = book;
        long seen = Math.max(System.currentTimeMillis(), began);
        worker.execute(() -> keep(into, column, seen));
    }

    private FarColumn column(LevelChunk chunk, boolean copy) {
        var pos = chunk.getPos();
        var sections = chunk.getSections();
        var engine = level.getLightEngine();
        int bottom = level.getMinSectionY() - 1;
        int count = sections.length + 2;
        var block = TerrainCodec.light(engine, LightLayer.BLOCK, pos.x(), pos.z(), bottom, count);
        var sky = level.dimensionType().hasSkyLight() ? TerrainCodec.light(engine, LightLayer.SKY, pos.x(), pos.z(), bottom, count) : null;
        var slots = new FarColumn.Slot[count];
        for (int i = 0; i < count; i++) {
            var section = i == 0 || i == count - 1 ? null : copy ? sections[i - 1].copy() : sections[i - 1];
            slots[i] = new FarColumn.Slot(section != null && !section.hasOnlyAir(), section == null ? null : section.getStates(),
                    section == null ? null : section.getBiomes(), block[i], sky == null ? null : sky[i]);
        }
        return new FarColumn(level, pos.x(), pos.z(), slots);
    }

    /** On the writer thread. */
    private static void keep(TerrainBook into, FarColumn column, long seen) {
        try {
            byte[] packed = TerrainCodec.pack(column);
            boolean ground = false;
            for (int i = 1; i < column.slots() - 1; i++) ground |= column.solid(i);
            column.packed(!ground ? packed
                    : into.put(new TerrainBook.Chunk(column.x(), column.z(), seen, TerrainCodec.sample(column), packed)).data());
        } catch (RuntimeException e) {
            LOG.debug("A chunk could not be remembered", e);
        }
    }

    void window(int x, int z, int reach) {
        for (var chunk : loaded((atX, atZ) -> Math.abs(atX - x) > reach || Math.abs(atZ - z) > reach)) unloading(chunk, true);
        settle = true;
    }

    void frame() {
        if (settle) {
            settle = false;
            // A chunk that left the window and came back with its light still on needs no stand-in.
            for (var chunk : loaded((x, z) -> columns.has(x, z))) {
                var pos = chunk.getPos();
                if (bright(pos.x(), pos.z())) lit(pos.x(), pos.z());
            }
        }
        if (touched.isEmpty()) return;
        var chunks = level.getChunkSource();
        for (long key : touched) {
            int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
            var column = columns.at(x, z);
            if (column == null ? real(x, z) != null : shown(x, z)) continue;
            if (column == null) {
                chunks.addedLoadedChunks().remove(key);
                chunks.removedLoadedChunks().add(key);
            } else {
                chunks.removedLoadedChunks().remove(key);
                chunks.addedLoadedChunks().add(key);
            }
            for (int i = 0; i < level.getSectionsCount(); i++) {
                long node = SectionPos.asLong(x, level.getSectionYFromSectionIndex(i), z);
                boolean empty = column == null || !column.solid(i + 1);
                (empty ? chunks.removedEmptySections() : chunks.addedEmptySections()).remove(node);
                (empty ? chunks.addedEmptySections() : chunks.removedEmptySections()).add(node);
            }
            SodiumTerrain.changed(level, x, z, column != null);
        }
        touched.clear();
    }

    /** Forgets this place; what is loaded now is remembered again when it leaves. */
    void forget() {
        hideAll();
        book = new TerrainBook(began);
    }

    /** @param stays the world is still shown, so its remembered part must leave the view */
    void end(boolean stays) {
        ended = true;
        if (stays) {
            hideAll();
            frame();
        }
        if (!store) return;
        var last = book;
        var at = place;
        var here = stays ? loaded().stream().filter(c -> bright(c.getPos().x(), c.getPos().z())).map(c -> column(c, true)).toList()
                : List.<FarColumn>of();
        long seen = Math.max(System.currentTimeMillis(), began);
        worker.execute(() -> {
            for (var column : here) keep(last, column, seen);
            if (!stays) {
                // The world is gone from the game, so nothing changes it any more.
                for (var chunk : loaded()) {
                    if (bright(chunk.getPos().x(), chunk.getPos().z())) keep(last, column(chunk, false), seen);
                }
            }
            save(last, folder, at, header);
        });
    }
}
