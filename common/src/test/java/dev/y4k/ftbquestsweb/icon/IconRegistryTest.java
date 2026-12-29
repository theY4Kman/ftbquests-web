package dev.y4k.ftbquestsweb.icon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class IconRegistryTest {
    /** Icons are strings; "a+b" is an animation of "a" and "b"; "" is empty. */
    private static IconRegistry<String> registry(int large) {
        return new IconRegistry<>(icon -> icon.contains("+") ? List.of(icon.split("\\+")) : null, String::isEmpty, large);
    }

    private static IconRegistry<String> registry() {
        return registry(IconRegistry.LARGE);
    }

    @Test
    void sameIconSameId() {
        IconRegistry<String> r = registry();
        List<String> a = r.ref("red");
        assertEquals(1, a.size());
        assertEquals(a, r.ref("red"));
        assertNotEquals(a, r.ref("green"));
        assertTrue(r.get(a.get(0)).isPresent());
    }

    @Test
    void animationFrames() {
        IconRegistry<String> r = registry();
        assertEquals(List.of(r.ref("a").get(0), r.ref("b").get(0)), r.ref("a+b"));
    }

    @Test
    void emptyIcon() {
        assertEquals(List.of(), registry().ref(""));
    }

    @Test
    void clearForgets() {
        IconRegistry<String> r = registry();
        String id = r.ref("x").get(0);
        r.clear();
        assertTrue(r.get(id).isEmpty());
    }

    @Test
    void warnsOnceWhenGrowingPastLimit() {
        IconRegistry<String> r = registry(3);
        for (int i = 0; i < 3; i++) {
            r.ref("i" + i);
        }
        assertFalse(r.warnedLarge());
        r.ref("more");
        assertTrue(r.warnedLarge());
        r.clear();
        assertTrue(r.warnedLarge(), "warns at most once per session");
    }

    @Test
    void valueKeysAndOpaqueIconsShareOneLimitAndResetTogether() {
        IconRegistry<Object> r = new IconRegistry<>(i -> null, i -> false,
                i -> i instanceof String s ? s : null, 2);
        Object opaque = new Object();
        assertEquals(List.of("i0"), r.ref("red"));
        assertEquals(List.of("i1"), r.ref(opaque));
        assertEquals(List.of("i0"), r.ref(new String("red")));
        assertTrue(r.ref("green").isEmpty());
        assertEquals(List.of("i1"), r.ref(opaque));
        r.clear();
        assertEquals(List.of("i2"), r.ref("red"));
        assertEquals(List.of("i3"), r.ref(opaque));
    }

    @Test
    void opaqueIconsNeverInvokeObjectMethods() {
        class Hostile {
            @Override public int hashCode() { throw new AssertionError(); }
            @Override public boolean equals(Object other) { throw new AssertionError(); }
            @Override public String toString() { throw new AssertionError(); }
        }
        IconRegistry<Hostile> r = new IconRegistry<>(i -> null, i -> false, i -> null, 2);
        Hostile first = new Hostile();
        assertEquals(List.of("i0"), r.ref(first));
        assertEquals(List.of("i1"), r.ref(new Hostile()));
        for (int i = 0; i < 10000; i++) {
            assertTrue(r.ref(new Hostile()).isEmpty());
        }
        assertEquals(List.of("i0"), r.ref(first));
        assertTrue(r.warnedLarge());
        assertTrue(r.get("i2").isEmpty());
        r.clear();
        assertTrue(r.get("i0").isEmpty());
        assertEquals(List.of("i2"), r.ref(first));
    }
}
