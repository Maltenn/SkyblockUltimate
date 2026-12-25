package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;

/** What the client itself knows: a leash (Lasso card), fog over the view (Trevor), water around the body and own hits. */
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
            check.accept("dry ground is not water", !inWater());
            world.getServer().runCommand("execute at @p run setblock ~ ~ ~ minecraft:water");
            context.waitTicks(10);
            check.accept("standing in water is seen", inWater());
            world.getServer().runCommand("execute at @p run fill ~-6 ~-2 ~-6 ~6 ~2 ~6 minecraft:air replace minecraft:water");
            context.waitTicks(10);
            check.accept("no water once it is gone", !inWater());
            ownKill();
            ownBlocks();
        } finally {
            context.runOnClient(c -> need.close());
        }
    }

    /** Two mobs die, the player left-clicked one of them. */
    private void ownKill() {
        var kills = new ArrayList<KillCredited>();
        var deaths = new ArrayList<MobDied>();
        var listen = context.computeOnClient(c -> List.of(
                mod.kernel().events().subscribe(Id.of("test.kills"), KillCredited.class, EventPriority.NORMAL, kills::add),
                mod.kernel().events().subscribe(Id.of("test.kills"), MobDied.class, EventPriority.NORMAL, deaths::add)));
        try {
            int hit = world.getServer().computeOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                int id = 0;
                for (int i = 0; i < 2; i++) {
                    var cow = EntityTypes.COW.create(player.level(), EntitySpawnReason.COMMAND);
                    cow.setNoAi(true);
                    cow.addTag("sbu_kill");
                    cow.snapTo(player.getX() + 2, player.getY(), player.getZ() + (i == 0 ? 0 : 5));
                    player.level().addFreshEntity(cow);
                    if (i == 0) id = cow.getId();
                    var tag = EntityTypes.ARMOR_STAND.create(player.level(), EntitySpawnReason.COMMAND);
                    tag.setNoGravity(true);
                    tag.setInvisible(true);
                    tag.setCustomName(Component.literal("[Lv1] Zombie 100/100❤"));
                    tag.setCustomNameVisible(true);
                    tag.addTag("sbu_kill");
                    tag.snapTo(cow.getX(), cow.getY() + 1.7, cow.getZ());
                    player.level().addFreshEntity(tag);
                }
                return id;
            });
            context.waitTicks(20);
            context.runOnClient(c -> c.gameMode.attack(c.player, c.level.getEntity(hit)));
            context.waitTicks(6);
            world.getServer().runCommand("kill @e[tag=sbu_kill,type=cow]");
            context.waitTicks(30);
            world.getServer().runCommand("kill @e[tag=sbu_kill]");
            check.accept("both deaths are seen, only the mob you hit is yours " + deaths + " " + kills,
                    deaths.size() == 2 && kills.size() == 1 && kills.getFirst().death().id() == hit
                            && kills.getFirst().proof() == KillCredited.Proof.HIT);
            context.waitTicks(10);
        } finally {
            context.runOnClient(c -> listen.forEach(Subscription::close));
        }
    }

    /**
     * Two blocks side by side, the player digs one. The server takes both away, as on the mining islands. Then a
     * break the client predicts itself.
     */
    private void ownBlocks() {
        var mined = new ArrayList<BlockMined>();
        var listen = context.computeOnClient(c -> mod.kernel().events()
                .subscribe(Id.of("test.blocks"), BlockMined.class, EventPriority.NORMAL, mined::add));
        boolean creative = context.computeOnClient(c -> c.player.getAbilities().instabuild);
        var server = world.getServer();
        server.runCommand("gamemode survival @a");
        server.runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 0");
        context.waitTicks(5);
        try {
            server.runCommand("execute at @p run setblock ~ ~1 ~2 minecraft:obsidian");
            server.runCommand("execute at @p run setblock ~1 ~1 ~2 minecraft:obsidian");
            context.waitTicks(5);
            var dug = context.computeOnClient(c -> {
                c.mouseHandler.grabMouse();
                return c.player.blockPosition().offset(0, 1, 2);
            });
            context.getInput().holdKey(options -> options.keyAttack);
            // Longer than a click is remembered: only holding the button keeps the block the player's own.
            context.waitTicks(30);
            server.runCommand("execute at @p run setblock ~1 ~1 ~2 minecraft:air");
            server.runCommand("execute at @p run setblock ~ ~1 ~2 minecraft:bedrock");
            context.waitTicks(5);
            context.getInput().releaseKey(options -> options.keyAttack);
            check.accept("only the block you dig is yours when the server breaks it " + mined, mined.size() == 1
                    && mined.getFirst().block().equals("minecraft:obsidian")
                    && mined.getFirst().position().equals(new Vec3(dug.getX(), dug.getY(), dug.getZ())));
            mined.clear();
            server.runCommand("execute at @p run setblock ~1 ~1 ~2 minecraft:slime_block");
            context.waitTicks(5);
            context.runOnClient(c -> c.gameMode.startDestroyBlock(dug.east(), Direction.NORTH));
            context.waitTicks(10);
            check.accept("a break the client predicts counts once " + mined, mined.size() == 1
                    && mined.getFirst().block().equals("minecraft:slime_block"));
        } finally {
            server.runCommand("execute at @p run fill ~ ~1 ~2 ~1 ~1 ~2 minecraft:air");
            if (creative) server.runCommand("gamemode creative @a");
            context.waitTicks(5);
            context.runOnClient(c -> listen.close());
        }
    }

    private boolean inWater() {
        return context.computeOnClient(c -> mod.kernel().services().get(PlayerPosition.class).inWater());
    }

    private boolean blinded() {
        return context.computeOnClient(c -> mod.kernel().services().get(PlayerPosition.class).blinded());
    }
}
