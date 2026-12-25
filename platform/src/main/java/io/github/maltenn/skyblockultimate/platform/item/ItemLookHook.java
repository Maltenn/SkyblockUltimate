package io.github.maltenn.skyblockultimate.platform.item;

import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Glint;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Look;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Surface;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.core.item.ItemLookRegistry;
import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import io.github.maltenn.skyblockultimate.platform.ui.MinecraftPainter;
import io.github.maltenn.skyblockultimate.platform.ui.PackPictures;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.Stream;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Only the top-level model resolver and displayed text receive substitutes. */
public final class ItemLookHook {
    public interface Applied {}
    public interface AvatarApplied {}
    private static ItemLookHook installed;
    private ArmorPictures armor;
    private final BooleanSupplier reducedMotion;
    private static long chestDraws, headDraws;
    private final ItemLookRegistry looks;
    private final ItemBridge bridge;
    private final Supplier<ItemCatalog> catalog;
    private final BooleanSupplier streaming;
    private final LinkedHashMap<ItemStack, Picture> pictures = new LinkedHashMap<>(64, .75f, true);
    private record Picture(Look look, ItemCatalog catalog, Object packs, ItemStack original, ItemStack drawn) {}
    private static long hand, hotbar, inventory;

    private ItemLookHook(ItemLookRegistry looks, ItemBridge bridge, Supplier<ItemCatalog> catalog,
                         BooleanSupplier streaming, BooleanSupplier reducedMotion) {
        this.looks = looks;
        this.reducedMotion = reducedMotion;
        this.bridge = bridge;
        this.catalog = catalog;
        this.streaming = streaming;
    }

    public static void install(ItemLookRegistry looks, ItemBridge bridge, Supplier<ItemCatalog> catalog,
                               BooleanSupplier streaming, BooleanSupplier reducedMotion) {
        if (!Applied.class.isAssignableFrom(ItemModelResolver.class)) return;
        var hook = new ItemLookHook(looks, bridge, catalog, streaming, reducedMotion);
        looks.install(Minecraft.getInstance().getUser().getProfileId(),
                id -> !hook.model(id).isEmpty(), hook::suggest);
        installed = hook;
        armorCatalog(catalog);
    }

    public static void armorCatalog(Supplier<ItemCatalog> catalog) {
        if (installed == null || !AvatarApplied.class.isAssignableFrom(AvatarRenderer.class)) return;
        installed.armor = new ArmorPictures(installed.bridge, catalog);
        installed.looks.installArmor(installed.armor);
    }

    private ItemStack model(String id) {
        Identifier key = Identifier.tryParse(id.toLowerCase(Locale.ROOT));
        if (key != null && key.getNamespace().equals("minecraft")) {
            var vanilla = BuiltInRegistries.ITEM.getOptional(key).orElse(Items.AIR);
            if (vanilla != Items.AIR) return new ItemStack(vanilla);
        }
        return catalog.get().appearance(id).map(MinecraftPainter::build).map(stack -> PackPictures.tag(stack, id))
                .orElse(ItemStack.EMPTY);
    }

    private List<String> suggest(String prefix) {
        String start = prefix.toLowerCase(Locale.ROOT);
        var vanilla = BuiltInRegistries.ITEM.keySet().stream()
                .filter(id -> id.getNamespace().equals("minecraft"))
                .map(id -> start.contains(":") ? id.toString() : id.getPath());
        return Stream.concat(vanilla, catalog.get().names().keySet().stream())
                .filter(id -> id.regionMatches(true, 0, start, 0, start.length()))
                .filter(looks::drawable).limit(40).toList();
    }

    public static boolean empty() {
        return installed == null || installed.looks.empty();
    }

    static boolean allowed(boolean ownMenu, boolean containerScreen, boolean inventoryScreen) {
        return ownMenu && (!containerScreen || inventoryScreen);
    }

    private Look lookup(ItemStack stack) {
        var client = Minecraft.getInstance();
        if (!client.isSameThread() || client.player == null) return null;
        // Even a new or unrecognised shop must show the truth, including during open/close.
        var screen = client.gui.screen();
        if (!allowed(client.player.containerMenu == client.player.inventoryMenu,
                screen instanceof AbstractContainerScreen<?>, screen instanceof InventoryScreen)) return null;
        var item = bridge.read(stack).orElse(null);
        return item == null ? null : looks.find(item.uuid().orElse(null));
    }

