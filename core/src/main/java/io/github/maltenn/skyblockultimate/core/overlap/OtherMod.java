package io.github.maltenn.skyblockultimate.core.overlap;

import java.util.Optional;

/** The SkyBlock mods whose settings we can read, to see what a player would get twice. */
public enum OtherMod {
    SKYHANNI("skyhanni", "SkyHanni", "skyhanni/config.json", "/sh"),
    SKYBLOCKER("skyblocker", "Skyblocker", "skyblocker.json", "/skyblocker config"),
    SBO("sbo", "SBO", "sbo/config.jsonc", "/sbo");

    /** The id in its fabric.mod.json, also its name in our table. */
    public final String id;
    public final String title;
    /** Its settings, inside the config folder. */
    public final String file;
    /** What the player types to open its settings. */
    public final String command;

    OtherMod(String id, String title, String file, String command) {
        this.id = id;
        this.title = title;
        this.file = file;
        this.command = command;
    }

    static Optional<OtherMod> of(String id) {
        for (OtherMod mod : values()) if (mod.id.equals(id)) return Optional.of(mod);
        return Optional.empty();
    }
}
