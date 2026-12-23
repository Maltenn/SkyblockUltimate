package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.platform.net.OnlineFeatures;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** {@code /sbu privacy} as typed, and that online features stay off until asked for. No server is ever contacted. */
final class OnlineGameTest {
    private static final Id FEATURE = Id.of("online.account");
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    OnlineGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        check.accept("online features are off by default", state() != FeatureState.ACTIVE);
        try {
            check.accept("privacy says there is no service yet", says("sbu privacy export", "There is no online service yet"));
            check.accept("privacy deletes nothing without asking first",
                    says("sbu privacy delete confirm", "Nothing deleted"));
            check.accept("privacy delete asks once more", says("sbu privacy delete", "/sbu privacy delete confirm"));
            check.accept("then privacy delete goes ahead", says("sbu privacy delete confirm", "Not confirmed as deleted"));
            check.accept("privacy reads the leaderboard choice",
                    says("sbu privacy leaderboard off", "There is no online service yet"));
            context.runOnClient(c -> {
                mod.kernel().settings().override(OnlineFeatures.SWITCH, true);
                mod.kernel().features().refresh();
            });
            context.waitTicks(3);
            check.accept("switched on without an address it runs and does nothing", state() == FeatureState.ACTIVE
                    && context.computeOnClient(c -> mod.online().status()).equals("no address"));
        } finally {
            context.runOnClient(c -> {
                mod.kernel().settings().clearOverride(OnlineFeatures.SWITCH);
                mod.kernel().features().refresh();
            });
        }
    }

    private FeatureState state() {
        return context.computeOnClient(c -> mod.kernel().features().state(FEATURE));
    }

    private boolean says(String command, String expected) {
        context.runOnClient(c -> c.getConnection().sendCommand(command));
        context.waitTicks(3);
        return context.computeOnClient(c -> {
            var messages = ((ChatStyle.View) c.gui.hud.getChat()).sbu$messages();
            return !messages.isEmpty() && messages.getFirst().content().getString().contains(expected);
        });
    }
}
