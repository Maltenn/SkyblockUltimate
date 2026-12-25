package io.github.maltenn.skyblockultimate.platform.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.github.maltenn.skyblockultimate.platform.chat.CommandCompletion;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.ChatSheet;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CommandSuggestions.class)
abstract class CommandSuggestionsMixin {
    @Shadow @Final private EditBox input;
    @Shadow @Final private Screen screen;
    @Shadow private boolean allowSuggestions;
    @Shadow private boolean keepSuggestions;
    @Shadow private CompletableFuture<Suggestions> pendingSuggestions;
    @Shadow public abstract void showSuggestions(boolean narrateFirstSuggestion);
    @Shadow private int commandUsagePosition;
    @Shadow private int commandUsageWidth;
    @Unique private Suggestions sbu$ranked;

    @WrapMethod(method = "extractUsage", require = 0)
    private void sbu$besideTheTabs(GuiGraphicsExtractor graphics, Operation<Void> original) {
        int[] shift = screen instanceof ChatScreen
                ? ChatSheet.usageShift(commandUsagePosition, commandUsageWidth, screen.width) : new int[2];
        graphics.pose().pushMatrix();
        graphics.pose().translate(shift[0], shift[1]);
        try {
            original.call(graphics);
        } finally {
            graphics.pose().popMatrix();
        }
    }

    @Inject(method = "updateCommandInfo", at = @At("TAIL"), require = 0)
    private void sbu$complete(CallbackInfo ci) {
        CommandCompletion.HOOK.fired();
        if (!(screen instanceof ChatScreen) || keepSuggestions) return;
        var vanilla = pendingSuggestions;
        try {
            String text = input.getValue();
            int cursor = input.getCursorPosition();
            var result = CommandCompletion.query(text, cursor).orElse(null);
            if (result == null) return;
            String before = text.substring(0, cursor);
            // Brigadier sorts each build alphabetically. Build one at a time to preserve rank.
            List<Suggestion> local = new ArrayList<>();
            for (var value : result.suggestions()) {
                var builder = new SuggestionsBuilder(before, result.start());
                builder.suggest(value.text(), value.tooltip().map(Component::literal).orElse(null));
                local.addAll(builder.build().getList());
            }
            if (local.isEmpty()) return;
            var client = Minecraft.getInstance();
            var ready = CompletableFuture.completedFuture(new Suggestions(local.getFirst().getRange(), local));
            pendingSuggestions = ready;
            sbu$show(ready.join());
            if (vanilla != null) vanilla.thenAcceptAsync(server -> {
                if (pendingSuggestions != ready || keepSuggestions || !text.equals(input.getValue())
                        || cursor != input.getCursorPosition() || server.isEmpty()) return;
                try {
                    var merged = CommandCompletion.merge(local, server);
                    pendingSuggestions = CompletableFuture.completedFuture(merged);
                    sbu$show(merged);
                } catch (RuntimeException | LinkageError e) {
                    pendingSuggestions = vanilla;
                    CommandCompletion.problem(e);
                }
            }, client);
        } catch (RuntimeException | LinkageError e) {
            pendingSuggestions = vanilla;
            CommandCompletion.problem(e);
        }
    }

    @Unique
    private void sbu$show(Suggestions ranked) {
        sbu$ranked = ranked;
        if (allowSuggestions && Minecraft.getInstance().options.autoSuggestions().get()) showSuggestions(false);
    }

    // Vanilla promotes last-word prefixes, which would break multi-word and personal ranking.
    @Inject(method = "sortSuggestions", at = @At("HEAD"), cancellable = true, require = 0)
    private void sbu$order(Suggestions suggestions, CallbackInfoReturnable<List<Suggestion>> cir) {
        if (suggestions == sbu$ranked) cir.setReturnValue(suggestions.getList());
    }
}
