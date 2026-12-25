package io.github.maltenn.skyblockultimate.platform.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Channel;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Next;
import org.junit.jupiter.api.Test;

class ShareOfferKeyTest {
    @Test
    void withoutACardTheHintHasTheExactLine() {
        assertEquals("J again, to party: x: -421, y: 98, z: -604 | Vanquisher", ShareOfferKey.again(new Next(Id.of("combat.vanquisher"),
                "Vanquisher", Channel.PARTY, "x: -421, y: 98, z: -604 | Vanquisher", "J")));
    }
}
