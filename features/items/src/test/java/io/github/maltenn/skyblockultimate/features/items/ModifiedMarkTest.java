package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RulesRating;
import java.lang.reflect.Proxy;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModifiedMarkTest {
    @Test
    void defaultsAndNoActivationSideEffects() {
        var feature = new GeneratedModule().modules().stream().flatMap(module -> module.features().stream())
                .filter(entry -> entry.id().value().equals("items.modified_mark")).findFirst().orElseThrow();
        assertTrue(feature.enabledByDefault());
        assertEquals(RulesRating.SAFE, feature.rating());
        var settings = feature.settings().get();
        assertEquals(List.of("items.modified_mark.note", "items.modified_mark.added", "items.modified_mark.recoloured"),
                settings.stream().map(setting -> setting.id().value()).toList());
        assertEquals(List.of(true, true, false), settings.stream().map(setting -> setting.defaultValue()).toList());
        feature.factory().get().activate((FeatureContext) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[]{FeatureContext.class}, (proxy, method, args) -> fail(method.getName())));
    }
}
