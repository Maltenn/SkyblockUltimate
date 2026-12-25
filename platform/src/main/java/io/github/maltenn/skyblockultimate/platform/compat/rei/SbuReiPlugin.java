package io.github.maltenn.skyblockultimate.platform.compat.rei;

import dev.architectury.event.EventResult;
import io.github.maltenn.skyblockultimate.api.item.Recipe;
import io.github.maltenn.skyblockultimate.api.item.RecipeKind;
import io.github.maltenn.skyblockultimate.api.item.RecipeStack;
import io.github.maltenn.skyblockultimate.platform.RecipeAccess;
import io.github.maltenn.skyblockultimate.platform.compat.RecipeStacks;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.display.DynamicDisplayGenerator;
import me.shedaniel.rei.api.client.registry.screen.ExclusionZones;
import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class SbuReiPlugin implements REIClientPlugin {
    @Override
    public void registerCategories(CategoryRegistry registry) {
        RecipeAccess.viewerSearch(() -> {
            var field = REIRuntime.getInstance().getSearchTextField();
            return field != null && field.isFocused();
        });
        for (var kind : RecipeKind.values()) registry.add(new Category(kind));
        registry.registerVisibilityPredicate(category -> category instanceof Category ours
                && !RecipeStacks.has(ours.kind()) ? EventResult.interruptFalse() : EventResult.pass());
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        for (var kind : RecipeKind.values()) registry.registerDisplayGenerator(id(kind), new Generator(kind));
        registry.registerVisibilityPredicate((category, display) -> display instanceof Page page
                && !RecipeStacks.has(page.recipe().kind()) ? EventResult.interruptFalse() : EventResult.pass());
    }

    @Override
    public void registerExclusionZones(ExclusionZones zones) {
        zones.register(AbstractContainerScreen.class, screen -> RecipeAccess.around(screen).stream().map(r ->
                new Rectangle((int) r.x(), (int) r.y(), (int) Math.ceil(r.width()) + 1, (int) Math.ceil(r.height()) + 1))
                .toList());
    }

    private static CategoryIdentifier<Page> id(RecipeKind kind) {
        return CategoryIdentifier.of("skyblockultimate", RecipeStacks.path(kind));
    }

    private record Generator(RecipeKind kind) implements DynamicDisplayGenerator<Page> {
        public Optional<List<Page>> getRecipeFor(EntryStack<?> entry) { return find(entry, false); }
        public Optional<List<Page>> getUsageFor(EntryStack<?> entry) { return find(entry, true); }

        private Optional<List<Page>> find(EntryStack<?> entry, boolean uses) {
            if (!(entry.getValue() instanceof ItemStack stack)) return Optional.empty();
            return Optional.of(RecipeStacks.lookup(kind, stack, uses).stream().map(Page::new).toList());
        }

        public Optional<List<Page>> generate(ViewSearchBuilder search) {
            if (!search.getCategories().contains(id(kind)) || !search.getRecipesFor().isEmpty()
                    || !search.getUsagesFor().isEmpty()) return Optional.empty();
            return Optional.of(RecipeStacks.all(kind).stream().map(Page::new).toList());
        }
    }

    private record Page(Recipe recipe) implements Display {
        public CategoryIdentifier<Page> getCategoryIdentifier() { return id(recipe.kind()); }
        public Optional<Identifier> getDisplayLocation() { return Optional.empty(); }
        public DisplaySerializer<Page> getSerializer() { return null; }
        public List<EntryIngredient> getInputEntries() { return entries(recipe.inputs()); }
        public List<EntryIngredient> getOutputEntries() { return entries(recipe.outputs()); }

        private static List<EntryIngredient> entries(List<RecipeStack> parts) {
            return parts.stream().map(p -> EntryIngredient.of(EntryStacks.of(RecipeStacks.stack(p)))).toList();
        }
    }

    private record Category(RecipeKind kind) implements DisplayCategory<Page> {
        public CategoryIdentifier<Page> getCategoryIdentifier() { return id(kind); }
        public Component getTitle() { return RecipeStacks.title(kind); }
        public Renderer getIcon() { return EntryStacks.of(RecipeStacks.icon(kind)); }
        public int getDisplayWidth(Page page) { return 164; }
        public int getDisplayHeight() { return 98; }

        public List<Widget> setupDisplay(Page page, Rectangle bounds) {
            var widgets = new ArrayList<Widget>();
            widgets.add(Widgets.createRecipeBase(bounds));
            var recipe = page.recipe();
            for (var part : recipe.inputs()) {
                var point = new Point(bounds.x + RecipeStacks.x(part), bounds.y + RecipeStacks.y(part));
                widgets.add(Widgets.createSlot(point).markInput().entry(EntryStacks.of(RecipeStacks.stack(part))));
            }
            widgets.add(Widgets.createArrow(new Point(bounds.x + 72, bounds.y + 23)));
            widgets.add(Widgets.createSlot(new Point(bounds.x + 110, bounds.y + 23)).markOutput()
                    .entry(EntryStacks.of(RecipeStacks.stack(recipe.outputs().getFirst()))));
            int y = bounds.y + 61;
            for (var line : RecipeStacks.details(recipe)) {
                widgets.add(Widgets.createLabel(new Point(bounds.getCenterX(), y), line));
                y += 10;
            }
            widgets.add(Widgets.createLabel(new Point(bounds.getCenterX(), bounds.y + 84), RecipeStacks.quote(recipe)));
            return widgets;
        }
    }
}
