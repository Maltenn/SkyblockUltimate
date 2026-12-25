package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import java.util.List;
import org.junit.jupiter.api.Test;

class SizePainterTest {
    @Test
    void theEdgeMovesAndWhatIsInsideStopsShortOfIt() {
        RecordingPainter out = new RecordingPainter();
        SizePainter half = new SizePainter().begin(out, 100, 40, 100, 30);
        half.fillRect(0, 0, 100, 40, 0, -1); // the card
        half.fillRect(0, 39, 100, 1, 0, -1); // its lower edge
        half.fillRect(5, 5, 50, 3, 0, -1); // a bar with room
        half.fillRect(5, 27, 50, 3, 0, -1); // a bar the edge has just reached
        half.text("in", 5, 10, TextStyle.BODY, -1, TextShadow.NONE);
        half.text("cut", 5, 25, TextStyle.BODY, -1, TextShadow.NONE);
        half.end();
        assertEquals(List.of("clip -1,-1 102x32",
                "fill 0,0 100x30 #FFFFFFFF",
                "fill 0,29 100x1 #FFFFFFFF",
                "fill 5,5 50x3 #FFFFFFFF",
                "fill 5,27 50x0.99 #FFFFFFFF",
                "text in 5,10 #FFFFFFFF",
                "clip -1,-1 102x28.99", "text cut 5,25 #FFFFFFFF", "unclip",
                "unclip"), out.calls);
    }
}
