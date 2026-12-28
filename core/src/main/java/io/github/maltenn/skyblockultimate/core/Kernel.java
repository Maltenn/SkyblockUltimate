package io.github.maltenn.skyblockultimate.core;

import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.preset.Presets;
import io.github.maltenn.skyblockultimate.core.setting.SettingsFeatureToggles;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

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
    private final SettingsStore settings;
    private final PauseGate pause;
    private final Presets presets;

    /**
     * The kernel as the game uses it: features are switched by their {@code <id>.enabled} setting.
     * Must be called on the client thread.
     *
     * @param modules every module of the mod and of installed add-ons
     * @param errorLog where feature errors are shown to the user
     * @throws IllegalArgumentException if the modules are inconsistent
     */
    public Kernel(List<ModuleDescriptor> modules, ErrorSink errorLog) {
        this(modules, errorLog, SettingsFeatureToggles::new);
    }

    /** A kernel with fixed toggles instead of settings-backed ones, for tests. */
    public Kernel(List<ModuleDescriptor> modules, FeatureToggles toggles, ErrorSink errorLog) {
        this(modules, errorLog, store -> toggles);
        Objects.requireNonNull(toggles);
    }

    private Kernel(List<ModuleDescriptor> modules, ErrorSink errorLog, Function<SettingsStore, FeatureToggles> toggles) {
        Objects.requireNonNull(errorLog);
        clientThread.bindToCurrentThread();
        this.modules = ModuleGraph.validateAndSort(modules);
        List<FeatureDescriptor> all = this.modules.stream().flatMap(m -> m.features().stream()).toList();
        // The bus and scheduler report to the manager, which does not exist yet: route through a holder.
        ErrorSink[] sink = {errorLog};
        ErrorSink routed = (owner, during, error) -> sink[0].report(owner, during, error);
        this.bus = new SimpleEventBus(clientThread, routed);
        this.scheduler = new TickScheduler(clientThread, routed);
        this.settings = new SettingsStore(clientThread);
        settings.sessionOnly(PauseGate.SWITCH);
        services.register(Settings.class, settings);
        var kept = new HashSet<>(Set.of(PauseGate.FEATURE));
        for (ModuleDescriptor module : this.modules) {
            if (PauseGate.KEPT_MODULES.contains(module.id().value())) {
                module.features().forEach(feature -> kept.add(feature.id()));
            }
        }
        this.pause = new PauseGate(settings, toggles.apply(settings), all, kept);
        this.features = new FeatureManager(
                clientThread, bus, scheduler, services, pause, errorLog, all);
        sink[0] = features;
        settings.guardWith(features);
        settings.onChange(PauseGate.SWITCH, on -> features.refresh());
        this.presets = new Presets(settings, this.modules, features::refresh);
    }

    /** The preset under the player's settings. Balanced until the platform lets it begin. */
    public Presets presets() {
        return presets;
    }

    public PauseGate pause() {
        return pause;
    }

    /** Called by the platform once per client tick. */
    public void tick() {
        scheduler.tick();
    }

    public List<ModuleDescriptor> modules() {
        return modules;
    }

    /** The tick scheduler, for kernel-level parts that are not features. */
    public TickScheduler scheduler() {
        return scheduler;
    }

    public SimpleEventBus events() {
        return bus;
    }

    public ServiceRegistry services() {
        return services;
    }

    /** The settings behind the {@link Settings} service, for loading, saving and overrides. */
    public SettingsStore settings() {
        return settings;
    }

    public FeatureManager features() {
        return features;
    }

    public ClientThread clientThread() {
        return clientThread;
    }
}
