package io.github.maltenn.skyblockultimate.platform;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.data.Notice;
import io.github.maltenn.skyblockultimate.core.data.NoticeBoard;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shows notices from the live data repository (docs/data-repo.md, "Notices"): each one once per
 * session in chat, and warnings and critical notices as a HUD panel until the player runs
 * {@code /sbu notices dismiss}. Dismissed ids are kept in
 * {@code config/skyblockultimate/dismissed_notices.json}. Notices are plain text from the signed
 * data: no links, no formatting codes, nothing clickable.
 */
final class NoticeHost {
    private static final Logger LOG = LoggerFactory.getLogger(SkyblockUltimateClient.MOD_ID);
    private static final ValueKey<Integer> REVISION = ValueKey.of("sbu.data_notices.revision", Integer.class);
    private static final int WRAP = 60;
    private static final Gson GSON = new Gson();

    private final NoticeBoard board;
    private final Path file;
    private final Executor io;
    private final ValuePublisher<Integer> revision;
    private final List<Notice> toAnnounce = new ArrayList<>();
    private int counter;

    NoticeHost(Values values, Path configDir, Executor io) {
        this.file = configDir.resolve("dismissed_notices.json");
        this.io = io;
        this.board = new NoticeBoard(load(file));
        this.revision = values.publish(REVISION);
    }

    private static List<Id> load(Path file) {
        try {
            return AtomicFiles.read(file, AtomicFiles::isJson)
                    .map(bytes -> {
                        List<String> keys = GSON.fromJson(new String(bytes, StandardCharsets.UTF_8),
                                new TypeToken<List<String>>() { }.getType());
                        List<Id> ids = new ArrayList<>();
                        for (String key : keys == null ? List.<String>of() : keys) {
                            ids.add(Id.of(key));
                        }
                        return ids;
                    })
                    .orElse(List.of());
        } catch (IOException | RuntimeException e) {
            LOG.warn("Skyblock Ultimate could not read {}; dismissed notices show again", file, e);
            return List.of();
        }
    }

    /** Adds the panel to the HUD, top centre; it takes no space while nothing is pinned. */
    void register(Hud hud) {
        hud.add(HudWidget.builder("sbu.data_notices")
                .system() // the mod's own panel: never in the HUD editor
                .show(Show.ALWAYS) // a warning notice stays until dismissed
                .placement(Placement.screen(Anchor.TOP_CENTER, 0, 4))
                .content(values -> values.get(REVISION).map(r -> panel()).orElse(Element.EMPTY))
                .preview(REVISION, 0)
                .build());
    }

    /** New notices from the data repository; called on the client thread whenever data is applied. */
    void update(List<Notice> notices) {
        toAnnounce.addAll(board.update(notices));
        refresh();
    }

    /** Called once per tick: announces waiting notices once the player is in a world. */
    void tick() {
        if (toAnnounce.isEmpty() || Minecraft.getInstance().player == null) {
            return;
        }
        for (Notice notice : toAnnounce) {
            say(colour(notice.severity()) + "[" + notice.title() + "] §f" + notice.text()
                    + (notice.severity() == Notice.Severity.INFO ? "" : " §7(/sbu notices dismiss)"));
        }
        toAnnounce.clear();
    }

    NoticeBoard board() {
        return board;
    }

    /** @return how many notices were dismissed */
    int dismissAll() {
        int count = board.dismissAll();
        if (count > 0) {
            save();
            refresh();
        }
        return count;
    }

    private Element panel() {
        List<Element> rows = new ArrayList<>();
        for (Notice notice : board.pinned()) {
            if (!rows.isEmpty()) {
                rows.add(new Element.Spacer(0, 3));
            }
            rows.add(Ui.flat(Span.of(notice.title(), token(notice.severity()))));
            for (String line : NoticeBoard.wrap(notice.text(), WRAP)) {
                rows.add(Ui.line(line));
            }
        }
        rows.add(Ui.hint("/sbu notices dismiss"));
        return Ui.card(Element.EMPTY, rows);
    }

    private void refresh() {
        if (board.pinned().isEmpty()) {
            revision.clear();
        } else {
            revision.set(++counter);
        }
    }

    private void save() {
        List<String> keys = board.dismissed().stream().map(Id::value).toList();
        byte[] json = GSON.toJson(keys).getBytes(StandardCharsets.UTF_8);
        io.execute(() -> {
            try {
                AtomicFiles.write(file, json);
            } catch (IOException e) {
                LOG.error("Skyblock Ultimate could not save {}", file, e);
            }
        });
    }

    static String colour(Notice.Severity severity) {
        return switch (severity) {
            case CRITICAL -> "§c";
            case WARNING -> "§6";
            case INFO -> "§b";
        };
    }

    private static ColorRef token(Notice.Severity severity) {
        return switch (severity) {
            case CRITICAL -> ThemeTokens.DANGER;
            case WARNING -> ThemeTokens.ACCENT_TEXT;
            case INFO -> ThemeTokens.TEXT;
        };
    }

    private static void say(String text) {
        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.sendSystemMessage(Component.literal("[SBU] " + text));
        }
    }
}
