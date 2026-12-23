package io.github.maltenn.skyblockultimate.platform.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.fail;

import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Place;
import io.github.maltenn.skyblockultimate.api.text.TextRewrites.Rule;
import io.github.maltenn.skyblockultimate.core.text.TextRewriteStore;
import io.github.maltenn.skyblockultimate.platform.capture.TextRewriteHook;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NameTagTextHookTest {
    @TempDir
    Path folder;
    private TextRewriteStore store;

    @BeforeAll
    static void game() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void rule() {
        store = new TextRewriteStore(folder, Runnable::run, e -> fail(e));
        TextRewriteHook.install(store);
        store.account(UUID.randomUUID());
        store.activate();
        store.save(List.of(new Rule("Zombie", "Big Zombie", false, true, Set.of(Place.NAME_TAG), true)));
    }

    @AfterEach
    void close() {
        store.save(List.of());
    }

    @Test
    void aNameThatNeverPassedTheRendererIsReplaced() {
        var state = new EntityRenderState();
        NameTagTextHook.extracting();
        state.nameTag = Component.literal("Zombie");
        NameTagTextHook.culled(null, state);
        assertEquals("Big Zombie", state.nameTag.getString());
    }

    /** Skyblocker puts its own component in after our hook. */
    @Test
    void aNameAnotherModChangedAfterUsIsNotReplacedTwice() {
        var state = new EntityRenderState();
        NameTagTextHook.extracting();
        Component ours = NameTagTextHook.replace(null, Component.literal("Zombie"));
        Component theirs = Component.literal("* ").append(ours);
        state.nameTag = theirs;
        NameTagTextHook.culled(null, state);
        assertSame(theirs, state.nameTag);
    }
}
