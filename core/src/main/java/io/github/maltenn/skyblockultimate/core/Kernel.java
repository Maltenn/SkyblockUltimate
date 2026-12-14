package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import java.util.List;
import java.util.Objects;

/**
 * The assembled core: validated modules, event bus, scheduler, services and feature lifecycle.
 * It knows nothing about SkyBlock gameplay and nothing about Minecraft; the platform drives it
 * through {@link #tick()} and {@link FeatureManager#setContext(GameContext)}.
 */
public final class Kernel {
    private final ClientThread clientThread = new ClientThread();
    private final ServiceRegistry services = new ServiceRegistry();
    private final List<ModuleDescriptor> modules;
    private final SimpleEventBus bus;
    private final TickScheduler scheduler;
    private final FeatureManager features;

    /**
     * Must be called on the client thread.
     *
     * @param modules every module of the mod and of installed add-ons
     * @param toggles which features are allowed to run
     * @param errorLog where feature errors are shown to the user
     * @throws IllegalArgumentException if the modules are inconsistent
     */
    public Kernel(List<ModuleDescriptor> modules, FeatureToggles toggles, ErrorSink errorLog) {
        Objects.requireNonNull(errorLog);
        clientThread.bindToCurrentThread();
        this.modules = ModuleGraph.validateAndSort(modules);
        List<FeatureDescriptor> all = this.modules.stream().flatMap(m -> m.features().stream()).toList();
        // The bus and scheduler report to the manager, which does not exist yet: route through a holder.
        ErrorSink[] sink = {errorLog};
        ErrorSink routed = (owner, during, error) -> sink[0].report(owner, during, error);
        this.bus = new SimpleEventBus(clientThread, routed);
        this.scheduler = new TickScheduler(clientThread, routed);
        this.features = new FeatureManager(clientThread, bus, scheduler, services, toggles, errorLog, all);
        sink[0] = features;
    }

    /** Called by the platform once per client tick. */
    public void tick() {
        scheduler.tick();
    }

    public List<ModuleDescriptor> modules() {
        return modules;
    }

    public SimpleEventBus events() {
        return bus;
    }

    public ServiceRegistry services() {
        return services;
    }

    public FeatureManager features() {
        return features;
    }

    public ClientThread clientThread() {
        return clientThread;
    }
}
