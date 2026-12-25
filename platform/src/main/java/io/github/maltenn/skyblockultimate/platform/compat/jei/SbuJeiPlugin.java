package io.github.maltenn.skyblockultimate.platform.compat.jei;

import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.platform.RecipeAccess;
import io.github.maltenn.skyblockultimate.platform.compat.RecipeStacks;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.advanced.ISimpleRecipeManagerPlugin;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import org.slf4j.LoggerFactory;

@JeiPlugin
public final class SbuJeiPlugin implements IModPlugin {
    private final Map<RecipeKind, IRecipeType<Recipe>> types = new EnumMap<>(RecipeKind.class);
    private IRecipeManager manager;
    private long version = -1;
    private boolean ticking;

    public SbuJeiPlugin() {
        for (var kind : RecipeKind.values())
            types.put(kind, IRecipeType.create("skyblockultimate", RecipeStacks.path(kind), Recipe.class));
    }

    public Identifier getPluginUid() { return Identifier.fromNamespaceAndPath("skyblockultimate", "recipes"); }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        // The appearance catalogue can arrive after JEI initialization. Any base item can carry an id.
        for (var item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR && BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft"))
                registration.registerSubtypeInterpreter(item, (stack, context) -> RecipeStacks.key(stack));
        }
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var gui = registration.getJeiHelpers().getGuiHelper();
        types.forEach((kind, type) -> registration.addRecipeCategories(new Category(kind, type,
                gui.createDrawableIngredient(VanillaTypes.ITEM_STACK, RecipeStacks.icon(kind)))));
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        types.forEach((kind, type) -> registration.addSimpleRecipeManagerPlugin(type, new Index(kind)));
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGenericGuiContainerHandler(AbstractContainerScreen.class,
                new IGuiContainerHandler<AbstractContainerScreen<?>>() {
                    @Override
                    public List<Rect2i> getGuiExtraAreas(AbstractContainerScreen<?> screen) {
                        return RecipeAccess.around(screen).stream().map(r -> new Rect2i((int) r.x(), (int) r.y(),
                                (int) Math.ceil(r.width()) + 1, (int) Math.ceil(r.height()) + 1)).toList();
                    }
                });
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        manager = runtime.getRecipeManager();
        RecipeAccess.viewerSearch(() -> runtime.getGuiRuntime().getIngredientListOverlay().hasKeyboardFocus());
        version = -1;
        if (!ticking) {
            ClientTickEvents.END_CLIENT_TICK.register(client -> update());
            ticking = true;
        }
        update();
    }

    @Override
    public void onRuntimeUnavailable() {
        manager = null;
        RecipeAccess.viewerSearch(() -> false);
    }

    private void update() {
        if (manager == null) return;
        long current = RecipeAccess.visible() ? RecipeAccess.recipes().viewerVersion() : 0;
        if (current == version) return;
        version = current;
        try {
            types.forEach((kind, type) -> {
                if (RecipeStacks.has(kind)) manager.unhideRecipeCategory(type);
                else manager.hideRecipeCategory(type);
            });
        } catch (RuntimeException | LinkageError e) {
            // This runs on the game's tick, where JEI does not catch it: an error would end the game.
            manager = null;
            LoggerFactory.getLogger("skyblockultimate").warn("JEI recipe tabs are no longer kept up to date", e);
        }
    }

    private record Index(RecipeKind kind) implements ISimpleRecipeManagerPlugin<Recipe> {
        public boolean isHandledInput(ITypedIngredient<?> entry) { return !getRecipesForInput(entry).isEmpty(); }
        public boolean isHandledOutput(ITypedIngredient<?> entry) { return !getRecipesForOutput(entry).isEmpty(); }

        public List<Recipe> getRecipesForInput(ITypedIngredient<?> entry) {
            return entry.getItemStack().map(s -> RecipeStacks.lookup(kind, s, true)).orElseGet(List::of);
        }

        public List<Recipe> getRecipesForOutput(ITypedIngredient<?> entry) {
            return entry.getItemStack().map(s -> RecipeStacks.lookup(kind, s, false)).orElseGet(List::of);
        }

        public List<Recipe> getAllRecipes() { return RecipeStacks.all(kind); }
    }

    private record Category(RecipeKind kind, IRecipeType<Recipe> type, IDrawable icon)
            implements IRecipeCategory<Recipe> {
        public IRecipeType<Recipe> getRecipeType() { return type; }
        public Component getTitle() { return RecipeStacks.title(kind); }
        public IDrawable getIcon() { return icon; }
        public int getWidth() { return 164; }
        public int getHeight() { return 98; }

        public void setRecipe(IRecipeLayoutBuilder builder, Recipe recipe, IFocusGroup focuses) {
            for (var part : recipe.inputs()) {
                builder.addInputSlot(RecipeStacks.x(part), RecipeStacks.y(part)).setStandardSlotBackground()
                        .add(RecipeStacks.stack(part));
            }
            builder.addOutputSlot(110, 23).setOutputSlotBackground()
                    .add(RecipeStacks.stack(recipe.outputs().getFirst()));
        }

        @Override
        public void draw(Recipe recipe, IRecipeSlotsView slots, GuiGraphicsExtractor graphics, double x, double y) {
            var font = Minecraft.getInstance().font;
            graphics.text(font, "→", 80, 27, 0xff555555, false);
            int top = 61;
            for (var line : RecipeStacks.details(recipe)) {
                graphics.text(font, line, 4, top, 0xff555555, false);
                top += 10;
            }
            graphics.text(font, RecipeStacks.quote(recipe), 4, 84, 0xff555555, false);
        }
    }
}
