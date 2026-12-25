package io.github.maltenn.skyblockultimate.platform.ui;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.mojang.blaze3d.Blaze3D;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.custom.CustomContent;
import io.github.maltenn.skyblockultimate.core.pack.PackCode;
import io.github.maltenn.skyblockultimate.core.pack.Packs;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import io.github.maltenn.skyblockultimate.core.setting.StyleCode.BadCode;
import io.github.maltenn.skyblockultimate.core.storage.AtomicFiles;
import io.github.maltenn.skyblockultimate.core.studio.PackPage;
import io.github.maltenn.skyblockultimate.core.world.WaypointStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.locale.Language;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One pack of the player's setup ({@code /sbu pack}). The page is tested in {@code core.studio}; here are the
 * files: a pack is saved in the packs folder, and one dropped on the window is shown like a pasted code.
 */
public final class PackScreen extends PageScreen<PackPage> {
    private static final Logger LOG = LoggerFactory.getLogger("skyblockultimate");

    PackScreen(PackDesk desk) {
        this(desk, new Bridge(desk));
    }

    private PackScreen(PackDesk desk, Bridge files) {
        super("Pack", desk.host(), new PackPage(desk.packs(), StudioScreen.names(), files), desk.back());
        files.screen = this;
    }

    /** What packs are made of in this game. */
    public static Packs packs(Kernel kernel, HudHost host, CustomContent custom, WaypointStore waypoints, Path config) {
        return new Packs(kernel.settings(), new Catalog(kernel), host.layout(), custom, waypoints, new Worn(kernel.settings()),
                config.resolve("pack-backups"), () -> {
                    kernel.features().refresh();
                    host.save();
                }, problem -> LOG.warn("Skyblock Ultimate: {}", problem));
    }

    /** The settings by the names a player knows. They are made before the game has read its language, so not before they are asked for. */
    private static final class Catalog implements Supplier<SettingsCatalog> {
        private final Kernel kernel;
        private Language language;
        private SettingsCatalog catalog;

        Catalog(Kernel kernel) {
            this.kernel = kernel;
        }

        @Override
        public SettingsCatalog get() {
            if (catalog == null || language != Language.getInstance()) {
                language = Language.getInstance();
                catalog = new SettingsCatalog(kernel.modules(), (key, fallback) -> {
                    String full = "skyblockultimate." + key;
                    String text = Words.of(full);
                    return text.equals(full) ? fallback : text;
                });
            }
            return catalog;
        }
    }

    /** The same screen with what a code holds, asking whether to add it. */
    public PackScreen with(String code) {
        page().paste(code);
        return this;
    }

    /** Shows what a file holds, or why it cannot be read. */
    public void open(Path file) {
        String text;
        try (var in = Files.newInputStream(file)) {
            text = new String(in.readNBytes(PackCode.MAX_CODE + 1), UTF_8);
        } catch (IOException e) {
            text = " ";
        }
        page().paste(text);
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        if (!files.isEmpty()) open(files.getFirst());
    }

    @Override
    io.github.maltenn.skyblockultimate.core.ui.widget.Component first() {
        return page().first();
    }

    private record Worn(SettingsStore settings) implements Packs.Look {
        @Override
        public String code() {
            return Styles.code(settings);
        }

        @Override
        public Optional<String> name(String code) {
            try {
                return Optional.of(Looks.name(Styles.read(code).look()));
            } catch (BadCode e) {
                return Optional.empty();
            }
        }

        @Override
        public void wear(String code) {
            try {
                Styles.tryOn(settings, Styles.read(code));
            } catch (BadCode e) {
                throw new IllegalArgumentException(e.getMessage());
            }
        }

        @Override
        public String rest() {
            return Styles.rest(settings);
        }

        @Override
        public void rest(String before) {
            Styles.rest(settings, before);
        }

        @Override
        public void replaced(String code) {
            Styles.replaced(code);
        }
    }

    private static final class Bridge implements PackPage.Host {
        private final PackDesk desk;
        private final SettingsStore settings;
        private final Path folder;
        private PackScreen screen;

        Bridge(PackDesk desk) {
            this.desk = desk;
            settings = desk.host().kernel().settings();
            folder = desk.folder();
        }

        @Override
        public void browse() {
            desk.open(desk.browse());
        }

        @Override
        public void tried() {
            desk.open(new TryScreen(desk));
        }

        @Override
        public String save(String code) {
            String name = "sbu-pack-" + LocalDate.now();
            Path file = folder.resolve(name + ".txt");
            try {
                Files.createDirectories(folder);
                for (int i = 2; Files.exists(file); i++) file = folder.resolve(name + "-" + i + ".txt");
                AtomicFiles.write(file, code.getBytes(UTF_8));
            } catch (IOException e) {
                LOG.warn("Skyblock Ultimate could not save a pack", e);
                return "The file could not be saved";
            }
            try {
                Blaze3D.openPath(folder);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Skyblock Ultimate could not open {}", folder, e);
            }
            return "Saved " + file.getFileName() + " in the packs folder. A friend drops it on this screen";
        }

        @Override
        public String look(String code) {
            return new Worn(settings).name(code).map(name -> name + " with its colors, cards and menus").orElse("");
        }

        @Override
        public void close() {
            screen.onClose();
        }
    }
}
