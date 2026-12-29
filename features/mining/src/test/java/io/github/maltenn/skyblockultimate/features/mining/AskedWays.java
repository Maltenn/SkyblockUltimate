package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.WalkedPaths;
import io.github.maltenn.skyblockultimate.core.ServiceRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.lang.reflect.Proxy;
import java.util.Map;

/** Counts how often features ask for a way or a round. Only features that start afterwards are counted, so warp first. */
final class AskedWays {
    int count;

    @SuppressWarnings("unchecked")
    AskedWays(ReplayHarness game) {
        try {
            var field = ServiceRegistry.class.getDeclaredField("services");
            field.setAccessible(true);
            var services = (Map<Class<?>, Object>) field.get(game.kernel().services());
            services.put(WalkedPaths.class, counted(WalkedPaths.class, services.get(WalkedPaths.class)));
        } catch (ReflectiveOperationException changed) {
            throw new AssertionError(changed);
        }
    }

    private <T> T counted(Class<T> type, Object real) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (proxy, method, args) -> {
            if (type != WalkedPaths.class && !method.getName().equals("avoid")) count++;
            Object result = method.invoke(real, args);
            if (result instanceof WalkedPaths.Trail) return counted(WalkedPaths.Trail.class, result);
            if (result instanceof WalkedPaths.Walks) return counted(WalkedPaths.Walks.class, result);
            return result instanceof WalkedPaths.Round ? counted(WalkedPaths.Round.class, result) : result;
        }));
    }
}
