package io.github.maltenn.skyblockultimate.platform;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.core.note.CardLog;
import io.github.maltenn.skyblockultimate.core.note.NoteDraft;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.domain.fact.Fact;
import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.FactWindow;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.platform.capture.GameTexts;
import io.github.maltenn.skyblockultimate.platform.ui.Words;
import io.github.maltenn.skyblockultimate.platform.ui.NoteScreen;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * In-game notes (docs/guides/notes.md): {@code /sbu note <text>}, or the note key and a small box.
 * A note is saved in {@code .minecraft/skyblockultimate/notes} as {@code <time>.json} with the text,
 * the cards and alerts of the last minute and the diagnostics report, {@code <time>.png} with the
 * screen, and {@code <time>.jsonl} with the last minute of facts, which replays like a recording.
 *
 * <p>All of it is taken when the player starts the note (the key press, or {@code /sbu note} typed
 * into the chat), because what the note is about is often gone when the text is done.
 *
 * <p>The files show other players' names. They stay on this computer; nothing is sent anywhere.
 */
final class NoteHost {
    private static final Logger LOG = LoggerFactory.getLogger(SkyblockUltimateClient.MOD_ID);
    private static final int WINDOW_TICKS = (int) (NoteDraft.WINDOW_MILLIS / 50);
    private static final int MAX_FACTS = 4_000;
    private static final int CARD_POLL_TICKS = 5;

    /** The game at the moment a note was started. */
    private record Moment(NoteDraft draft, List<TimedFact> facts, long tick, CompletableFuture<NativeImage> picture) {
        void discard() {
            picture.thenAccept(image -> {
                if (image != null) {
                    image.close();
                }
            });
        }
    }

    private final SkyblockUltimateClient mod;
    private final Path folder;
    private final Executor io;
    private final CardLog cards = new CardLog();
    private final FactWindow facts = new FactWindow(WINDOW_TICKS, MAX_FACTS);
    /** Taken when {@code /sbu note} appeared in the chat box; dropped if the chat closes without it. */
    private Moment typed;
    /** Set by {@code /sbu note} without text: the box opens once the chat is gone. */
    private Moment open;

    NoteHost(SkyblockUltimateClient mod, Path folder, Executor io) {
        this.mod = mod;
        this.folder = folder;
        this.io = io;
    }

