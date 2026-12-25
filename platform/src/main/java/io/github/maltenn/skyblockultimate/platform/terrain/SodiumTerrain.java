package io.github.maltenn.skyblockultimate.platform.terrain;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;

/** Sodium draws only chunks its own tracker knows, so it is told about remembered ones. */
final class SodiumTerrain {
    private static final String BASE = "net.caffeinemc.mods.sodium.client.";
    private static final List<String> READERS = List.of(BASE + "world.cloned.ClonedChunkSectionCache",
            BASE + "world.LevelSlice", BASE + "render.chunk.RenderSectionManager");
    /** Blocks and light. */
    private static final int WHOLE = 3;
    private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("sodium");
    private static MethodHandle tracker;
    private static MethodHandle added;
    private static MethodHandle removed;

    private SodiumTerrain() {}

    /** True without Sodium, or with one whose chunk reads we reach. */
    static boolean fits() {
        if (!LOADED) return true;
        try {
            var loader = SodiumTerrain.class.getClassLoader();
            for (String reader : READERS) {
                if (!FarTerrainHook.Applied.class.isAssignableFrom(Class.forName(reader, false, loader))) return false;
            }
            var holder = Class.forName(BASE + "render.chunk.map.ChunkTrackerHolder", false, loader);
            var type = Class.forName(BASE + "render.chunk.map.ChunkTracker", false, loader);
            var lookup = MethodHandles.publicLookup();
            var change = MethodType.methodType(void.class, int.class, int.class, int.class);
            var plain = change.insertParameterTypes(0, Object.class);
            tracker = lookup.findStatic(holder, "get", MethodType.methodType(type, ClientLevel.class))
                    .asType(MethodType.methodType(Object.class, ClientLevel.class));
            added = lookup.findVirtual(type, "onChunkStatusAdded", change).asType(plain);
            removed = lookup.findVirtual(type, "onChunkStatusRemoved", change).asType(plain);
            return true;
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    static boolean active() {
        return tracker != null;
    }

    static void changed(ClientLevel level, int x, int z, boolean drawn) {
        if (tracker == null) return;
        try {
            Object of = (Object) tracker.invokeExact(level);
            if (drawn) added.invokeExact(of, x, z, WHOLE);
            else removed.invokeExact(of, x, z, WHOLE);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}
