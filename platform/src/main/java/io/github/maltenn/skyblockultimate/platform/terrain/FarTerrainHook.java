package io.github.maltenn.skyblockultimate.platform.terrain;

import io.github.maltenn.skyblockultimate.api.render.FarTerrain.Request;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain.State;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain.Status;
import io.github.maltenn.skyblockultimate.core.render.FarTerrainRegistry;
import io.github.maltenn.skyblockultimate.core.terrain.TerrainPlace;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.lighting.LightEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Far terrain ({@code performance.far_terrain}): what the mixins call, and which visit is running.
 *
 * <p>The idea of keeping chunks in view after the server drops them is Bobby's (by johni0702,
 * LGPL-3.0-or-later, https://github.com/Johni0702/bobby). This is our own code and works differently:
 * remembered ground is handed to the renderer only, never through the game's chunk store, so
 * collision, block reads, our features and other mods go on seeing it as not loaded.
 */
public final class FarTerrainHook {
    /** On every class the drawing needs, so a hook that no longer fits switches the feature off as a whole. */
    public interface Applied {}

    /** On each layer of the light engine. */
    public interface Lit {
        void sbu$remembered(FarColumns columns);
    }

    /** On the tint caches of the client's world. */
    public interface Tinted {
        void sbu$freshTint(int chunkX, int chunkZ);
    }

    /** On the game's chunk store: the window of chunks it can hold. */
    public interface Window {
        int sbu$centerX();

        int sbu$centerZ();

        int sbu$radius();
    }

    /** What chunk workers read. */
    private record View(ClientLevel level, FarColumns columns) {}

    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    private static final List<Class<?>> TARGETS = List.of(ClientLevel.class, ClientChunkCache.class,
            ClientPacketListener.class, LevelExtractor.class, RenderRegionCache.class, SectionUpdateTracker.class,
            LightEngine.class, Options.class);
    /** Mods that keep far chunks themselves. Any other is noticed by the chunks it hands out. */
    private static final List<String> SAME = List.of("bobby");

    private static FarTerrainRegistry registry;
    private static Supplier<Optional<Facts.Location>> location;
    private static BooleanSupplier alpha;
    private static BooleanSupplier onSkyblock;
    private static Path folder;
    private static ExecutorService worker;

    private static volatile View view;
    private static volatile int distance;
    private static State blocked;
    private static boolean checked;
    private static ClientLevel level;
    private static boolean nowhere;
    private static Facts.Location before;
    private static Facts.Location stale;
    private static TerrainVisit visit;

    private FarTerrainHook() {}