    /** The note key also works over a menu, which the game's own key handling does not allow. */
    void register(Runnable pressed) {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?> || screen instanceof PauseScreen) {
                ScreenKeyboardEvents.allowKeyPress(screen).register((at, key) -> {
                    if (!mod.playtest().markKey().matches(key) || at.getFocused() instanceof EditBox
                            || mod.menuExtras().searchFocused()) {
                        return true;
                    }
                    pressed.run();
                    return false;
                });
            }
        });
    }

    Path folder() {
        return folder;
    }

    /** Every fact, whether or not a recording runs. */
    void fact(long tick, Fact fact) {
        facts.add(tick, fact);
    }

    void tick(Minecraft client) {
        if (mod.ticks() % CARD_POLL_TICKS == 0) {
            pollCards();
        }
        Screen screen = client.gui.screen();
        if (screen instanceof ChatScreen chat) {
            if (typed == null && chat.getFocused() instanceof EditBox box && startsNote(box.getValue())) {
                typed = capture(client);
            }
            return;
        }
        if (typed != null) {
            typed.discard();
            typed = null;
        }
        if (open != null) {
            Moment moment = open;
            open = null;
            show(client, moment);
        }
    }

    static boolean startsNote(String input) {
        return input.equals("/sbu note") || input.startsWith("/sbu note ");
    }

    private void pollCards() {
        var hud = mod.hud().runtime();
        cards.update(hud.drawnRects().keySet().stream().map(Id::value)
                        .collect(Collectors.toCollection(java.util.LinkedHashSet::new)),
                id -> hud.text(Id.of(id)), System.currentTimeMillis());
    }

    /** {@code /sbu note <text>}. */
    void command(String text) {
        Moment moment = takeTyped();
        if (text.isBlank()) {
            if (open != null) {
                open.discard();
            }
            open = moment;
        } else {
            save(moment, text.strip(), List.of());
        }
    }

    private Moment takeTyped() {
        Moment moment = typed != null ? typed : capture(Minecraft.getInstance());
        typed = null;
        return moment;
    }

    /** The note key: takes the picture now, then asks for the words. */
    void box() {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && !(client.gui.screen() instanceof NoteScreen)) {
            show(client, capture(client));
        }
    }

    private void show(Minecraft client, Moment moment) {
        client.gui.setScreen(new NoteScreen(mod.hud(), client.gui.screen(), moment.draft().topics(this::cardName),
                (text, about) -> save(moment, text, about), moment::discard));
    }

    private String cardName(String id) {
        Id card = Id.of(id);
        try {
            return Words.card(mod.hud().runtime().name(card), card);
        } catch (IllegalArgumentException gone) {
            return Words.card(id, card); // its feature was switched off since
        }
    }

    // ---- Taking the moment ----------------------------------------------------------------------

    private Moment capture(Minecraft client) {
        long now = System.currentTimeMillis();
        pollCards();
        long since = now - NoteDraft.WINDOW_MILLIS;
        var hud = mod.hud().runtime();
        List<CardLog.Shown> shown = new ArrayList<>();
        // The words as they are now; the log has them from when the card came up.
        for (var card : cards.visible()) {
            shown.add(new CardLog.Shown(card.card(), hud.text(Id.of(card.card())), card.shownAt(), 0));
        }
        shown.addAll(cards.goneSince(since));
        var draft = new NoteDraft(now, where(client), screen(client), shown, mod.services().alerts().log().since(since));
        return new Moment(draft, facts.snapshot(), mod.ticks(), picture(client));
    }

    private static CompletableFuture<NativeImage> picture(Minecraft client) {
        var picture = new CompletableFuture<NativeImage>();
        try {
            // The last finished frame, read back without waiting for the graphics card.
            Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
                if (!picture.complete(image)) {
                    image.close();
                }
            });
        } catch (RuntimeException | LinkageError e) {
            LOG.warn("Skyblock Ultimate: no picture for this note", e);
            picture.complete(null);
        }
        return picture;
    }

    private Map<String, String> where(Minecraft client) {
        var out = new LinkedHashMap<String, String>();
        var context = mod.session().context();
        out.put("place", context.onSkyblock() ? "SkyBlock" : context.onHypixel() ? "Hypixel" : "not on Hypixel");
        context.island().ifPresent(island -> out.put("island", island));
        value(out, "area", SkyblockValues.AREA);
        value(out, "profile_mode", SkyblockValues.PROFILE_MODE);
        mod.session().location().ifPresent(at -> out.put("server", at.serverName()));
        if (client.player != null) {
            out.put("position", String.format(Locale.ROOT, "%.1f %.1f %.1f", client.player.getX(),
                    client.player.getY(), client.player.getZ()));
            out.put("looking", String.format(Locale.ROOT, "%.0f %.0f", client.player.getYRot(), client.player.getXRot()));
        }
        value(out, "action_bar", mod.session().actionBar().plain());
        return out;
    }

    private void value(Map<String, String> out, String name, ValueKey<String> key) {
        value(out, name, mod.session().values().get(key).orElse(""));
    }

    private static void value(Map<String, String> out, String name, String value) {
        if (!value.isBlank()) {
            out.put(name, value);
        }
    }

    private Map<String, String> screen(Minecraft client) {
        Screen screen = client.gui.screen();
        if (screen == null || screen instanceof ChatScreen) {
            return Map.of();
        }
        var out = new LinkedHashMap<String, String>();
        out.put("title", GameTexts.of(screen.getTitle()).plain());
        out.put("class", screen.getClass().getSimpleName());
        mod.kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class).menu()
                .ifPresent(menu -> out.put("menu", String.valueOf(menu.type())));
        return out;
    }

    // ---- Saving ---------------------------------------------------------------------------------

    private void save(Moment moment, String text, List<String> about) {
        var session = session(moment);
        List<String> diagnostics;
        try {
            diagnostics = new DiagnosticsGather(mod).report().fullText().lines().toList();
        } catch (RuntimeException | LinkageError | AssertionError e) {
            diagnostics = List.of("unavailable: " + e.getClass().getSimpleName());
        }
        ZoneId zone = ZoneId.systemDefault();
        String json = moment.draft().json(text, about, session, diagnostics, zone);
        String name = moment.draft().fileName(zone);
        moment.picture().completeOnTimeout(null, 5, TimeUnit.SECONDS)
                .thenAcceptAsync(image -> write(name, json, moment.facts(), image), io);
        if (mod.playtest().running()) {
            mod.playtest().mark(text); // its own line in the step's log, and says so in chat
        }
    }

    private Map<String, String> session(Moment moment) {
        var out = new LinkedHashMap<String, String>();
        for (String id : List.of(SkyblockUltimateClient.MOD_ID, "minecraft")) {
            FabricLoader.getInstance().getModContainer(id).ifPresent(container ->
                    out.put(id, container.getMetadata().getVersion().getFriendlyString()));
        }
        var window = Minecraft.getInstance().getWindow();
        out.put("window", window.getWidth() + " x " + window.getHeight() + ", GUI scale " + window.getGuiScale());
        out.put("tick", String.valueOf(moment.tick()));
        if (mod.recorder().isRecording()) {
            out.put("recording", mod.recorder().file().getFileName().toString());
        }
        mod.playtest().playtest().current().ifPresent(step -> out.put("playtest_step", step.id()));
        return out;
    }

    /** On the IO thread. The json goes last: once it is there, the note is complete. */
    private void write(String name, String json, List<TimedFact> window, NativeImage image) {
        String problem = null;
        try (image) {
            Files.createDirectories(folder);
            String base = name;
            for (int n = 2; Files.exists(folder.resolve(base + ".json")); n++) {
                base = name + "-" + n;
            }
            if (image != null) {
                image.writeToFile(folder.resolve(base + ".png"));
            }
            AtomicFiles.write(folder.resolve(base + ".jsonl"), window.stream().map(FactCodec::encode)
                    .collect(Collectors.joining("\n", "", "\n")).getBytes(StandardCharsets.UTF_8));
            AtomicFiles.write(folder.resolve(base + ".json"), json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            problem = e.getMessage();
            LOG.error("Skyblock Ultimate could not save a note", e);
        }
        String said = problem != null ? "Note not saved: " + problem
                : image == null ? "Noted, without a picture" : "Noted";
        Minecraft.getInstance().execute(() -> mod.services().alerts().urgent(said, problem(said) ? 6 : 1.5));
    }

    private static boolean problem(String said) {
        return !said.equals("Noted");
    }

    /** Notes not yet handled: {@code tools/playtest/notes.py} moves finished ones to {@code done/}. */
    long count() {
        if (!Files.isDirectory(folder)) {
            return 0;
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> file.toString().endsWith(".json")).count();
        } catch (IOException e) {
            LOG.warn("Skyblock Ultimate could not list the notes", e);
            return 0;
        }
    }
}
