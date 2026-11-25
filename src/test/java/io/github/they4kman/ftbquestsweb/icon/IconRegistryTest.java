package io.github.they4kman.ftbquestsweb.icon;

import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.IconAnimation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IconRegistryTest {
    @Test
    void sameIconSameId() {
        IconRegistry r = new IconRegistry();
        List<String> a = r.ref(Color4I.rgb(0xff0000));
        List<String> b = r.ref(Color4I.rgb(0xff0000));
        assertEquals(1, a.size());
        assertEquals(a, b);
        assertNotEquals(a, r.ref(Color4I.rgb(0x00ff00)));
        assertTrue(r.get(a.get(0)).isPresent());
    }

    @Test
    void animationFrames() {
        IconRegistry r = new IconRegistry();
        Icon a = Color4I.rgb(0x111111);
        Icon b = Color4I.rgb(0x222222);
        List<String> ids = r.ref(IconAnimation.fromList(List.of(a, b), false));
        assertEquals(List.of(r.ref(a).get(0), r.ref(b).get(0)), ids);
    }

    @Test
    void emptyIcon() {
        assertEquals(List.of(), new IconRegistry().ref(Icon.empty()));
    }

    @Test
    void clearForgets() {
        IconRegistry r = new IconRegistry();
        String id = r.ref(Color4I.rgb(0x123456)).get(0);
        r.clear();
        assertTrue(r.get(id).isEmpty());
    }

    @Test
    void warnsOnceWhenGrowingPastLimit() {
        IconRegistry r = new IconRegistry(3);
        for (int i = 0; i < 3; i++) {
            r.ref(Color4I.rgb(i + 1));
        }
        assertFalse(r.warnedLarge());
        r.ref(Color4I.rgb(0x10));
        assertTrue(r.warnedLarge());
        r.clear();
        assertTrue(r.warnedLarge(), "warns at most once per session");
    }

    @Test
    void flexCheckIconKeepsItsId() {
        // Regression: a fresh CheckIcon per flush has identity equality and minted a new id every flush.
        IconRegistry r = new IconRegistry();
        assertEquals(r.ref(io.github.they4kman.ftbquestsweb.extract.BookExtractor.flexCheckIcon()),
                r.ref(io.github.they4kman.ftbquestsweb.extract.BookExtractor.flexCheckIcon()));
    }
}
