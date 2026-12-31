package io.github.maltenn.skyblockultimate.platform.capture;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.Mask;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.text.ChatDisplayRegistry;
import io.github.maltenn.skyblockultimate.core.text.DisplayMaskRegistry;
import io.github.maltenn.skyblockultimate.core.text.Glossary.Place;
import io.github.maltenn.skyblockultimate.core.text.GlossaryStore;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.network.chat.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GlossaryHookTest {
    @TempDir Path folder;
    private DisplayMaskRegistry masks;
    private Subscription on;
    private boolean original;

    @BeforeEach void install() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        masks = new DisplayMaskRegistry(thread, (id, phase, error) -> fail(error));
        DisplayMaskHook.install(masks, new ChatDisplayRegistry(thread, (id, phase, error) -> fail(error)), () -> true);
        masks.onRefresh(() -> { });
        var store = new GlossaryStore(folder, Runnable::run, problem -> fail(problem));
        GlossaryHook.install(store, () -> original);
        store.language("de_de");
        on = store.activate();
    }

    @AfterEach void stop() {
        on.close();
    }

    private static GuiMessage message(Component text) {
        return new GuiMessage(1, text, null, GuiMessageSource.SYSTEM_SERVER, null);
    }

    private static TextColor color(ChatFormatting code) {
        return TextColor.fromLegacyFormat(code);
    }

    @Test void colorsStayWithTheirWords() {
        var shown = GlossaryHook.draw(Place.LINES, Component.literal("§7Strength: §c+12 §9(+5)"));
        assertEquals("Stärke: +12 (+5)", shown.getString());
        assertEquals(List.of(color(ChatFormatting.GRAY), color(ChatFormatting.GRAY), color(ChatFormatting.RED), color(ChatFormatting.BLUE)),
                shown.getSiblings().stream().map(part -> part.getStyle().getColor()).toList());
        var plain = Component.literal("Increases your Strength.");
        assertSame(plain, GlossaryHook.draw(Place.LINES, plain));
    }

    @Test void tooltipsKeepItemNamesAndTheKeyShowsEnglish() {
        List<Component> item = new ArrayList<>(List.of(Component.literal("Filter"), Component.literal("Click to view!")));
        GlossaryHook.tooltip(item, true);
        assertEquals(List.of("Filter", "Klick: ansehen"), item.stream().map(Component::getString).toList());
        List<Component> button = new ArrayList<>(List.of(Component.literal("Go Back"), Component.literal("To SkyBlock Menu")));
        long revision = GlossaryHook.revision();
        original = true;
        assertNotEquals(revision, GlossaryHook.revision(), "a kept card is made again");
        GlossaryHook.tooltip(button, false);
        assertEquals("Go Back", button.getFirst().getString());
        original = false;
        GlossaryHook.tooltip(button, false);
        assertEquals(List.of("Zurück", "To SkyBlock Menu"), button.stream().map(Component::getString).toList());
    }

    @Test void chatIsTranslatedOnTheScreenOnlyWithTheEnglishUnderTheMouse() {
        var stored = message(Component.literal("§cThis ability is on cooldown for 3s."));
        var shown = DisplayMaskHook.display(stored).content();
        assertEquals("Fähigkeit bereit in 3s.", shown.getString());
        assertEquals("This ability is on cooldown for 3s.",
                ((HoverEvent.ShowText) shown.getSiblings().getFirst().getStyle().getHoverEvent()).value().getString());
        assertEquals("This ability is on cooldown for 3s.", GameTexts.plain(stored.content()), "readers, copy and the log keep it");

        for (String same : new String[] {"[MVP+] Ash: There are blocks in the way!", "[SBU] There are blocks in the way!"}) {
            var line = message(Component.literal(same));
            assertSame(line, DisplayMaskHook.display(line));
        }
        var command = message(Component.literal("Good luck.").withStyle(style -> style.withClickEvent(new ClickEvent.RunCommand("/warp hub"))));
        assertSame(command, DisplayMaskHook.display(command));
    }

    @Test void whatStreamerModeCoversStaysCovered() {
        masks.add(Id.of("mask"), (surface, line) -> List.of(new Mask(line.length() - 3, line.length() - 1, "??")));
        var shown = DisplayMaskHook.display(message(Component.literal("This ability is on cooldown for 3s."))).content();
        assertFalse(shown.getString().contains("3s"));
    }
}
