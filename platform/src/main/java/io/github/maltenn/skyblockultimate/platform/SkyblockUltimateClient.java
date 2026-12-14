package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.core.StandardServices;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.data.BundledData;
import io.github.maltenn.skyblockultimate.core.data.DataRepoClient;
import io.github.maltenn.skyblockultimate.core.data.DataService;
import io.github.maltenn.skyblockultimate.core.data.GameData;
import io.github.maltenn.skyblockultimate.core.data.HttpDataFetcher;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalogService;
import io.github.maltenn.skyblockultimate.core.data.KillSwitchApplier;
import io.github.maltenn.skyblockultimate.core.data.ModVersion;
import io.github.maltenn.skyblockultimate.core.data.RemoteDirectives;
import io.github.maltenn.skyblockultimate.core.data.SignatureVerifier;
import io.github.maltenn.skyblockultimate.core.setting.SettingsFeatureToggles;
import io.github.maltenn.skyblockultimate.core.setting.SettingsPersistence;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.platform.capture.GameCapture;
import io.github.maltenn.skyblockultimate.platform.capture.HypixelModApiCapture;
import io.github.maltenn.skyblockultimate.platform.ui.HudEditorScreen;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.net.URI;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Starts the mod: builds the kernel with every module (ours and add-ons, through the
 * {@code skyblockultimate:modules} entrypoint), connects capture to the game session and drives
 * both once per client tick.
 */
public final class SkyblockUltimateClient implements ClientModInitializer {
    public static final String MOD_ID = "skyblockultimate";
    /** Fabric entrypoint through which built-in feature projects and add-ons hand in their modules. */
    public static final String MODULES_ENTRYPOINT = "skyblockultimate:modules";
    private static final Logger LOG = LoggerFactory.getLogger(MOD_ID);
    /** Where signed data releases are published (docs/data-repo.md). */
    static final String DATA_RELEASES = "https://github.com/Maltenn/SkyblockUltimate-Data/releases";

