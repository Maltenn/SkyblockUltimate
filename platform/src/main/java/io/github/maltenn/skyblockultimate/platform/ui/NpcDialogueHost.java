package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.dialogue.DialogueView;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcDialogue;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerSkin;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The NPC dialogue box (issue #179) in the game: {@code [NPC] Name: text} chat lines on SkyBlock
 * become a box above the hotbar with the NPC's head, the typed line and {@code n/m}. The
 * rebindable "Next line" key (default Enter) advances, Escape closes the whole dialogue, lines
 * also advance on their own, and with "Space advances dialogue" (off) a guarded Space does too.
 *
 * <p>Safety (the "Key safety" comment on #179): nothing is ever sent to the server; no key is
 * read or consumed while any screen is open (the box hides then); Escape and Space are taken only
 * while the box is on screen; every line stays in chat. If the key hook does not apply, Escape
 * opens the pause menu as usual and Space jumps; the box still advances on its own and with the
 * Next key. Client thread only.
 */
public final class NpcDialogueHost {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    static final Id FEATURE = Id.of("appearance.npc_dialogue");
    /** Off by default: Space is jump (see #179). */
    public static final Setting<Boolean> SPACE = Setting.toggle("appearance.npc_dialogue.space", false);
    private static final List<Setting<?>> SETTINGS = List.of(SPACE);
    /** Islands where Space must stay a jump: fights happen there. */
    private static final Set<String> FIGHT_ISLANDS = Set.of("dungeon", "kuudra", "instanced");
    private static final double FADE_MS = 120;
    private static final int DAMAGE_TICKS = 100;

    private static NpcDialogueHost instance;

    private final NpcDialogue model = new NpcDialogue();
    private final Supplier<HudHost> hud;
    private final BooleanSupplier onSkyblock;
    private final Supplier<Optional<String>> island;
    private final Supplier<Values> values;
    private final AlphaPainter alpha = new AlphaPainter();
    private final MinecraftTextMeasurer measurer = new MinecraftTextMeasurer();
    private ChatClassifier classifier;
    private Settings settings;
    private KeyMapping nextKey;
    private boolean active;
    /** Dialogue time: runs only while no screen is open, so the box waits behind menus. */
    private double clock;
    private long lastNanos = System.nanoTime();
    private long ticks;
    private long hurtAt = Long.MIN_VALUE / 2;
    /** Space held since before the box opened: that press is the player's jump, not a skip. */
    private boolean jumpHeldAtOpen;
    private boolean wasOpen;
    private String portraitFor;
    private PlayerSkin portrait;
    private boolean portraitFound;
    private long portraitTick;
    private long frames;
    private int failures;
    private static boolean keyHookApplied;

    public NpcDialogueHost(Supplier<HudHost> hud, BooleanSupplier onSkyblock, Supplier<Optional<String>> island,
            Supplier<Values> values) {
        this.hud = hud;
        this.onSkyblock = onSkyblock;
        this.island = island;
        this.values = values;
        instance = this;
    }

    /** The patterns that recognise NPC lines (the session's catalogue, so data-repo overrides apply). */
    public void setCatalog(PatternCatalog catalog) {
        classifier = catalog == null ? null : new ChatClassifier(catalog);
    }

    /** The feature in the Appearance module: its switch turns the whole box off (plain chat). */
    public FeatureDescriptor feature() {
        Feature feature = context -> {
            settings = context.service(Settings.class);
            active = true;
            context.own(() -> {
                active = false;
                model.reset();
            });
        };
        return new FeatureDescriptor(FEATURE, Scope.always(), RulesRating.SAFE, true, () -> feature, () -> SETTINGS);
    }

    public void register(KeyMapping next) {
        this.nextKey = next;
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) {
                onChat(message.getString());
            }
        });
        // Last: the box is the one thing in front while an NPC talks (over chat and the sidebar).
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skyblockultimate", "npc_dialogue"), this::draw);
    }

    /** One chat line as it arrives; NPC lines open or continue the box. Returns whether it showed. */
    public boolean onChat(String text) {
        if (!active || classifier == null || !onSkyblock.getAsBoolean()) {
            return false;
        }
        try {
            Optional<ChatClassifier.NpcLine> npc = classifier.npc(text);
            return npc.isPresent() && model.offer(npc.get().name(), npc.get().text(), clock);
        } catch (RuntimeException e) {
            fail(e);
            return false;
        }
    }

    /** Once per client tick: the dialogue clock, the Next key, damage and the jump key. */
    public void tick(Minecraft client) {
        long nanos = System.nanoTime();
        double delta = (nanos - lastNanos) / 1e6;
        lastNanos = nanos;
        ticks++;
        if (!active) {
            return;
        }
        if (!onSkyblock.getAsBoolean() && model.open()) {
            model.reset();
        }
        LocalPlayer player = client.player;
        if (player != null && player.hurtTime > 0) {
            hurtAt = ticks;
        }
        boolean screen = client.gui.screen() != null;
        if (screen) {
            return; // the box hides and waits; no key is read while a screen is open
        }
        clock += Math.min(delta, 250);
        model.setInstant(hud.get() != null && hud.get().clock().reducedMotion());
        while (nextKey != null && nextKey.consumeClick()) {
            model.advance(clock);
        }
        model.tick(clock);
        boolean open = model.open();
        if (open && !wasOpen) {
            jumpHeldAtOpen = client.options.keyJump.isDown();
        }
        if (!client.options.keyJump.isDown()) {
            jumpHeldAtOpen = false;
        }
        wasOpen = open;
    }

    /**
     * A key press with no screen open, from the key hook. Returns true when the box took it:
     * Escape closes the dialogue; Space advances it when the player turned that on and it is safe.
     */
    public static boolean onKey(int key, boolean jumpKey) {
        NpcDialogueHost host = instance;
        if (host == null || !host.active || !host.model.open()) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.gui.screen() != null) {
            return false;
        }
        if (key == InputConstants.KEY_ESCAPE) {
            return host.model.close(host.clock);
        }
        if (jumpKey && host.spaceAllowed(client)) {
            host.model.advance(host.clock);
            return true;
        }
        return false;
    }

    /** Whether Space may advance the box (the guards from #179, rule 5); otherwise it jumps. */
    boolean spaceAllowed(Minecraft client) {
        if (settings == null || !settings.get(SPACE) || jumpHeldAtOpen) {
            return false;
        }
        LocalPlayer player = client.player;
        if (player == null) {
            return false;
        }
        var o = client.options;
        boolean moving = o.keyUp.isDown() || o.keyDown.isDown() || o.keyLeft.isDown() || o.keyRight.isDown()
                || o.keyShift.isDown() || o.keySprint.isDown();
        if (moving || !player.onGround() || player.getAbilities().flying || player.isInWater() || player.isSwimming()
                || player.isPassenger() || player.isFallFlying()) {
            return false;
        }
        if (ticks - hurtAt < DAMAGE_TICKS) {
            return false;
        }
        String where = island.get().orElse("").toLowerCase(java.util.Locale.ROOT);
        if (FIGHT_ISLANDS.stream().anyMatch(where::contains)) {
            return false;
        }
        return values.get().get(Id.of("slayer.boss")).isEmpty();
    }

    public static void keyHookApplied() {
        keyHookApplied = true;
    }

    private void draw(GuiGraphicsExtractor graphics) {
        HudHost host = hud.get();
        Minecraft client = Minecraft.getInstance();
        if (!active || host == null || client.gui.screen() != null) {
            return;
        }
        float fade;
        if (model.open()) {
            fade = (float) Math.min(1, (clock - model.openedAt()) / FADE_MS);
        } else {
            fade = (float) (1 - (clock - model.closedAt()) / FADE_MS);
            if (model.line().isEmpty()) {
                fade = 0;
            }
        }
        if (fade <= 0) {
            return;
        }
        DialogueView.Layout layout;
        try {
            var painter = host.painter().begin(graphics);
            String key = nextKey == null ? "Enter" : nextKey.getTranslatedKeyMessage().getString();
            boolean motion = !host.clock().reducedMotion();
            layout = DialogueView.paint(alpha.wrap(painter, fade), host.runtime().theme(), measurer, model,
                    graphics.guiWidth(), graphics.guiHeight(), key, clock, motion);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return;
        } finally {
            host.painter().end();
        }
        try {
            if (fade > AlphaPainter.ITEM_THRESHOLD) {
                var p = layout.portrait();
                int size = 40;
                PlayerFaceExtractor.extractRenderState(graphics, portrait(client), Math.round(p.centerX() - size / 2f),
                        Math.round(p.centerY() - size / 2f), size);
            }
            frames++;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /**
     * The speaking NPC's skin: a loaded player entity of that name, or the player entity standing
     * at a name tag (Hypixel NPCs carry their name on a hologram above a nameless player model);
     * otherwise a default skin chosen by the name. Looked up again a second later while not found.
     */
    private PlayerSkin portrait(Minecraft client) {
        String speaker = model.speaker();
        if (!speaker.equals(portraitFor) || (!portraitFound && ticks - portraitTick >= 20)) {
            portraitFor = speaker;
            portraitTick = ticks;
            Optional<PlayerSkin> found = find(client, speaker);
            portraitFound = found.isPresent();
            portrait = found.orElseGet(() -> DefaultPlayerSkin.get(
                    UUID.nameUUIDFromBytes(("sbu-npc:" + speaker).getBytes(StandardCharsets.UTF_8))));
        }
        return portrait;
    }

    static Optional<PlayerSkin> find(Minecraft client, String speaker) {
        if (client.level == null || client.player == null || speaker.isEmpty()) {
            return Optional.empty();
        }
        LocalPlayer me = client.player;
        Entity tag = null;
        double tagDistance = Double.MAX_VALUE;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity == me || entity.distanceToSqr(me) > 16 * 16) {
                continue;
            }
            if (entity instanceof AbstractClientPlayer player && speaker.equals(plain(player.getName().getString()))) {
                return Optional.of(player.getSkin());
            }
            if (entity.hasCustomName() && speaker.equals(plain(entity.getCustomName().getString()))) {
                double d = entity.distanceToSqr(me);
                if (d < tagDistance) {
                    tag = entity;
                    tagDistance = d;
                }
            }
        }
        if (tag == null) {
            return Optional.empty();
        }
        AbstractClientPlayer nearest = null;
        double best = 3 * 3;
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity instanceof AbstractClientPlayer player && entity != me) {
                double dx = entity.getX() - tag.getX();
                double dz = entity.getZ() - tag.getZ();
                double d = dx * dx + dz * dz;
                if (d < best) {
                    best = d;
                    nearest = player;
                }
            }
        }
        return Optional.ofNullable(nearest).map(AbstractClientPlayer::getSkin);
    }

    private static String plain(String text) {
        String stripped = ChatFormatting.stripFormatting(text);
        return stripped == null ? "" : stripped.strip();
    }

    private void fail(Throwable e) {
        if (failures++ < 3) {
            LOG.error("Skyblock Ultimate: the NPC dialogue box failed", e);
        }
        if (failures > 20) {
            active = false;
            model.reset();
        }
    }

    // ---- for the game test and /sbu status ------------------------------------------------------

    public static NpcDialogueHost instance() {
        return instance;
    }

    public NpcDialogue model() {
        return model;
    }

    public long frames() {
        return frames;
    }

    public double clock() {
        return clock;
    }

    public boolean portraitFound() {
        return portraitFound;
    }

    public static boolean keyHookWorks() {
        return keyHookApplied;
    }

    public String status() {
        return (active ? "on" : "off") + ", key hook " + (keyHookApplied ? "applied" : "missing") + ", "
                + (model.open() ? model.speaker() + " " + model.number() + "/" + model.count() : "closed");
    }
}
