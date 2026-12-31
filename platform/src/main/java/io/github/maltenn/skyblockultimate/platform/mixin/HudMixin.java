package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.platform.capture.DisplayMaskHook;
import io.github.maltenn.skyblockultimate.platform.capture.SidebarLinesHook;
import io.github.maltenn.skyblockultimate.platform.capture.TextRewriteHook;
import io.github.maltenn.skyblockultimate.platform.item.ItemHooks;
import io.github.maltenn.skyblockultimate.platform.render.HeadSizeHook;
import io.github.maltenn.skyblockultimate.platform.ui.HudHost;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ActionBarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.DebugView;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.HeldNameStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.HotbarSlab;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.SidebarStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.StatBars;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.StyledText;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TabListStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.VanillaStyle;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.XpBarHook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The scoreboard as our HUD card and the action bar's colours through the server colour table
 * (design-language.md 9.9 and 9.10; the action bar on our backing, issue #174). Optional: if either hook does not apply, the game draws it.
 */
@Mixin(Hud.class)
abstract class HudMixin implements ItemHooks.HotbarApplied, DisplayMaskHook.Sidebar {
    @WrapOperation(method = "extractSelectedItemName", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"),
            require = 0)
    private Component sbu$heldName(ItemStack stack, Operation<Component> original) {
        return io.github.maltenn.skyblockultimate.platform.item.ItemLookHook.name(stack, original.call(stack));
    }

    /** The held item's name in our font where the action bar is (the game places and fades it). */
    @WrapOperation(method = "extractSelectedItemName", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)V"),
            require = 0)
    private void sbu$heldNameFont(GuiGraphicsExtractor graphics, Font font, Component name, int x, int y, int width,
            int color, Operation<Void> original) {
        Component styled = HeldNameStyle.restyle(name);
        if (styled == name) {
            original.call(graphics, font, name, x, y, width, color);
            return;
        }
        int styledWidth = font.width(styled);
        original.call(graphics, font, styled, x + (width - styledWidth) / 2, y, styledWidth, color);
    }

    // Enclose both our cancellable HEAD and vanilla, including exceptions and early returns.
    @WrapMethod(method = "displayScoreboardSidebar", require = 0)
    private void sbu$scope(GuiGraphicsExtractor graphics, Objective objective, Operation<Void> original) {
        if (DisplayMaskHook.enabled() || TextRewriteHook.enabled(Place.SIDEBAR) || SidebarLinesHook.enabled()) {
            DisplayMaskHook.drawSidebar(() -> original.call(graphics, objective));
        } else original.call(graphics, objective);
    }

    /** The setup tour shows samples in place of the player's own HUD. */
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$staged(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (HudHost.staged()) {
            ci.cancel();
        }
    }

    /** The hotbar's own pictures as our block (round 17); everything drawn on it stays the game's. */
    @WrapOperation(method = "extractItemHotbar", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lnet/minecraft/client/gui/GuiPipeline;Lnet/minecraft/resources/Identifier;IIII)V"),
            require = 0)
    private void sbu$slab(GuiGraphicsExtractor graphics, GuiPipeline pipeline, Identifier sprite, int x, int y,
            int width, int height, Operation<Void> original) {
        if (!HotbarSlab.draw(graphics, sprite, x, y)) {
            original.call(graphics, pipeline, sprite, x, y, width, height);
        }
    }

    @Inject(method = "extractSlot", at = @At("TAIL"), require = 0)
    private void sbu$hotbarMark(GuiGraphicsExtractor graphics, int x, int y, Player player, ItemStack stack,
                                int seed, CallbackInfo ci) {
        ItemHooks.hotbarMark(graphics, x, y, player, stack);
    }

    @WrapWithCondition(method = "extractSlot", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;item(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;III)V"), require = 0)
    private boolean sbu$headSize(GuiGraphicsExtractor graphics, LivingEntity owner, ItemStack stack,
                                 int x, int y, int seed) {
        return !HeadSizeHook.draw(graphics, owner, stack, x, y, seed);
    }

    @Inject(method = "extractSlot", at = @At("HEAD"), require = 0)
    private void sbu$background(GuiGraphicsExtractor graphics, int x, int y, Player player, ItemStack stack,
                                int seed, CallbackInfo ci) {
        ItemHooks.background(stack, SlotSurface.HOTBAR, graphics, x, y);
    }

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$sidebar(GuiGraphicsExtractor graphics, Objective objective, CallbackInfo ci) {
        // On a small window the death screen's buttons lie over the scoreboard.
        boolean dead = graphics.guiWidth() < 560 && Minecraft.getInstance().gui.screen() instanceof DeathScreen;
        if (dead || TabListStyle.open() || HudHost.cardsAway() || DebugView.coversScoreboard(graphics.guiWidth(), graphics.guiHeight()) || SidebarStyle.draw(graphics, objective)) {
            ci.cancel();
        }
    }

    /**
     * The action bar: on our backing in Oxanium (issue #174), else the game's drawing with its
     * colours through the server colour table.
     */
    @WrapOperation(method = "extractOverlayMessage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)V"),
            require = 0)
    private void sbu$actionBar(GuiGraphicsExtractor graphics, Font font, Component message, int x, int y, int width,
            int color, Operation<Void> original) {
        // In SkyBlock the stats move to their bars and leave the text (round 4); nothing left, nothing drawn.
        Component rest = StatBars.actionBar(message);
        if (rest == null) {
            return;
        }
        if (!ActionBarStyle.draw(graphics, rest, color)) {
            int restWidth = rest == message ? width : font.width(rest);
            original.call(graphics, font, StyledText.actionBar(rest), x + (width - restWidth) / 2, y, restWidth, color);
        }
    }

    /** The potion effect icons at the top right: hidden unless the player turned them on (round 5). */
    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$effects(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        if (VanillaStyle.effectsHidden()) {
            ci.cancel();
        }
    }

    /** The number over the experience bar follows the fill of {@link ExperienceBarMixin}. */
    @ModifyExpressionValue(method = "extractHotbarAndDecorations", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/player/LocalPlayer;experienceLevel:I", ordinal = 0), require = 0)
    private int sbu$showsLevel(int vanilla) {
        return XpBarHook.shows(vanilla);
    }

    @ModifyExpressionValue(method = "extractHotbarAndDecorations", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/player/LocalPlayer;experienceLevel:I", ordinal = 1), require = 0)
    private int sbu$drawsLevel(int vanilla) {
        return XpBarHook.draws(vanilla);
    }

    /** The hearts become the health bar in SkyBlock while the action bar shows health. */
    @Inject(method = "extractHearts", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$hearts(GuiGraphicsExtractor graphics, Player player, int x, int y, int rowHeight, int regen,
            float maxHealth, int health, int displayHealth, int absorption, boolean blink, CallbackInfo ci) {
        if (StatBars.drawHealth(graphics)) {
            ci.cancel();
        }
    }

    /** The hunger row becomes the mana bar. */
    @Inject(method = "extractFood", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$food(GuiGraphicsExtractor graphics, Player player, int y, int right, CallbackInfo ci) {
        if (StatBars.drawMana(graphics)) {
            ci.cancel();
        }
    }

    /** The armour row is hidden in SkyBlock (round 5: no armour or defence at all). */
    @Inject(method = "extractArmor", at = @At("HEAD"), cancellable = true, require = 0)
    private static void sbu$armor(GuiGraphicsExtractor graphics, Player player, int y, int rows, int rowHeight, int left,
            CallbackInfo ci) {
        if (StatBars.hideArmor()) {
            ci.cancel();
        }
    }
}
