package io.github.maltenn.skyblockultimate.core.alert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.TickScheduler;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Whatever way a feature speaks, it is known who spoke: chat shows it on the mod's name, /sbu recent in its list. */
class AlertSpeakerTest {
    private static final Id FEATURE = Id.of("garden.pests");

    private final ClientThread thread = new ClientThread();
    private final List<ChatLine> chat = new ArrayList<>();
    private final AtomicInteger flashes = new AtomicInteger();
    private final AlertCenter alerts;

    AlertSpeakerTest() {
        thread.bindToCurrentThread();
        alerts = new AlertCenter(thread, new ValueRegistry(thread), new TickScheduler(thread, (owner, during, error) -> {
            throw new AssertionError(error);
        }).scopedTo(Id.of("test")));
        alerts.setOutput(new ClientOutput() {
            @Override
            public void chat(String text) {
                throw new AssertionError("a line without the one who wrote it: " + text);
            }

            @Override
            public void write(ChatLine line) {
                chat.add(line);
            }

            @Override
            public void sound(Alerts.Sound sound) {
            }

            @Override
            public void attention() {
                flashes.incrementAndGet();
            }
        });
    }

    private static Object sample(Class<?> type) {
        if (type == String.class) return "words";
        if (type == double.class) return 2.0;
        if (type == int.class) return 2;
        if (type == long.class) return 2L;
        if (type == boolean.class) return true;
        if (type == Alerts.Sound.class) return Alerts.Sound.PING;
        if (type == SoundChoice.class) return SoundChoice.of(Alerts.Sound.PING);
        throw new AssertionError("Add a sample for " + type);
    }

    @Test
    void everyWayToSpeakCarriesTheFeature() throws ReflectiveOperationException {
        var speaker = alerts.forFeature(FEATURE);
        int ways = 0;
        for (Method method : Alerts.class.getMethods()) {
            if (Modifier.isStatic(method.getModifiers())) continue;
            // One it does not have itself would run as the mod.
            var own = speaker.getClass().getMethod(method.getName(), method.getParameterTypes());
            assertEquals(speaker.getClass(), own.getDeclaringClass(), method + " is missing in AlertCenter.forFeature");
            own.setAccessible(true);
            own.invoke(speaker, Arrays.stream(method.getParameterTypes()).map(AlertSpeakerTest::sample).toArray());
            ways++;
        }
        assertTrue(ways > 8);
        assertFalse(chat.isEmpty());
        for (ChatLine line : chat) assertEquals(FEATURE.value(), line.feature(), line.toString());
        for (var entry : alerts.log().since(0)) assertEquals(FEATURE.value(), entry.feature(), entry.toString());
        chat.clear();
        alerts.chat("words");
        assertEquals(List.of(ChatLine.mod("words")), chat, "the mod itself again");
    }

    @Test
    void aButtonAndARuleSayWhoseTheyAre() {
        alerts.button(FEATURE, "3 Coal left", "Fetch 1", "/sbu do 1");
        alerts.ruleChat("My drops", "Nice");
        assertEquals(List.of(new ChatLine(FEATURE.value(), "", "3 Coal left", "", "Fetch 1", "/sbu do 1"),
                new ChatLine("", "My drops", "Nice", "", "", "")), chat);
        assertEquals("[SBU] Nice", chat.getLast().plain());
    }

    @Test
    void theTaskbarFlashesOnlyForWhoWantsIt() {
        alerts.forFeature(FEATURE).attention();
        assertEquals(0, flashes.get());
        alerts.setFlash(() -> true);
        alerts.forFeature(FEATURE).attention();
        assertEquals(1, flashes.get());
    }
}