    private final FactQueue queue = new FactQueue();
    private final GameCapture capture = new GameCapture(queue);
    private Kernel kernel;
    private GameSession session;
    private FactRecorder recorder;
    private SettingsPersistence settingsFile;
    private HudHost hud;
    private GuideHost guide;
    private NoticeHost notices;
    private StandardServices services;
    private KeyMapping hudEditorKey;
    private boolean openHudEditor;
    private ChatDispatcher chat;
    private DataService data;
    private ItemCatalogService items;
    /** One background thread for file writes, so saves never stall a frame and never overlap. */
    private final ExecutorService io = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "Skyblock Ultimate IO");
        thread.setDaemon(true);
        return thread;
    });
    private int captureFailures;
    private long tick;
    private boolean captureHooksApplied;

    @Override
    public void onInitializeClient() {
        // Fabric runs client entrypoints on the thread that becomes the client thread.
        kernel = new Kernel(loadModules(), this::reportFeatureError);
        settingsFile = new SettingsPersistence(kernel.settings(),
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID).resolve("settings.json"),
                io, problem -> LOG.warn("Skyblock Ultimate: {}", problem));
        LOG.info("Skyblock Ultimate settings: {}", settingsFile.load());
        chat = new ChatDispatcher(kernel.clientThread(), kernel.features());
        kernel.services().register(ChatPatterns.class, chat);
        session = new GameSession(kernel, chat);
        // The HUD service must exist before features activate, since they add widgets to it.
        hud = new HudHost(kernel, session.values(), FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io,
                session::context);
        hud.register();
        guide = new GuideHost(session.patterns(), session.values(),
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io);
        guide.register(hud.runtime());
        notices = new NoticeHost(session.values(), FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io);
        notices.register(hud.runtime());
        // Clock, triggers, alerts, trackers and the player's own widgets and rules, before features start.
        services = new StandardServices(kernel, session.values(), hud.runtime(), Clock.systemUTC(),
                FabricLoader.getInstance().getConfigDir().resolve(MOD_ID), io,
                problem -> LOG.warn("Skyblock Ultimate: {}", problem));
        services.setOutput(new PlayerOutput());
        hudEditorKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.skyblockultimate.hud_editor",
                InputConstants.UNKNOWN.getValue(),
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"))));
        startData();
        startItems();
        kernel.features().refresh();

        captureHooksApplied = CaptureHooks.Applied.class.isAssignableFrom(ClientPacketListener.class);
        CaptureHooks.installed(captureHooksApplied);
        if (!captureHooksApplied) {
            LOG.error("Skyblock Ultimate: packet hooks did not apply; sidebar, tab list and menus are polled instead");
        }
        capture.register();
        if (FabricLoader.getInstance().isModLoaded("hypixel-mod-api")) {
            HypixelModApiCapture.register(queue);
        } else {
            LOG.error("Skyblock Ultimate: the Hypixel Mod API mod is missing; location detection is off");
        }

        recorder = new FactRecorder(FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("recordings"));
        ClientTickEvents.END_CLIENT_TICK.register(this::onEndTick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            kernel.features().shutdown();
            settingsFile.flush();
            services.flush();
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
                dispatcher.register(SbuCommands.build(this)));
        SelfTest.registerIfRequested(this);
        LOG.info("Skyblock Ultimate started with {} module(s)", kernel.modules().size());
    }

    /**
     * Live game data (docs/data-repo.md): the copy in the jar, then the cached download, then a
     * signed release checked every 10 minutes on the IO thread. A failure here only means older
     * data; the mod runs without it.
     */
    private void startData() {
        try {
            String version = FabricLoader.getInstance().getModContainer(MOD_ID)
                    .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0.0.0");
            DataRepoClient client = new DataRepoClient(
                    new DataRepoClient.Config(URI.create(DATA_RELEASES),
                            FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("data"),
                            Boolean.getBoolean("sbu.data.allowUnsigned")),
                    new HttpDataFetcher(HttpDataFetcher.GITHUB_HOSTS, "SkyblockUltimate/" + version),
                    SignatureVerifier.fromClasspath());
            data = new DataService(client, kernel.clientThread(), io, Clock.systemUTC(), ModVersion.parse(version),
                    DataService.DEFAULT_INTERVAL, this::applyDirectives);
            GameData bundled = BundledData.load();
            data.start(bundled);
            LOG.info("Skyblock Ultimate data: {}", data.status());
        } catch (IOException | RuntimeException e) {
            data = null;
            LOG.error("Skyblock Ultimate: game data could not be loaded; running without it", e);
        }
    }

    /**
     * SkyBlock item appearances for item icons, from Hypixel's keyless item list: cached in
     * {@code .minecraft/skyblockultimate/items}, refreshed daily on the IO thread.
     */
    private void startItems() {
        String version = FabricLoader.getInstance().getModContainer(MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0.0.0");
        items = new ItemCatalogService(new HttpDataFetcher(ItemCatalogService.HOSTS, "SkyblockUltimate/" + version),
                FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("items"), io, Clock.systemUTC(),
                ItemCatalogService.DEFAULT_INTERVAL);
        items.start();
        hud.painter().setItemCatalog(items);
    }

    /** Applies the kill switch and pattern overrides; only ever switches things off or corrects them. */
    private void applyDirectives(RemoteDirectives directives) {
        List<FeatureDescriptor> features = kernel.modules().stream().flatMap(m -> m.features().stream()).toList();
        int killed = KillSwitchApplier.apply(directives, features, new SettingsFeatureToggles(kernel.settings()));
        // One call for chat and the game-state readers (sidebar, tab list, menus, profile).
        var rejected = session.setPatternOverrides(directives.patternOverrides(), directives::isPatternKilled);
        rejected.forEach((key, reason) -> LOG.warn("Skyblock Ultimate: pattern override {} rejected: {}", key, reason));
        directives.notices().forEach(n -> LOG.info("Skyblock Ultimate notice ({}): {}: {}", n.severity(), n.title(), n.text()));
        notices.update(directives.notices());
        if (killed > 0) {
            LOG.warn("Skyblock Ultimate: {} feature(s) switched off by the kill switch", killed);
        }
        kernel.features().refresh();
    }

    private List<ModuleDescriptor> loadModules() {
        List<ModuleDescriptor> modules = new ArrayList<>();
        for (ModuleProvider provider : FabricLoader.getInstance()
                .getEntrypoints(MODULES_ENTRYPOINT, ModuleProvider.class)) {
            modules.addAll(provider.modules());
        }
        return modules;
    }

    private void onEndTick(Minecraft client) {
        tick++;
        try {
            capture.tick(client);
        } catch (RuntimeException | LinkageError | AssertionError e) {
            // Reading the game must never take the game down, whatever another mod did to it.
            if (captureFailures++ < 3) {
                LOG.error("Skyblock Ultimate could not read the game state this tick", e);
            }
        }
        queue.drain(this::apply);
        if (data != null) {
            data.tick();
        }
        items.tick();
        hud.tick(client);
        kernel.tick();
        settingsFile.tick();
        services.tick();
        guide.tick(recorder.isRecording());
        notices.tick();
        while (hudEditorKey.consumeClick()) {
            openHudEditor = true;
        }
        // Opened here and not inside the command, because the chat screen closes after a command.
        if (openHudEditor && !(client.gui.screen() instanceof ChatScreen)) {
            openHudEditor = false;
            client.gui.setScreen(new HudEditorScreen(hud));
        }
    }

    /** Opens the HUD editor on the next tick. */
    void requestHudEditor() {
        openHudEditor = true;
    }

    private void apply(Fact fact) {
        recorder.record(tick, fact);
        try {
            if (recorder.isRecording()) {
                guide.recorded(fact);
            }
            session.accept(fact);
        } catch (RuntimeException e) {
            // A domain bug must not take the game down; feature errors are handled by the kernel.
            LOG.error("Skyblock Ultimate could not process {}", fact.getClass().getSimpleName(), e);
        }
    }

    private void reportFeatureError(Id owner, String during, Throwable error) {
        LOG.error("Skyblock Ultimate feature {} failed during {}", owner, during, error);
    }

    Kernel kernel() {
        return kernel;
    }

    NoticeHost notices() {
        return notices;
    }

    StandardServices services() {
        return services;
    }

    GuideHost guide() {
        return guide;
    }

    GameSession session() {
        return session;
    }

    /** Null if the data could not be loaded at startup. */
    DataService data() {
        return data;
    }

    ItemCatalogService items() {
        return items;
    }

    SettingsPersistence settingsFile() {
        return settingsFile;
    }

    HudHost hud() {
        return hud;
    }

    FactRecorder recorder() {
        return recorder;
    }

    FactQueue queue() {
        return queue;
    }

    long ticks() {
        return tick;
    }

    boolean captureHooksApplied() {
        return captureHooksApplied;
    }
}
