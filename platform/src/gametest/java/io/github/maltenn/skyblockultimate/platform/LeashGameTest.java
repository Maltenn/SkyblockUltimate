package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;

/** What the client itself knows: who holds a leash (the Lasso card) and whether fog closes the view (Trevor). */
final class LeashGameTest {
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    LeashGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
                  BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        Subscription need = context.computeOnClient(c -> mod.session().mobs().need());
        try {
            int cow = world.getServer().computeOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                int id = 0;
                for (int i = 0; i < 2; i++) {
                    var animal = EntityTypes.COW.create(player.level(), EntitySpawnReason.COMMAND);
                    animal.setNoAi(true);
                    animal.addTag("sbu_leash");
                    animal.snapTo(player.getX() + 2 + i, player.getY(), player.getZ() + 2);
                    player.level().addFreshEntity(animal);
                    if (i == 0) {
                        animal.setLeashedTo(player, true);
                        id = animal.getId();
                    }
                }
                return id;
            });
            context.waitTicks(20);
            var ends = context.computeOnClient(c -> mod.session().mobs().leashed());
            check.accept("only the animal on the player's own leash is read " + ends,
                    ends.size() == 1 && ends.getFirst().id() == cow);
            world.getServer().runCommand("effect give @a minecraft:blindness 30");
            context.waitTicks(10);
            check.accept("blindness is seen", blinded());
            world.getServer().runCommand("effect clear @a");
            world.getServer().runCommand("kill @e[tag=sbu_leash]");
            context.waitTicks(30);
            check.accept("no blindness and no leash afterwards", !blinded()
                    && context.computeOnClient(c -> mod.session().mobs().leashed().isEmpty()));
        } finally {
            context.runOnClient(c -> need.close());
        }
    }

    private boolean blinded() {
        return context.computeOnClient(c -> mod.kernel().services().get(PlayerPosition.class).blinded());
    }
}
