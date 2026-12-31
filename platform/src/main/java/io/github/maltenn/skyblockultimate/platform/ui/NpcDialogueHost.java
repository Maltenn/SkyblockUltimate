package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import io.github.maltenn.skyblockultimate.api.feature.Scope;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.hud.VanillaElement;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.api.skyblock.InFight;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.command.PromptRegistry;
import io.github.maltenn.skyblockultimate.core.dialogue.DialogueView;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcDialogue;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcHeard;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcSkinMemory;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcSkins;
import io.github.maltenn.skyblockultimate.core.dialogue.NpcTalk;
import io.github.maltenn.skyblockultimate.core.dialogue.PortraitIdle;
import io.github.maltenn.skyblockultimate.core.text.Glossary;
import io.github.maltenn.skyblockultimate.core.ui.AlphaPainter;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier;
import io.github.maltenn.skyblockultimate.platform.capture.GlossaryHook;
import io.github.maltenn.skyblockultimate.platform.chat.PressOnce;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.DebugView;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatBacking;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.StatBars;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.DeltaTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The NPC dialogue box (issue #179) in the game: {@code [NPC] Name: text} chat lines on SkyBlock become a small box over
 * the hotbar with the NPC's bust (round 6, Marc: "render the NPC's skin: upper body and head") and everything they say
 * in a row as one text.
 *
 * <p>Marc, 2026-12-30: "a cool feature without being ever in the way or slowing down progress". So:
 * <ul>
 * <li>Only what is said to this player opens it ({@link NpcTalk}), and only what they have not read before ({@link
 * NpcHeard}, unless "Also what you heard before" is on). Never in a dungeon, Kuudra or slayer boss fight.
 * <li>Nothing to click through: it writes on, and goes by itself after the time to read it.
 * <li>Any screen ends it, a menu above all, and it does not come back after the screen. So does a hit taken, a mob or
 * block hit, and walking off. The rest of what the NPC says then stays in chat, until the player speaks to them again.
 * <li>Hotbar, bars, crosshair and chat stay in sight; where a wide chat leaves no room beside it, the box hangs from the
 * top of the screen.
 * </ul>
 *
 * <p>When the game asks for an answer (Marc, 2026-12-30: "there should be the ability to more easily click the option you
 * want but we dont ever need these big pop ups"), the answers stand in the box ({@link #ask}), also with the NPC's words
 * off: the number keys pick one while the player talks with that NPC, and with the chat open a click does. One press or
 * click gives one answer through {@link Picker}; the box itself sends nothing. A number key that picks nothing stays the
 * hotbar's.
 *
 * <p>Keys: the rebindable "Close NPC dialogue" key (default Enter) and Escape close it, with "Space closes the box"
 * (off) a guarded Space too. Safety (the "Key safety" comment on #179): nothing is ever sent to the server; no key is
 * read or consumed while any screen is open; Escape and Space are taken only while the box is on screen; every line stays
 * in chat. If the key hook does not apply, the number keys only choose hotbar slots, Escape opens the pause menu as usual and Space jumps. Client thread only.
 */
public final class NpcDialogueHost {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");
    static final Id FEATURE = Id.of("appearance.npc_dialogue");
    /** Off by default: Space is jump (see #179). */
    public static final Setting<Boolean> SPACE = Setting.toggle("appearance.npc_dialogue.space", false);
    /** Off by default: the box is for news. */
    public static final Setting<Boolean> AGAIN = Setting.toggle("appearance.npc_dialogue.again", false);
    private static final List<Setting<?>> SETTINGS = List.of(AGAIN, SPACE);
    private static final double FADE_MS = 120;
    /** From this height on, the tab list ends above the chat. */
    private static final int ROOM_FOR_LIST = 330;
    /** How far the box rises into place as it opens, in GUI pixels. */
    private static final float RISE = 6;
    /** Somebody who walks this far from where the box opened is on their way. */
    private static final double WALKED_OFF = 16;
    /** The vanilla HUD parts at the bottom, which make room for our menus and the tab list. */
    private static final List<Identifier> BOTTOM_PARTS = List.of(VanillaHudElements.HOTBAR, VanillaHudElements.HEALTH_BAR,
            VanillaHudElements.ARMOR_BAR, VanillaHudElements.FOOD_BAR, VanillaHudElements.AIR_BAR,
            VanillaHudElements.MOUNT_HEALTH, VanillaHudElements.INFO_BAR, VanillaHudElements.EXPERIENCE_LEVEL,
            VanillaHudElements.INFO_BAR_FOREGROUND, VanillaHudElements.HELD_ITEM_TOOLTIP,
            VanillaHudElements.OVERLAY_MESSAGE);
    private static final int DAMAGE_TICKS = 100;
    /** GUI pixels per block for the bust: head and upper body fill the portrait well. */
    private static final float BUST_SCALE = 48 * DialogueView.FACE / 56;
    /**
     * The height on the model (blocks from the feet) put at the well's centre; the game's GUI
     * entity rendering lifts it about 0.12 more, so the neck sits there and the hair clears the top.
     */
    private static final float BUST_CENTRE = 1.42f;

    private static NpcDialogueHost instance;

    private final NpcDialogue model = new NpcDialogue(NpcDialogue.HOLD_MS);
    private final NpcTalk talk = new NpcTalk();
    private final Supplier<HudHost> hud;
    private final BooleanSupplier onSkyblock;
    private final Supplier<Optional<String>> island;
    private final Supplier<Values> values;
    private final AlphaPainter alpha = new AlphaPainter();
    private final MinecraftTextMeasurer measurer = new MinecraftTextMeasurer();
    private ChatClassifier classifier;
    private Settings settings;
    private KeyMapping nextKey;
    private final PressOnce nextOnce = new PressOnce();
    /** Off after too many faults. */
    private boolean active = true;
    /** Whether the player wants NPCs' words in the box; answers show without it. */
    private boolean words;
    private Picker picker;
    /** The question whose answers show, and the last one the player left without an answer. */
    private long asked = -1, left = -1;
    private String askedBy = "";
    /** The number keys pick; false for a call or question the player did not start. */
    private boolean numbers;

    /** Gives one answer of the question on screen. */
    public interface Picker {
        /** One press of the number key beside a choice. False when it did nothing: the key is the hotbar's then. */
        boolean key(int choice);

        void click(int choice);
    }
    private final DialogueView.Page page = new DialogueView.Page();
    private NpcHeard heard;
    private double clock;
    /** Where the player stood when the box opened. */
    private Vec3 openedFrom = Vec3.ZERO;
    private long lastNanos = System.nanoTime();
    private long ticks;
    private long hurtAt = Long.MIN_VALUE / 2;
    /** Space held since before the box opened: that press is the player's jump, not a skip. */
    private boolean jumpHeldAtOpen;
    private boolean wasOpen;
    private String portraitFor;
    /** The NPC's player entity in the world, while it is loaded; its own pose, armour and items show. */
    private WeakReference<AbstractClientPlayer> portraitEntity = new WeakReference<>(null);
    /**
     * The stand-in when no entity is found: the skin this NPC is known to wear (seen before, or in
     * the bundled table), and until that has loaded, or for somebody unknown, a default one.
     */
    private AvatarRenderState fallback;
    private CompletableFuture<Optional<PlayerSkin>> knownSkin;
    private boolean knownSkinShown;
    /** Whether the skin the entity wears has been noted for this speaker. */
    private boolean skinNoted;
    private final NpcSkins skins = NpcSkins.bundled();
    private NpcSkinMemory seenSkins;
    private String fallbackFor;
    private boolean portraitFound;
    private long portraitTick;
    private long frames;
    /** The bust's idle life, one per speaker (round 7), and the line it last reacted to. */
    private PortraitIdle idle;
    private String idleFor;
    private int idleLine;
    private final Quaternionf bustCamera = new Quaternionf();
    private final Quaternionf bustRotation = new Quaternionf();
    private final Vector3f bustTranslation = new Vector3f();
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

    /** Where the skins of NPCs met in the game are kept (ids only, a local file). */
    public void setSkinMemory(NpcSkinMemory memory) {
        seenSkins = memory;
    }

    /** Where what NPCs have said is kept (a local file). */
    public void setHeard(NpcHeard memory) {
        heard = memory;
    }

    /** The feature in the Appearance module: its switch turns the whole box off (plain chat). */
    public FeatureDescriptor feature() {
        Feature feature = context -> {
            settings = context.service(Settings.class);
            words = true;
            context.own(() -> {
                words = false;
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
        // Whatever screen opens, the player is busy with it: the box goes and does not come back after it.
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!active) {
                return;
            }
            // Id 0 is the player's own inventory (also the creative one): that is not the NPC's menu.
            if (screen instanceof AbstractContainerScreen<?> menu && menu.getMenu().containerId != 0) {
                model.menuOpened(clock);
            }
            if (!(screen instanceof ChatScreen && model.asking())) {
                model.stepAside(clock);
                talk.over();
            }
        });
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
            if (active && player == Minecraft.getInstance().player && model.open() && !unasked()) {
                stepAside();
            }
            return InteractionResult.PASS;
        });
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> clicked(player, entity, true));
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> clicked(player, entity, false));
        // Last: the box is the one thing in front while an NPC talks (over chat and the sidebar).
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("skyblockultimate", "npc_dialogue"), this::draw);
        // Our menus and the tab list cover the hotbar area: those parts step aside then. A wrapper, so
        // another mod's replacement of the same part keeps working; if it fails, they just draw.
        for (Identifier part : BOTTOM_PARTS) {
            try {
                HudElementRegistry.replaceElement(part, vanilla -> new HudElement() {
                    @Override
                    public void update(DeltaTracker delta) {
                        vanilla.update(delta);
                    }

                    @Override
                    public void extractRenderState(GuiGraphicsExtractor graphics) {
                        if (!VanillaMenus.coversHotbar() && !underTabList(part)) {
                            vanilla.extractRenderState(graphics);
                        }
                    }
                });
            } catch (RuntimeException e) {
                LOG.warn("Skyblock Ultimate: {} cannot step aside for menus and the tab list", part, e);
            }
        }
        // Under a see-through tab list the crosshair lies between its words.
        try {
            HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, vanilla -> new HudElement() {
                @Override
                public void update(DeltaTracker delta) {
                    vanilla.update(delta);
                }

                @Override
                public void extractRenderState(GuiGraphicsExtractor graphics) {
                    if (!TabListStyle.covers(new Rect(graphics.guiWidth() / 2f - 5, graphics.guiHeight() / 2f - 5, 10, 10))) {
                        vanilla.extractRenderState(graphics);
                    }
                }
            });
        } catch (RuntimeException e) {
            LOG.warn("Skyblock Ultimate: the crosshair stays under the tab list", e);
        }
        // The chat stands beside the hotbar or over the health bar, and leaves under a tab list that would cover it.
        try {
            HudElementRegistry.replaceElement(VanillaHudElements.CHAT, vanilla -> new HudElement() {
                @Override
                public void update(DeltaTracker delta) {
                    vanilla.update(delta);
                }

                @Override
                public void extractRenderState(GuiGraphicsExtractor graphics) {
                    // Under an open tab list two texts would lie on each other up to a full HD screen at the largest
                    // GUI scale.
                    int height = graphics.guiHeight();
                    if (TabListStyle.open() && (height < ROOM_FOR_LIST
                            || TabListStyle.covers(ChatStyle.closedPlace(graphics.guiWidth(), height)))
                            || DebugView.coversChat(graphics.guiWidth(), height)) {
                        return;
                    }
                    float lift = closedChatLift(graphics.guiWidth());
                    float side = ChatBacking.inset();
                    if (lift == 0 && side == 0) {
                        vanilla.extractRenderState(graphics);
                        return;
                    }
                    var pose = graphics.pose();
                    pose.pushMatrix();
                    pose.translate(side, -lift);
                    try {
                        vanilla.extractRenderState(graphics);
                    } finally {
                        pose.popMatrix();
                    }
                }
            });
        } catch (RuntimeException e) {
            LOG.warn("Skyblock Ultimate: the chat stays at the game's own place", e);
        }
    }

    /** The tab list is see-through: bars it would half cover leave, as our cards do, and so does a line of text under it. */
    private static boolean underTabList(Identifier part) {
        return TabListStyle.coversBars() || part.equals(VanillaHudElements.HELD_ITEM_TOOLTIP) && TabListStyle.covers(VanillaElement.HELD_ITEM_NAME)
                || part.equals(VanillaHudElements.OVERLAY_MESSAGE) && TabListStyle.covers(VanillaElement.ACTION_BAR);
    }

    /** How far up the chat is drawn now, for the health bar, in GUI pixels; below 0 beside the hotbar. */
    public static float closedChatLift(int guiWidth) {
        float down = ChatStyle.drop(guiWidth);
        return down == 0 ? StatBars.chatClearance(guiWidth) : -down;
    }

    /** Over the hotbar, or from the top of the screen where the chat leaves no room there. */
    private DialogueView.Screen screen = DialogueView.Screen.overHotbar(427, 240, 1);

    private void findPlace(int guiWidth, int guiHeight) {
        HudHost host = hud.get();
        var places = host == null ? java.util.Map.<VanillaElement, Rect>of() : host.places(guiWidth, guiHeight);
        Rect bars = places.get(VanillaElement.BOSS_BAR), board = places.get(VanillaElement.SIDEBAR);
        boolean chat = Minecraft.getInstance().options.chatVisibility().get() != ChatVisiblity.HIDDEN;
        screen = DialogueView.Screen.of(guiWidth, guiHeight, Sizes.of(Sizes.NPC_DIALOGUE), chat ? ChatStyle.reach() : 0,
                bars == null ? 0 : bars.bottom(), board == null || board.x() < guiWidth / 2f ? 0 : board.x());
    }

    /** Whether the dialogue box is on screen now. */
    public static boolean showing() {
        NpcDialogueHost host = instance;
        if (host == null || !host.active || host.covered(Minecraft.getInstance())) {
            return false;
        }
        return host.model.open() || host.fade() > 0;
    }

    /** The box, its portrait and name while it is on screen, in GUI pixels; null otherwise. */
    public static Rect place(int guiWidth, int guiHeight) {
        if (!showing()) {
            return null;
        }
        var screen = instance.screen;
        return screen.real(DialogueView.Layout.of(screen.width(), screen.height(), screen.place(), instance.page).all());
    }

    /** A screen has the player's attention. With the chat open they can click an answer. */
    private boolean covered(Minecraft client) {
        return client.gui.screen() != null && !(client.gui.screen() instanceof ChatScreen && model.asking());
    }

    /** Answers to a call, or to somebody the player did not speak to: no walk or fight ends those. */
    private boolean unasked() {
        return model.asking() && !numbers;
    }

    public void setPicker(Picker picker) {
        this.picker = picker;
    }

    /**
     * Once per tick after {@link #tick}: the question the game asks the player now, or null. Its answers show when a key
     * gives one of them. A question that comes during a menu waits for its end.
     *
     * @return whether the player can see the answers now
     */
    public boolean ask(PromptRegistry.Asked question) {
        Minecraft client = Minecraft.getInstance();
        if (question == null || !active || client.player == null) {
            if (asked >= 0) {
                model.answered(clock);
                asked = -1;
            }
            return false;
        }
        if (question.id() == left) {
            return false;
        }
        boolean fresh = question.id() != asked;
        if (!fresh && !model.asking()) {
            left = asked; // they closed it or do something else
            asked = -1;
            return false;
        }
        String who = question.question().speaker();
        if (fresh) {
            if (client.gui.screen() != null || fighting(Islands.id(island.get().orElse("")))) {
                return false;
            }
            numbers = question.question().numbers() && talk.with(who, clock);
        }
        List<NpcDialogue.Answer> rows = rows(client, question);
        if (fresh || !who.equals(askedBy)) {
            if (rows.stream().allMatch(row -> row.key().isEmpty())) {
                return false; // no key gives an answer: the line in chat has them all
            }
            asked = question.id();
            askedBy = who;
            openedFrom = client.player.position();
            model.ask(who.isEmpty() ? "Your answer" : who, GlossaryHook.plain(Glossary.Place.NPC, question.question().text()),
                    rows, clock);
            findPlace(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
        } else {
            model.answers(rows);
        }
        return !covered(client) && !client.gui.hud.isHidden();
    }

    private List<NpcDialogue.Answer> rows(Minecraft client, PromptRegistry.Asked asked) {
        var rows = new ArrayList<NpcDialogue.Answer>();
        var question = asked.question();
        for (int i = 0; i < question.choices().size(); i++) {
            String label = question.choices().get(i), key = "";
            if (asked.can().get(i)) {
                KeyMapping slot = numbers && keyHookApplied && i < 9 ? client.options.keyHotbarSlots[i] : null;
                key = slot != null && !slot.isUnbound() ? slot.getTranslatedKeyMessage().getString()
                        : label.equals(question.yes()) ? asked.yesKey() : label.equals(question.no()) ? asked.noKey() : "";
            }
            rows.add(new NpcDialogue.Answer(key, label, asked.armed() == i));
        }
        return rows;
    }

    /** The answer at this place of the screen, or -1. */
    private int answerAt(double x, double y) {
        if (!showing() || !model.asking()) {
            return -1;
        }
        var places = answerPlaces();
        for (int i = 0; i < places.size(); i++) {
            Rect at = places.get(i);
            if (x >= at.x() - 2 && x < at.right() - 2 && y >= at.y() && y < at.bottom()) {
                return i;
            }
        }
        return -1;
    }

    /** Where the answers stand, in GUI pixels. */
    public List<Rect> answerPlaces() {
        return DialogueView.answers(DialogueView.Layout.of(screen.width(), screen.height(), screen.place(), page),
                model.answers(), measurer).stream().map(screen::real).toList();
    }

    /** A left click with the chat open. Returns whether it was on an answer. */
    public static boolean click(double x, double y) {
        NpcDialogueHost host = instance;
        int choice = host == null || host.picker == null ? -1 : host.answerAt(x, y);
        if (choice < 0) {
            return false;
        }
        host.picker.click(choice);
        return true;
    }

    /** 0..1: how far the box has faded in (or is left while it fades out). */
    private float fade() {
        if (model.open()) {
            return (float) Math.min(1, (clock - model.openedAt()) / FADE_MS);
        }
        if (model.text().isEmpty()) {
            return 0;
        }
        return (float) Math.max(0, 1 - (clock - model.closedAt()) / FADE_MS);
    }

    /** One chat line as it arrives; NPC lines open or continue the box. Returns whether it showed. */
    public boolean onChat(String text) {
        if (!active || classifier == null || !onSkyblock.getAsBoolean()) {
            return false;
        }
        try {
            if (classifier.rings(text)) {
                talk.rang(clock);
                return false;
            }
            Optional<ChatClassifier.NpcLine> npc = classifier.npc(text);
            if (npc.isEmpty()) {
                return false;
            }
            if (Minecraft.getInstance().gui.screen() != null) {
                // Read in chat, or beside a menu that matters more. The rest of this talk stays there too.
                model.stepAside(clock);
                talk.over();
                return false;
            }
            String who = npc.get().name(), said = npc.get().text();
            String where = Islands.id(island.get().orElse(""));
            if (fighting(where) || !talk.hears(who, said, model.open() && who.equals(model.speaker()), where, clock)) {
                return false;
            }
            if (!words || settings != null && !settings.get(Appearance.SURFACE_NPC_DIALOGUE)) {
                return false; // Classic, or switched off: the NPC's lines stay in chat
            }
            if (heard != null && heard.knows(who, said) && settings != null && !settings.get(AGAIN)) {
                return false;
            }
            return model.offer(who, said, GlossaryHook.plain(Glossary.Place.NPC, said), clock);
        } catch (RuntimeException e) {
            fail(e);
            return false;
        }
    }

    private boolean fighting(String island) {
        return island.equals("dungeon") || island.equals("kuudras_hollow") || InFight.now(values.get());
    }

    /** The player is busy with something else: the box goes, and the rest of this talk stays in chat. */
    private void stepAside() {
        model.stepAside(clock);
        talk.reset();
    }

    /** Somebody was clicked. Their name tag is only looked for when an NPC speaks. */
    private InteractionResult clicked(Player player, Entity entity, boolean use) {
        if (active && player == Minecraft.getInstance().player
                && !(entity instanceof AbstractClientPlayer && isRealPlayer(entity))) {
            var who = new WeakReference<>(entity);
            if (!use && model.open() && !unasked() && !names(entity).stream().anyMatch(name -> name.contains(model.speaker()))) {
                stepAside(); // a fight
            }
            talk.clicked(() -> names(who.get()), use, clock);
        }
        return InteractionResult.PASS;
    }

    /** The names on and over somebody: Hypixel's NPCs carry theirs on a hologram above a nameless player model. */
    private static List<String> names(Entity entity) {
        var names = new ArrayList<String>();
        if (entity == null) {
            return names;
        }
        names.add(plain(entity.getName().getString()));
        for (Entity near : entity.level().getEntities(entity, entity.getBoundingBox().inflate(0.8, 1.5, 0.8), Entity::hasCustomName)) {
            names.add(plain(near.getCustomName().getString()));
        }
        return names;
    }

    /** The player answered a prompt of the game in chat, by a click or our key. */
    public static void answered() {
        NpcDialogueHost host = instance;
        if (host != null && host.active) {
            host.talk.answered(host.clock);
        }
    }

    /** Once per client tick: the dialogue clock, the closing key, damage, walking off and the jump key. */
    public void tick(Minecraft client) {
        long nanos = System.nanoTime();
        double delta = (nanos - lastNanos) / 1e6;
        lastNanos = nanos;
        ticks++;
        // Read before anything returns: Enter still held from sending a chat line is not a press.
        boolean clicked = false;
        while (nextKey != null && nextKey.consumeClick()) {
            clicked = true;
        }
        boolean next = nextKey != null
                && nextOnce.fresh(clicked, client.gui.screen() != null, () -> PressOnce.down(nextKey));
        if (!active) {
            return;
        }
        clock += Math.min(delta, 250);
        if (!onSkyblock.getAsBoolean() && model.open()) {
            model.reset();
            talk.reset();
        }
        List<String> read = model.takeHeard();
        if (heard != null && !read.isEmpty()) {
            heard.remember(model.speaker(), read);
        }
        LocalPlayer player = client.player;
        if (player == null || covered(client)) {
            return; // no key is read while a screen is open
        }
        model.setInstant(hud.get() != null && hud.get().clock().reducedMotion());
        if (model.open()) {
            findPlace(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
            model.setRoom(DialogueView.room(screen.width(), measurer, page));
        }
        boolean hurt = player.hurtTime > 0;
        if (hurt) {
            hurtAt = ticks;
        }
        if (model.open() && !unasked() && (hurt || player.position().distanceToSqr(openedFrom) > WALKED_OFF * WALKED_OFF
                || InFight.now(values.get()))) {
            stepAside();
        }
        if (next) {
            advance();
        }
        model.tick(clock);
        boolean open = model.open();
        if (open && !wasOpen) {
            findPlace(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight());
            jumpHeldAtOpen = client.options.keyJump.isDown();
            openedFrom = player.position();
        }
        if (!client.options.keyJump.isDown()) {
            jumpHeldAtOpen = false;
        }
        wasOpen = open;
    }

    /** The key: closes the box, and with it the talk; a text too long for the box shows its next part first. */
    private void advance() {
        if (model.advance(clock) == NpcDialogue.Step.CLOSED) {
            talk.over();
        }
    }

    /**
     * A key press with no screen open, from the key hook. Returns true when the box took it:
     * Escape closes the dialogue, a number gives the answer beside it; Space closes too when the player turned that on and it is safe.
     */
    public static boolean onKey(KeyEvent event, boolean jumpKey) {
        int key = event.key();
        NpcDialogueHost host = instance;
        if (host == null || !host.active || !host.model.open()) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.gui.screen() != null) {
            return false;
        }
        if (key == InputConstants.KEY_ESCAPE) {
            host.talk.over();
            return host.model.close(host.clock);
        }
        if (host.model.asking() && host.numbers && host.picker != null
                && !InputConstants.isKeyDown(InputConstants.KEY_F3)) {
            var answers = host.model.answers();
            for (int i = 0; i < Math.min(9, answers.size()); i++) {
                if (!answers.get(i).key().isEmpty() && client.options.keyHotbarSlots[i].matches(event)) {
                    return host.picker.key(i);
                }
            }
        }
        if (jumpKey && host.spaceAllowed(client)) {
            host.advance();
            return true;
        }
        return false;
    }

    /** Whether Space may close the box (the guards from #179, rule 5); otherwise it jumps. */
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
        return !fighting(Islands.id(island.get().orElse(""))) && values.get().get(Id.of("slayer.boss")).isEmpty();
    }

    public static void keyHookApplied() {
        keyHookApplied = true;
    }

    private void draw(GuiGraphicsExtractor graphics) {
        HudHost host = hud.get();
        Minecraft client = Minecraft.getInstance();
        if (!active || host == null || covered(client)) {
            return;
        }
        float fade = fade();
        if (fade <= 0) {
            return;
        }
        boolean motion = !host.clock().reducedMotion();
        // The box rises into place as it opens (ease out), and sinks a little as it leaves.
        float rise = motion ? RISE * (1 - fade) * (1 - fade) : 0;
        DialogueView.Layout layout;
        try {
            var painter = host.painter().begin(graphics);
            page.hover(client.gui.screen() == null ? -1 : answerAt(
                    client.mouseHandler.getScaledXPos(client.getWindow()), client.mouseHandler.getScaledYPos(client.getWindow())));
            String key = nextKey == null ? "Enter" : nextKey.getTranslatedKeyMessage().getString();
            var faded = alpha.wrap(painter, fade);
            faded.pushTransform(0, screen.down() + rise, screen.size());
            double now = clock + Math.min((System.nanoTime() - lastNanos) / 1e6, 50);
            layout = DialogueView.paint(faded, host.runtime().theme(), measurer, model, page,
                    screen.width(), screen.height(), screen.place(), key, now, motion);
            faded.popTransform();
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return;
        } finally {
            host.painter().end();
        }
        try {
            if (fade > AlphaPainter.ITEM_THRESHOLD) {
                bust(graphics, client, layout, rise, motion);
                var painter = host.painter().begin(graphics);
                try {
                    var faded = alpha.wrap(painter, fade);
                    faded.pushTransform(0, screen.down() + rise, screen.size());
                    DialogueView.paintPortraitOverlay(faded, host.runtime().theme(), layout);
                    faded.popTransform();
                } finally {
                    host.painter().end();
                }
            }
            frames++;
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    /**
     * The NPC's 3D model in the portrait well, cropped to head and upper body: the game's own
     * entity-in-GUI rendering (as the inventory's player preview), clipped to the well. The body
     * turns a little toward the text, the head drifts and the bust breathes.
     */
    private void bust(GuiGraphicsExtractor graphics, Minecraft client, DialogueView.Layout layout, float rise,
            boolean motion) {
        EntityRenderState state = portraitState(client);
        if (state == null) {
            return;
        }
        PortraitIdle pose = idle(motion);
        if (state instanceof LivingEntityRenderState living) {
            // Toward the text on the right: as the inventory preview turns toward a mouse there.
            living.bodyRot = 180 - pose.bodyYaw();
            living.yRot = -pose.headYaw();
            living.xRot = pose.headPitch();
            // The arms: the walk swing at phase 0 puts the right arm back by the speed (radians)
            // and the left forward, so a small signed speed is an arm sway; the legs are faded out.
            living.walkAnimationPos = 0;
            living.walkAnimationSpeed = pose.arm() * Mth.DEG_TO_RAD;
            living.ageInTicks *= 0.5f; // the game's own idle arm sway, at half its pace
            living.hasRedOverlay = false;
            living.deathTime = 0;
            living.pose = Pose.STANDING;
            living.isUpsideDown = false;
        }
        state.nameTag = null;
        state.scoreText = null;
        state.outlineColor = 0;
        state.displayFireAnimation = false;
        state.shadowPieces.clear();
        var p = screen.real(layout.portrait());
        int x0 = Math.round(p.x());
        int y0 = Math.round(p.y() + rise);
        if (state instanceof HumanoidRenderState humanoid) {
            humanoid.speedValue = 1;
        }
        // The lean rolls the whole bust about its feet: a weight shift, a tilt toward a thought.
        bustCamera.identity();
        bustRotation.identity().rotateZ((float) Math.PI + pose.lean() * Mth.DEG_TO_RAD);
        bustTranslation.set(0, BUST_CENTRE + pose.lift(), 0);
        graphics.entity(state, BUST_SCALE * screen.size(), bustTranslation, bustRotation, bustCamera, x0, y0,
                x0 + Math.round(p.width()), y0 + Math.round(p.height()));
    }

    /**
     * The idle pose for this frame: one {@link PortraitIdle} per speaker, seeded by the name so
     * each NPC keeps its own rhythm, reacting when a new line starts. The clock moves per tick, so
     * the frame's time adds the time since the last tick: the motion is smooth at any frame rate.
     */
    private PortraitIdle idle(boolean motion) {
        double now = clock + Math.min((System.nanoTime() - lastNanos) / 1e6, 250);
        String speaker = model.speaker();
        if (idle == null || !speaker.equals(idleFor)) {
            idle = new PortraitIdle(PortraitIdle.seedFor(speaker));
            idleFor = speaker;
            idleLine = 0;
        }
        if (model.count() != idleLine) {
            idleLine = model.count();
            if (motion) {
                idle.react(now);
            }
        }
        idle.update(now, motion);
        return idle;
    }

    /**
     * The render state of the speaking NPC: its player entity when loaded (re-read every frame, so
     * its arms sway and it wears what it wears), else the skin it is known to wear, without armour
     * or items, else a default skin chosen by the name.
     */
    private EntityRenderState portraitState(Minecraft client) {
        String speaker = model.speaker();
        if (!speaker.equals(portraitFor) || (!portraitFound && ticks - portraitTick >= 20)
                || (portraitFound && !alive(portraitEntity.get(), client))) {
            portraitFor = speaker;
            portraitTick = ticks;
            Optional<AbstractClientPlayer> found = find(client, speaker);
            portraitFound = found.isPresent();
            portraitEntity = new WeakReference<>(found.orElse(null));
            String who = inRift() ? speaker + " in the Rift" : speaker; // the Rift may have its own version
            if (!who.equals(fallbackFor)) {
                fallbackFor = who;
                fallback = null;
                skinNoted = false;
            }
        }
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        AbstractClientPlayer entity = portraitEntity.get();
        if (portraitFound && alive(entity, client)) {
            note(speaker, entity);
            EntityRenderState state = client.getEntityRenderDispatcher().extractEntity(entity, partial);
            if (state instanceof LivingEntityRenderState living && living.scale > 0) {
                living.boundingBoxWidth /= living.scale;
                living.boundingBoxHeight /= living.scale;
                living.eyeHeight /= living.scale;
                living.scale = 1;
            }
            return state;
        }
        if (fallback == null) {
            fallback = standIn(speaker);
            knownSkinShown = false;
            knownSkin = known(speaker).map(skin -> NpcSkinLoader.load(client, skin)).orElse(null);
        }
        if (knownSkin != null && knownSkin.isDone()) {
            knownSkin.getNow(Optional.empty()).ifPresent(skin -> {
                fallback.skin = skin;
                knownSkinShown = true;
            });
            knownSkin = null;
        }
        fallback.ageInTicks = ticks + partial; // set anew each frame, as the pose slows it down
        return fallback;
    }

    private boolean inRift() {
        return "the_rift".equals(Islands.id(island.get().orElse("")));
    }

    /** The skin this NPC wore when last seen, else the one in the table. */
    private Optional<NpcSkins.Skin> known(String speaker) {
        boolean rift = inRift();
        Optional<NpcSkins.Skin> seen = seenSkins == null ? Optional.empty() : seenSkins.find(speaker, rift);
        return seen.isPresent() ? seen : skins.find(speaker, rift);
    }

    /** Remembers the skin the speaking NPC wears, once its picture's address is known. */
    private void note(String speaker, AbstractClientPlayer entity) {
        if (skinNoted || seenSkins == null || isRealPlayer(entity)) {
            return;
        }
        PlayerSkin skin = entity.getSkin();
        if (skin.body() instanceof ClientAsset.DownloadedTexture picture) {
            skinNoted = true;
            fallback = null; // once they are out of sight, the stand-in wears this skin
            NpcSkins.Skin.ofUrl(picture.url(), skin.model() == PlayerModelType.SLIM)
                    .ifPresent(known -> seenSkins.remember(speaker, inRift(), known));
        }
    }

    /** Accounts have random (version 4) ids; the player models servers make for NPCs do not. */
    private static boolean isRealPlayer(Entity entity) {
        return entity.getUUID().version() == 4;
    }

    private static boolean alive(Entity entity, Minecraft client) {
        return entity != null && !entity.isRemoved() && entity.level() == client.level;
    }

    /** A player model in a default skin chosen by the name, for an NPC whose entity is not loaded. */
    static AvatarRenderState standIn(String speaker) {
        PlayerSkin skin = DefaultPlayerSkin.get(
                UUID.nameUUIDFromBytes(("sbu-npc:" + speaker).getBytes(StandardCharsets.UTF_8)));
        AvatarRenderState state = new AvatarRenderState();
        state.skin = skin;
        state.boundingBoxWidth = 0.6f;
        state.boundingBoxHeight = 1.8f;
        state.eyeHeight = 1.62f;
        state.scale = 1;
        state.ageScale = 1;
        state.lightCoords = 0xF000F0;
        state.pose = Pose.STANDING;
        state.showHat = true;
        state.showJacket = true;
        state.showLeftPants = true;
        state.showRightPants = true;
        state.showLeftSleeve = true;
        state.showRightSleeve = true;
        return state;
    }

    /**
     * The speaking NPC's player entity: a loaded player of that name, or the player entity standing
     * at a name tag (Hypixel NPCs carry their name on a hologram above a nameless player model).
     * Never another player, whatever their name and however close to the NPC they stand.
     */
    static Optional<AbstractClientPlayer> find(Minecraft client, String speaker) {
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
            if (entity instanceof AbstractClientPlayer player && !isRealPlayer(player)
                    && speaker.equals(plain(player.getName().getString()))) {
                return Optional.of(player);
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
            if (entity instanceof AbstractClientPlayer player && entity != me && !isRealPlayer(player)) {
                double dx = entity.getX() - tag.getX();
                double dz = entity.getZ() - tag.getZ();
                double d = dx * dx + dz * dz;
                if (d < best) {
                    best = d;
                    nearest = player;
                }
            }
        }
        return Optional.ofNullable(nearest);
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

    /** As if the player had just clicked the NPC of this name. */
    public void talkTo(String name) {
        talk.clicked(() -> List.of(name), true, clock);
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

    /** Whether the portrait shows the skin the NPC is known to wear, loaded from its id. */
    public boolean knownSkinShown() {
        return !portraitFound && knownSkinShown && fallback != null && model.speaker().equals(portraitFor);
    }

    public static boolean keyHookWorks() {
        return keyHookApplied;
    }

    public String status() {
        return (active && words ? "on" : "off") + ", key hook " + (keyHookApplied ? "applied" : "missing") + ", "
                + (model.open() ? model.speaker() + " " + model.count() + " lines" : "closed")
                + ", skins " + skins.size() + " known, " + (seenSkins == null ? 0 : seenSkins.size()) + " seen"
                + (idle == null ? "" : ", idle " + idle.played() + " motions, " + idle.distinct() + " distinct");
    }
}
