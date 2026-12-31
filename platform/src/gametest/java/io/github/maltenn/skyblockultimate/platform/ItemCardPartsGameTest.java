package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.item.LoreEdit;
import io.github.maltenn.skyblockultimate.api.item.LoreLine;
import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.platform.item.SlotWidgets;
import io.github.maltenn.skyblockultimate.platform.ui.vanilla.TooltipStyle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.component.CustomData;

/** The drawn parts of an item card: meters, sockets and the raised mark. Then marked lore lines and marks on our own menus. */
final class ItemCardPartsGameTest {
    private static final Id OWNER = Id.of("gametest.lore");
    private static final int SCALE = 3;
    private static final int FUEL = 0xE0912B;
    private static final int EDGE = 0xFF00FF;
    private static final int DRILL = 0;
    private static final int PLAIN_DRILL = 1;
    private static final int PET = 2;
    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;

    ItemCardPartsGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    private record Shot(BufferedImage image, Rect card) {
        /** Pixels of the card that pass, as their smallest box, and how many there are. */
        Rect box(IntPredicate wanted) {
            int left = Integer.MAX_VALUE;
            int top = Integer.MAX_VALUE;
            int right = -1;
            int bottom = -1;
            for (int y = (int) card.y(); y < card.bottom(); y++) {
                for (int x = (int) card.x(); x < card.right(); x++) {
                    if (!wanted.test(image.getRGB(x, y))) continue;
                    left = Math.min(left, x);
                    right = Math.max(right, x + 1);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y + 1);
                }
            }
            return right < 0 ? Rect.EMPTY : new Rect(left, top, right - left, bottom - top);
        }
    }

    void run() {
        int scale = client(() -> Minecraft.getInstance().options.guiScale().get());
        context.runOnClient(c -> {
            mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
            TooltipGameTest.prices(mod); // the drill's card shows its price in parts, whichever section ran before
            c.options.guiScale().set(SCALE);
            c.resizeGui();
        });
        context.waitTicks(5);
        try {
            open();
            drill();
            pet();
            marks();
            context.runOnClient(c -> c.player.closeContainer());
            context.waitTicks(5);
            hints();
        } finally {
            context.getInput().releaseShift();
            context.setScreen(() -> null);
            context.runOnClient(c -> {
                c.options.guiScale().set(scale);
                c.resizeGui();
            });
            context.waitTicks(5);
        }
    }

    private void open() {
        var plain = TooltipGameTest.drill();
        var data = plain.get(DataComponents.CUSTOM_DATA).copyTag();
        data.remove("rarity_upgrades");
        plain.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        var stacks = List.of(TooltipGameTest.drill(), plain, TooltipGameTest.pet());
        world.getServer().runOnServer(server -> {
            var container = new SimpleContainer(27);
            for (int i = 0; i < stacks.size(); i++) container.setItem(i, stacks.get(i));
            server.getPlayerList().getPlayers().getFirst().openMenu(new SimpleMenuProvider((id, inventory, p) ->
                    ChestMenu.threeRows(id, inventory, container), Component.literal("Ender Chest (1/9)")));
        });
        context.waitFor(c -> c.gui.screen() instanceof AbstractContainerScreen<?> menu
                && menu.getMenu().getSlot(PET).hasItem(), 200);
    }

    private void drill() {
        hover(DRILL);
        var shot = shot("drill");
        whole("drill", shot);
        // The two rows in the middle of the bar have the plain colour.
        var bar = shot.box(rgb -> near(rgb, FUEL, 6));
        double room = shot.card().width() - 14 * SCALE;
        check.accept("the fuel meter is filled as far as the tank " + bar + " in " + shot.card(),
                bar.height() >= SCALE && bar.height() <= 4 * SCALE && Math.abs(bar.width() / room - .5395) < .03);
        // Three sockets in a row, each with an edge in the slot's gold.
        int columns = 0;
        for (int x = 0; x < 3; x++) if (socket(shot, x)) columns++;
        check.accept("three gems, three sockets (" + columns + ")", columns == 3);

        hover(PLAIN_DRILL);
        var plain = shot("drill-plain");
        whole("plain drill", plain);
        check.accept("the raised mark is all that tells the two headers apart", raised(shot, plain));
    }

    /** Whether a square outline stands in the n-th place of the socket row. */
    private boolean socket(Shot shot, int n) {
        int size = 13 * SCALE;
        int step = 16 * SCALE;
        int left = (int) shot.card().x() + 7 * SCALE + n * step;
        for (int y = (int) shot.card().y(); y < shot.card().bottom() - size; y++) {
            int edge = shot.image().getRGB(left, y);
            if (!gold(edge)) continue;
            boolean square = true;
            for (int i = 0; i < size && square; i += SCALE) {
                square = near(shot.image().getRGB(left + i, y), edge, 6) && near(shot.image().getRGB(left, y + i), edge, 6)
                        && near(shot.image().getRGB(left + i, y + size - 1), edge, 6)
                        && near(shot.image().getRGB(left + size - 1, y + i), edge, 6);
            }
            if (square) return true;
        }
        return false;
    }

    private static boolean gold(int rgb) {
        int r = rgb >> 16 & 255;
        int g = rgb >> 8 & 255;
        int b = rgb & 255;
        return r > 120 && r > g + 30 && g > b + 30;
    }

    /** The kind line of the recombobulated drill ends in two small arrows, that of the other does not. */
    private boolean raised(Shot with, Shot without) {
        return !arrows(with).equals(Rect.EMPTY) && arrows(without).equals(Rect.EMPTY);
    }

    /** Where two arrows of five by three dots stand over each other. */
    private Rect arrows(Shot shot) {
        int[][] dots = {{2, 0}, {1, 1}, {3, 1}, {0, 2}, {4, 2}, {2, 3}, {1, 4}, {3, 4}, {0, 5}, {4, 5}};
        int[][] gaps = {{0, 0}, {4, 0}, {2, 2}, {0, 1}, {4, 1}, {2, 5}, {0, 3}, {4, 3}};
        var card = shot.card();
        for (int y = (int) card.y(); y < Math.min(card.bottom(), card.y() + 60 * SCALE) - 6 * SCALE; y++) {
            for (int x = (int) card.x(); x < card.right() - 5 * SCALE; x++) {
                int color = dot(shot, x, y, dots[0]);
                boolean fits = true;
                for (int i = 1; i < dots.length && fits; i++) fits = near(dot(shot, x, y, dots[i]), color, 3);
                for (int i = 0; i < gaps.length && fits; i++) fits = !near(dot(shot, x, y, gaps[i]), color, 40);
                if (fits) return new Rect(x, y, 5 * SCALE, 6 * SCALE);
            }
        }
        return Rect.EMPTY;
    }

    private static int dot(Shot shot, int x, int y, int[] at) {
        return shot.image().getRGB(x + at[0] * SCALE + SCALE / 2, y + at[1] * SCALE + SCALE / 2);
    }

    private void pet() {
        hover(PET);
        var shot = shot("pet");
        whole("pet", shot);
        check.accept("a pet has no fuel meter", shot.box(rgb -> near(rgb, FUEL, 6)).equals(Rect.EMPTY));
    }

    /** A feature that rewrites lines of the drill: with Shift the changed ones carry a small mark and the card says whose they are. */
    private void marks() {
        var rewrite = context.computeOnClient(c -> mod.kernel().services().get(Tooltips.class).rewriteLore(OWNER, (item, shift) -> {
            int at = item.lore().indexOf("Breaking Power 10");
            return at < 0 ? Optional.empty() : Optional.of(new LoreEdit(at, at + 1, List.of(
                    LoreLine.of(new LoreSpan("Breaking Power 10", 0x55FF55, false)),
                    LoreLine.of(new LoreSpan("Rewritten line", 0x55FF55, false)))));
        }));
        try {
            hover(PET);
            hover(DRILL);
            check.accept("the line is there without a mark", lines().contains("Rewritten line"));
            context.getInput().holdShift();
            context.waitTicks(10);
            var lines = lines();
            check.accept("with Shift the new line is marked", lines.stream().anyMatch(l -> l.startsWith("Rewritten line") && l.endsWith("*")));
            check.accept("one that only changed its colour is not", lines.contains("Breaking Power 10"));
            check.accept("while the card shows the price in parts nobody is named", lines.stream().noneMatch(l -> l.contains("Edited by")));
            context.getInput().holdControl();
            context.waitTicks(10);
            lines = lines();
            check.accept("with Ctrl too the owner is named " + lines.getLast(), lines.stream().anyMatch(l -> l.contains("Edited by")
                    && l.contains(OWNER.value())));
            whole("marked drill", shot("drill-marked"));
        } finally {
            context.getInput().releaseControl();
            context.getInput().releaseShift();
            context.runOnClient(c -> rewrite.close());
            context.waitTicks(5);
        }
        check.accept("without the feature the lore is Hypixel's again", !lines().contains("Rewritten line"));
    }

    private List<String> lines() {
        return context.computeOnClient(c -> Screen.getTooltipFromItem(c, ((AbstractContainerScreen<?>) c.gui.screen()).getMenu()
                .getSlot(DRILL).getItem()).stream().map(Component::getString).toList());
    }

    /** Our own chest screen: marks lie on the slots that have one, and one that fails takes nothing else along. */
    private void hints() {
        boolean[] broken = {false};
        boolean[] closed = {false};
        var menu = context.computeOnClient(c -> mod.kernel().services().get(ClientMenus.class).open(Id.of("gametest.menu"), new ClientMenus.Model() {
            @Override public String title() { return "Test menu"; }
            @Override public int rows() { return 3; }
            @Override public long version() { return 1; }
            @Override public List<MenuItem> items() {
                return List.of(new MenuItem(4, "minecraft:diamond", Optional.empty(), 1, "Diamond", List.of()),
                        new MenuItem(13, "minecraft:emerald", Optional.empty(), 1, "Emerald", List.of()));
            }
            @Override public void click(int slot, int button) { }
            @Override public Optional<SlotDecoration> hint(int slot) {
                if (broken[0] && slot == 4) throw new IllegalStateException("game test");
                return slot == 4 || slot == 13 ? Optional.of(SlotDecoration.outline(0xFF000000 | EDGE)) : Optional.empty();
            }
            @Override public void closed() { closed[0] = true; }
        }));
        check.accept("our menu opens", menu.isPresent());
        try {
            context.getInput().setCursorPos(2, 2);
            context.waitTicks(5);
            var image = picture("sbu-card-hints");
            check.accept("marked slots have their outline, the others none", outlined(image, 4) && outlined(image, 13) && !outlined(image, 5));
            broken[0] = true;
            context.waitTicks(3);
            image = picture("sbu-card-hints-broken");
            check.accept("a mark that fails is left out, the rest stays", !outlined(image, 4) && outlined(image, 13)
                    && client(() -> Minecraft.getInstance().gui.screen() != null) && !closed[0]);
        } finally {
            context.runOnClient(c -> menu.ifPresent(Subscription::close));
            context.waitTicks(3);
        }
        check.accept("and it closes", closed[0] && client(() -> Minecraft.getInstance().gui.screen() == null));
    }

    private boolean outlined(BufferedImage image, int slot) {
        int[] at = place(slot);
        int middle = 9 * SCALE;
        int far = 18 * SCALE - 1;
        for (int[] edge : new int[][] {{middle, 0}, {0, middle}, {far, middle}, {middle, far}}) {
            if (!near(image.getRGB(at[0] + edge[0], at[1] + edge[1]), EDGE, 6)) return false;
        }
        return true;
    }

    /** Nothing of the card is outside the window. */
    private void whole(String what, Shot shot) {
        var card = shot.card();
        check.accept("the card of the " + what + " is whole " + card, card.width() > 100 * SCALE && card.height() > 60 * SCALE
                && card.x() > 0 && card.y() > 0 && card.right() < shot.image().getWidth() && card.bottom() < shot.image().getHeight());
    }

    private Shot shot(String name) {
        context.waitTicks(15); // the rows settle in
        var card = client(() -> {
            var window = Minecraft.getInstance().getWindow();
            int left = -1;
            int top = -1;
            int right = -1;
            int bottom = -1;
            for (int y = 0; y < window.getGuiScaledHeight(); y++) {
                for (int x = 0; x < window.getGuiScaledWidth(); x++) {
                    if (!TooltipStyle.covers(x, y, 1, 1)) continue;
                    if (left < 0) left = x;
                    if (top < 0) top = y;
                    right = Math.max(right, x + 1);
                    bottom = y + 1;
                }
            }
            return left < 0 ? Rect.EMPTY : new Rect(left * SCALE, top * SCALE, (right - left) * SCALE, (bottom - top) * SCALE);
        });
        return new Shot(picture("sbu-card-" + name), card);
    }

    private BufferedImage picture(String name) {
        try {
            return ImageIO.read(context.takeScreenshot(name).toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void hover(int slot) {
        int[] at = place(slot);
        context.getInput().setCursorPos(at[0] + 9 * SCALE, at[1] + 9 * SCALE);
        context.waitTicks(3);
    }

    /** The slot's upper left corner in window pixels. */
    private int[] place(int slot) {
        return context.computeOnClient(c -> {
            for (var widget : SlotWidgets.of((AbstractContainerScreen<?>) c.gui.screen())) {
                if (!(widget.slot().container instanceof Inventory) && widget.slot().getContainerSlot() == slot) {
                    return new int[] {widget.getX() * SCALE, widget.getY() * SCALE};
                }
            }
            throw new AssertionError("No slot " + slot);
        });
    }

    private static boolean near(int a, int b, int by) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) <= by && Math.abs((a >> 8 & 255) - (b >> 8 & 255)) <= by
                && Math.abs((a & 255) - (b & 255)) <= by;
    }

    private <T> T client(Supplier<T> read) {
        return context.computeOnClient(c -> read.get());
    }
}