    public static void install(FarTerrainRegistry terrain, Supplier<Optional<Facts.Location>> where, BooleanSupplier onAlpha,
                               BooleanSupplier skyblock, Path saves) {
        registry = terrain;
        location = where;
        alpha = onAlpha;
        onSkyblock = skyblock;
        folder = saves;
        worker = Executors.newSingleThreadExecutor(task -> {
            var thread = new Thread(task, "Skyblock Ultimate terrain");
            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY - 1);
            return thread;
        });
        terrain.onForget(() -> {
            if (visit != null) visit.forget();
            worker.execute(() -> TerrainVisit.deleteAll(folder));
        });
    }

    /** End of each client tick. */
    public static void tick(Minecraft client) {
        if (registry == null) return;
        var now = location.get().orElse(null);
        if (client.level != level) {
            end();
            level = client.level;
            // Until the server says where this world is, the last known place belongs to the previous one.
            stale = before;
            nowhere = false;
        }
        before = now;
        try {
            var request = registry.current().orElse(null);
            if (request == null && visit == null) {
                // Off, as for most players: nothing but knowing where the last world was.
                distance = 0;
                return;
            }
            if (request != null && !checked) check();
            boolean known = now != null && now != stale;
            if (request == null || blocked != null || level == null || client.player == null || known && !onSkyblock.getAsBoolean()) {
                end();
                if (request == null || blocked != null || known) distance = 0;
                registry.report(new Status(blocked != null ? blocked : State.NOT_HERE, 0, 0));
                return;
            }
            follow(client, request, known ? now : null);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    private static void follow(Minecraft client, Request request, Facts.Location now) {
        if (visit != null && !visit.at(now, alpha.getAsBoolean())) {
            visit.misplaced(now, alpha.getAsBoolean());
            end();
        }
        if (now == null && (nowhere || visit != null && visit.lost())) {
            nowhere = true;
            distance = 0;
            end();
            registry.report(new Status(State.NOT_HERE, 0, 0));
            return;
        }
        if (visit == null) {
            var place = now == null || now.mode() == null ? Optional.<TerrainPlace>empty()
                    : TerrainPlace.of(now.mode(), alpha.getAsBoolean());
            if (now != null && place.isEmpty()) {
                distance = 0;
                registry.report(new Status(State.NOT_HERE, 0, 0));
                return;
            }
            visit = new TerrainVisit(level, folder, worker);
            light(level, visit.columns());
            view = new View(level, visit.columns());
        }
        if (now != null && visit.unplaced()) {
            var place = now.mode() == null ? Optional.<TerrainPlace>empty() : TerrainPlace.of(now.mode(), alpha.getAsBoolean());
            if (place.isEmpty()) {
                end();
                return;
            }
            visit.place(place.get(), now, alpha.getAsBoolean());
        }
        // Not before the first island is known: every change of the distance builds the view anew.
        if (now != null) distance = request.distance();
        visit.tick(client.player.chunkPosition(), request);
        if (visit.foreign()) {
            block(State.OTHER_MOD, "another mod keeps far chunks loaded");
            return;
        }
        registry.report(new Status(now == null ? State.NOT_HERE : State.ON, visit.known(), visit.columns().size()));
    }

    private static void light(ClientLevel level, FarColumns columns) {
        var engine = level.getLightEngine();
        for (var layer : net.minecraft.world.level.LightLayer.values()) {
            if (engine.getLayerListener(layer) instanceof Lit lit) lit.sbu$remembered(columns);
        }
    }

    private static void end() {
        var ending = visit;
        visit = null;
        view = null;
        if (ending == null) return;
        ending.end(ending.level() == Minecraft.getInstance().level);
        light(ending.level(), null);
    }

    private static void check() {
        checked = true;
        for (String mod : SAME) {
            if (FabricLoader.getInstance().isModLoaded(mod)) {
                block(State.OTHER_MOD, mod + " is installed");
                return;
            }
        }
        for (var target : TARGETS) {
            if (!Applied.class.isAssignableFrom(target)) {
                block(State.UNAVAILABLE, target.getSimpleName() + " has changed");
                return;
            }
        }
        if (!SodiumTerrain.fits()) block(State.UNAVAILABLE, "this version of Sodium is not supported");
    }

    private static void block(State state, String why) {
        LOG.info("Far terrain stays off: {}", why);
        blocked = state;
        distance = 0;
        end();
        registry.report(new Status(state, 0, 0));
    }

    private static void fail(Throwable failure) {
        LOG.warn("Far terrain switched off after an error", failure);
        blocked = State.UNAVAILABLE;
        distance = 0;
        view = null;
        try {
            end();
        } catch (RuntimeException | LinkageError again) {
            LOG.debug("Far terrain could not clean up", again);
        }
    }

    /** Saves what is loaded and waits for it, as the game closes. */
    public static void close() throws InterruptedException {
        if (worker == null) return;
        if (visit != null) {
            var last = visit;
            visit = null;
            view = null;
            last.end(false);
        }
        worker.shutdown();
        if (!worker.awaitTermination(5, TimeUnit.SECONDS)) LOG.warn("Far terrain was not saved in time");
    }

    // From the mixins, on the client thread.

    /** Before the game forgets a chunk that is still whole. */
    public static void unloading(ClientLevel in, LevelChunk chunk) {
        guarded(in, v -> v.unloading(chunk, false));
    }

    public static void arrived(ClientLevel in, LevelChunk chunk) {
        if (chunk != null) guarded(in, v -> v.arrived(chunk));
    }

    public static void lit(ClientLevel in, int x, int z) {
        guarded(in, v -> v.lit(x, z));
    }

    /** The server dropped a chunk, whether or not the game still held it. */
    public static void dropped(ClientLevel in, int x, int z) {
        guarded(in, v -> v.dropped(x, z));
    }

    /** The window moves or shrinks: chunks left outside can no longer be reached afterwards. */
    public static void window(ClientLevel in, int x, int z, int radius) {
        guarded(in, v -> v.window(x, z, radius));
    }

    /** At the start of a frame, before the renderer looks at what was loaded and unloaded. */
    public static void frame() {
        var client = Minecraft.getInstance();
        if (client.level != null) guarded(client.level, TerrainVisit::frame);
    }

    /** False while remembered ground around a section is still being unpacked. */
    public static boolean ready(ClientLevel in, long section) {
        var current = visit;
        if (current == null || current.level() != in) return true;
        try {
            return current.ready(section);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return true;
        }
    }

    private static void guarded(ClientLevel in, java.util.function.Consumer<TerrainVisit> step) {
        var current = visit;
        if (current == null || current.level() != in) return;
        try {
            step.accept(current);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    // From the mixins, on any thread.

    public static int distance(int original) {
        return Math.max(original, distance);
    }

    /** The remembered chunk where the renderer would get the empty one. */
    public static LevelChunk drawn(Level in, int x, int z, LevelChunk original) {
        var current = view;
        if (current == null || !(original instanceof EmptyLevelChunk) || current.level != in) return original;
        var remembered = current.columns.chunk(x, z);
        return remembered == null ? original : remembered;
    }

    public static boolean known(ClientLevel in, int x, int z) {
        var current = view;
        return current != null && current.level == in && current.columns.has(x, z);
    }

    /** Biomes only colour grass, leaves and water here; nothing is loaded at this spot. */
    public static Holder<Biome> biome(ClientLevel in, int x, int y, int z, Holder<Biome> original) {
        var current = view;
        if (current == null || current.level != in) return original;
        var chunk = current.columns.chunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z));
        return chunk == null ? original : chunk.getBiome(x, y, z);
    }
}