    public static ItemStack picture(ItemStack stack, ItemDisplayContext context) {
        if (empty()) return stack;
        try {
            if (context != ItemDisplayContext.GUI && !context.firstPerson()
                    && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                    && context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return stack;
            Look look = installed.lookup(stack);
            if (look == null || look.model().isEmpty() && look.glint() == Glint.NORMAL && !look.hasArmor()) return stack;
            ItemStack drawn = installed.draw(stack, look);
            if (drawn != stack) {
                if (context.firstPerson()) hand++;
                else if (context == ItemDisplayContext.GUI) {
                    if (Minecraft.getInstance().gui.screen() instanceof InventoryScreen) inventory++;
                    else hotbar++;
                }
            }
            return drawn;
        } catch (RuntimeException | LinkageError e) {
            return stack;
        }
    }

    private ItemStack draw(ItemStack stack, Look look) {
        if (armor != null && look.hasArmor() && look.model().isEmpty()) return armor.draw(stack, look, time());
        var cached = pictures.get(stack);
        var current = catalog.get();
        Object packs = PackPictures.packs();
        if (cached != null && cached.look == look && cached.catalog == current && cached.packs == packs
                && ItemStack.matches(stack, cached.original)) return cached.drawn;
        ItemStack drawn = look.model().isEmpty() ? stack.copy() : model(look.model());
        if (drawn.isEmpty()) return stack;
        drawn.setCount(stack.getCount());
        drawn.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,
                look.glint() == Glint.NORMAL ? stack.hasFoil() : look.glint() == Glint.ON);
        pictures.put(stack, new Picture(look, current, packs, stack.copy(), drawn));
        if (pictures.size() > 128) pictures.pollFirstEntry();
        return drawn;
    }

    private long time() {
        return reducedMotion.getAsBoolean() ? 0 : System.currentTimeMillis();
    }

    /** At the end of extraction, before either armor or skull layer consumes the state. */
    public static void worn(Avatar player, AvatarRenderState state) {
        if (installed == null || !installed.looks.armorActive() || player == null
                || player != Minecraft.getInstance().player) return;
        try {
            var hook = installed;
            long now = hook.time();
            var head = hook.piece(player, EquipmentSlot.HEAD, state.headEquipment, now);
            var chest = hook.piece(player, EquipmentSlot.CHEST, state.chestEquipment, now);
            var legs = hook.piece(player, EquipmentSlot.LEGS, state.legsEquipment, now);
            var feet = hook.piece(player, EquipmentSlot.FEET, state.feetEquipment, now);
            if (head != state.headEquipment && head.is(Items.PLAYER_HEAD) && head.has(DataComponents.PROFILE)) {
                state.headItem.clear();
                state.wornHeadType = SkullBlock.Types.PLAYER;
                state.wornHeadProfile = head.get(DataComponents.PROFILE);
                state.headEquipment = ItemStack.EMPTY;
                headDraws++;
            } else {
                state.headEquipment = head;
            }
            if (chest != state.chestEquipment && chest.has(DataComponents.DYED_COLOR)
                    && chest.has(DataComponents.TRIM)) chestDraws++;
            state.chestEquipment = chest;
            state.legsEquipment = legs;
            state.feetEquipment = feet;
        } catch (RuntimeException | LinkageError unavailable) {
            // Leave vanilla extraction intact if equipment or registries are unavailable.
        }
    }

    private ItemStack piece(Avatar player, EquipmentSlot slot, ItemStack original, long now) {
        ItemStack real = player.getItemBySlot(slot);
        if (real.isEmpty()) return original;
        Look look = lookup(real);
        if (look == null || !look.hasArmor()) return original;
        ItemStack result = armor.draw(real, look, now);
        if (original.isEmpty() && !result.is(Items.PLAYER_HEAD)) return original;
        return result;
    }

    public static long chestDraws() { return chestDraws; }
    public static long headDraws() { return headDraws; }

    public static Component name(ItemStack stack, Component original) {
        if (empty()) return original;
        try {
            Look look = installed.lookup(stack);
            if (look == null || look.name().isEmpty() || installed.streaming.getAsBoolean()) return original;
            var color = original.getStyle().getColor();
            int fallback = installed.bridge.read(stack).orElseThrow().rarity().map(Rarity::rgb)
                    .orElse(color == null ? 0xffffff : color.getValue());
            var text = Component.empty();
            for (var span : look.name()) {
                text.append(Component.literal(span.text()).withStyle(style -> style
                        .withColor(span.rgb() < 0 ? fallback : span.rgb()).withBold(span.bold())
                        .withItalic(span.italic()).withUnderlined(span.underline()).withStrikethrough(span.strike())));
            }
            return DisplayMaskHook.apply(Surface.COMMAND_OUTPUT, text);
        } catch (RuntimeException | LinkageError e) {
            return original;
        }
    }

    /** TooltipStyle keys the card by the displayed title. Only its display copy gets that title. */
    static ItemStack tooltip(ItemStack stack, List<Component> lines) {
        if (empty() || lines.isEmpty()) return stack;
        Component original = lines.getFirst();
        Component title = name(stack, original);
        if (title == original) return stack;
        var display = stack.copy();
        display.set(DataComponents.CUSTOM_NAME, title);
        lines.set(0, title.copy().withStyle(style -> style.withInsertion(TooltipStyle.OWN_NAME)));
        lines.add(1, Component.literal("Real: " + stack.getHoverName().getString()).withColor(0xaaaaaa));
        return display;
    }

    public static long handDraws() { return hand; }
    public static long hotbarDraws() { return hotbar; }
    public static long inventoryDraws() { return inventory; }
}
