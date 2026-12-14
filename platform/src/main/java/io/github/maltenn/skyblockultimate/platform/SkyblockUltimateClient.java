package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.core.FeatureToggles;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.domain.chat.ChatDispatcher;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.FactQueue;
import io.github.maltenn.skyblockultimate.domain.session.GameSession;
import io.github.maltenn.skyblockultimate.platform.capture.CaptureHooks;
import io.github.maltenn.skyblockultimate.platform.capture.GameCapture;
import io.github.maltenn.skyblockultimate.platform.capture.HypixelModApiCapture;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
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

    private final FactQueue queue = new FactQueue();
    private final GameCapture capture = new GameCapture(queue);
    private Kernel kernel;
    private GameSession session;
    private FactRecorder recorder;
    private long tick;
    private boolean captureHooksApplied;

    @Override
    public void onInitializeClient() {
        // Fabric runs client entrypoints on the thread that becomes the client thread.
        kernel = new Kernel(loadModules(), FeatureToggles.defaults(), this::reportFeatureError);
        ChatDispatcher chat = new ChatDispatcher(kernel.clientThread(), kernel.features());
        kernel.services().register(ChatPatterns.class, chat);
        session = new GameSession(kernel, chat);
        kernel.features().refresh();

        captureHooksApplied = CaptureHooks.Applied.class.isAssignableFrom(ClientPacketListener.class);
        if (!captureHooksApplied) {
            LOG.error("Skyblock Ultimate: packet hooks did not apply; sidebar, tab list and menu capture are off");
        }
        capture.register();
        if (FabricLoader.getInstance().isModLoaded("hypixel-mod-api")) {
            HypixelModApiCapture.register(queue);
        } else {
            LOG.error("Skyblock Ultimate: the Hypixel Mod API mod is missing; location detection is off");
        }

        recorder = new FactRecorder(FabricLoader.getInstance().getGameDir().resolve(MOD_ID).resolve("recordings"));
        ClientTickEvents.END_CLIENT_TICK.register(this::onEndTick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
                dispatcher.register(SbuCommands.build(this)));
        SelfTest.registerIfRequested(this);
        LOG.info("Skyblock Ultimate started with {} module(s)", kernel.modules().size());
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
        capture.tick(client);
        queue.drain(this::apply);
        kernel.tick();
    }

    private void apply(Fact fact) {
        recorder.record(tick, fact);
        try {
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

    GameSession session() {
        return session;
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
