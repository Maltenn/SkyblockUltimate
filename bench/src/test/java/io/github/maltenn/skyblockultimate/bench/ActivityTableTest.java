package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.doing.ActivityTable;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class ActivityTableTest {
    @Test void namesFeaturesThatExist() {
        var unknown = new TreeSet<>(ActivityTable.all());
        Bench.modules().forEach(module -> module.features().forEach(feature -> unknown.remove(feature.id().toString())));
        assertTrue(unknown.isEmpty(), unknown.toString());
    }
}
