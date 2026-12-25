package io.github.maltenn.skyblockultimate.core;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Maps API interfaces to their implementations. Filled at startup, read by feature contexts. */
public final class ServiceRegistry {
    private final Map<Class<?>, Object> services = new HashMap<>();

    public <S> void register(Class<S> type, S implementation) {
        Objects.requireNonNull(implementation);
        if (!type.isInterface()) {
            throw new IllegalArgumentException("services are registered by interface: " + type.getName());
        }
        if (services.putIfAbsent(type, implementation) != null) {
            throw new IllegalStateException("service already registered: " + type.getName());
        }
    }

    /** Every service, for a test that looks for one held too long. */
    public Collection<Object> all() {
        return List.copyOf(services.values());
    }

    public <S> S get(Class<S> type) {
        Object service = services.get(type);
        if (service == null) {
            throw new IllegalStateException("no service registered for " + type.getName());
        }
        return type.cast(service);
    }
}
