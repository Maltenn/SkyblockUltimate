package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.text.ChatMotionRegistry;
import net.minecraft.client.gui.ActiveTextCollector.Parameters;
import org.joml.Matrix3x2f;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ChatMotionHookTest {
    @AfterEach
    void clear() {
        ChatMotionHook.install(null);
    }

    @Test
    void scaledClipStaysPutAndHitsUseOnlyPaintedTravel() {
        var text = new Parameters(new Matrix3x2f().scale(2).translate(4, 0));
        ChatMotionHook.frame(9, 640, 440, 2, 240);
        assertSame(text, ChatMotionHook.hit(text));
        var line = ChatMotionHook.draw(text);
        assertEquals(18f, line.pose().m21());
        assertEquals(400, line.scissor().bottom());
        assertEquals(0, line.scissor().left());
        assertEquals(line, ChatMotionHook.hit(text));
        ChatMotionHook.reset();
        assertSame(text, ChatMotionHook.draw(text));
        assertSame(text, ChatMotionHook.hit(text));
    }

    @Test
    void liftedChatNeverClipsOutsideTheWindow() {
        ChatMotionHook.frame(9, 640, 360, 1, 320);
        var line = ChatMotionHook.draw(new Parameters(new Matrix3x2f().translate(4, -12)));
        assertEquals(0, line.scissor().top());
        assertEquals(0, line.scissor().left());
        assertEquals(308, line.scissor().bottom());
        var wide = ChatMotionHook.draw(new Parameters(new Matrix3x2f().translate(400, 0)));
        assertEquals(640, wide.scissor().right());
        ChatMotionHook.reset();
    }

    @Test
    void refreshBetweenArrivalAndInsertionCancelsRepeat() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var motion = new ChatMotionRegistry(thread, () -> 0);
        motion.apply(true, true, 120);
        ChatMotionHook.install(motion);
        ChatMotionHook.beginArrival();
        ChatMotionHook.finishArrival(1, 2, 0);
        assertEquals(2f, ChatMotionHook.sample(0));
        ChatMotionHook.beginArrival();
        ChatMotionHook.reset();
        ChatMotionHook.finishArrival(2, 1, 0);
        assertEquals(0f, ChatMotionHook.sample(0));
        ChatMotionHook.beginArrival();
        ChatMotionHook.finishArrival(3, 1, 4);
        assertEquals(0f, ChatMotionHook.sample(0));
    }
}
