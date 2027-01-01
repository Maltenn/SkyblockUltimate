package io.github.maltenn.skyblockultimate.platform.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Draws our own font on the HUD and in menus with a shader of our own. The letters of a TrueType font are pictures with
 * one channel, which the game's text shader knows how to read. Some of Hypixel's games bring a resource pack with a text
 * shader that does not (seen live 2026-12-31): there every letter of ours became red on a black block. Letters in the
 * world keep the game's way, which that pack left whole and which shader packs know.
 */
public final class OwnTextPipeline {
    private static final Identifier SHADER = Identifier.fromNamespaceAndPath("skyblockultimate", "core/ui_text");
    private static final GuiPipeline PIPELINE = GuiPipeline.of(OwnTextPipeline::build);

    private OwnTextPipeline() {
    }

    /** {@code types} with our pipeline on the GUI for a letter sheet of our own fonts, and unchanged for any other. */
    public static GlyphRenderTypes of(Identifier sheet, GlyphRenderTypes types) {
        return sheet.getNamespace().equals("skyblockultimate")
                ? new GlyphRenderTypes(types.normal(), types.seeThrough(), types.polygonOffset(), PIPELINE) : types;
    }

    /** The game's own pipeline for such letters in every respect but the shader. */
    private static RenderPipeline build() {
        RenderPipeline game = GuiPipeline.TEXT_GRAYSCALE.pipeline();
        RenderPipeline.Builder out = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("skyblockultimate", "pipeline/ui_text"))
                .withVertexShader(SHADER)
                .withFragmentShader(SHADER)
                .withPrimitiveTopology(game.getPrimitiveTopology())
                .withPolygonMode(game.getPolygonMode())
                .withCull(game.isCull())
                .withVertexBinding(0, game.getVertexFormatBinding(0))
                .withColorTargetState(game.getColorTargetStates().getFirst())
                .withPushConstantSize(game.pushConstantSize());
        game.getBindGroupLayouts().forEach(out::withBindGroupLayout);
        if (game.getDepthStencilState() != null) {
            out.withDepthStencilState(game.getDepthStencilState());
        }
        return out.build();
    }
}
