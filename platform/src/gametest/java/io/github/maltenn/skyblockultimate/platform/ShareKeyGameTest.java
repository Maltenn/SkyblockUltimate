package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Channel;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Offer;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/** The Share key through the real keyboard: the card shows the line first, then one press sends it once. */
final class ShareKeyGameTest {
    private static final Id CARD = Id.of("everyday.share");
    private static final String KEY = "key.skyblockultimate.share";
    private final ClientGameTestContext context;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private ShareOffers.Handle offers;

    ShareKeyGameTest(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        var sent = new CopyOnWriteArrayList<String>();
        var told = new ArrayList<String>();
        var original = context.computeOnClient(c -> {
            var sink = mod.commandKeys().sender.sink;
            mod.commandKeys().sender.sink = sent::add;
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            mod.kernel().features().refresh();
            offers = mod.kernel().services().get(ShareOffers.class).open(Id.of("gametest.share"), o -> told.add(o.key()));
            return sink;
        });
        try {
            offer("a");
            check.accept("no Share card while its key is not bound", !shown());
            context.runOnClient(c -> {
                KeyMapping.get(KEY).setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_J));
                KeyMapping.resetMapping();
            });
            context.waitTicks(30);
            check.accept("the Share card shows once the key is bound", shown());
            context.takeScreenshot("sbu-share-card");

            context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
            context.waitTicks(5);
            context.getInput().pressKey(InputConstants.KEY_J);
            context.waitTicks(3);
            context.setScreen(() -> null);
            context.waitTicks(10);
            check.accept("the Share key with a screen open sends nothing " + sent, sent.isEmpty());

            context.getInput().holdKey(InputConstants.KEY_J);
            context.waitTicks(3);
            check.accept("one press sends the line on the card " + sent,
                    sent.equals(List.of("pc x: -421, y: 98, z: -604 | Vanquisher a")) && told.equals(List.of("a")));
            offer("b");
            context.waitTicks(20);
            check.accept("holding the key never sends the next line " + sent, sent.size() == 1);
            context.getInput().releaseKey(InputConstants.KEY_J);
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_J);
            context.waitTicks(3);
            context.getInput().pressKey(InputConstants.KEY_J);
            context.waitTicks(3);
            check.accept("a used line is gone " + sent, sent.size() == 2 && !told.isEmpty() && told.getLast().equals("b"));

            // That last press found nothing waiting, so it offered this spot and sent nothing.
            check.accept("an idle press shows your spot on the card", shown() && sent.size() == 2);
            context.takeScreenshot("sbu-share-spot");
            context.waitTicks(20);
            context.getInput().pressKey(InputConstants.KEY_J);
            context.waitTicks(3);
            check.accept("the next press sends it " + sent, sent.size() == 3 && sent.getLast().startsWith("pc x: "));
        } finally {
            context.getInput().releaseKey(InputConstants.KEY_J);
            context.runOnClient(c -> {
                offers.close();
                mod.commandKeys().sender.sink = original;
                KeyMapping.get(KEY).setKey(InputConstants.UNKNOWN);
                KeyMapping.resetMapping();
            });
            context.waitTicks(12);
        }
    }

    private boolean shown() {
        return context.computeOnClient(c -> mod.hud().runtime().onScreen(CARD));
    }

    private void offer(String key) {
        context.runOnClient(c -> offers.set(new Offer(key, "Vanquisher", Channel.PARTY,
                "x: -421, y: 98, z: -604 | Vanquisher " + key, 60_000, true)));
        context.waitTicks(3);
    }
}
