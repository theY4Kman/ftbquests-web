package io.github.they4kman.ftbquestsweb.icon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.IconAnimation;
import io.github.they4kman.ftbquestsweb.extract.BookExtractor;
import java.util.List;
import org.junit.jupiter.api.Test;

class FtbIconsTest {
    @Test
    void sameIconSameId() {
        IconRegistry<Icon> r = FtbIcons.newRegistry();
        List<String> a = r.ref(Color4I.rgb(0xff0000));
        assertEquals(1, a.size());
        assertEquals(a, r.ref(Color4I.rgb(0xff0000)));
        assertNotEquals(a, r.ref(Color4I.rgb(0x00ff00)));
        assertTrue(r.get(a.get(0)).isPresent());
    }

    @Test
    void animationFrames() {
        IconRegistry<Icon> r = FtbIcons.newRegistry();
        Icon a = Color4I.rgb(0x111111);
        Icon b = Color4I.rgb(0x222222);
        List<String> ids = r.ref(IconAnimation.fromList(List.of(a, b), false));
        assertEquals(List.of(r.ref(a).get(0), r.ref(b).get(0)), ids);
    }

    @Test
    void emptyIcon() {
        assertEquals(List.of(), FtbIcons.newRegistry().ref(Icon.empty()));
    }

    @Test
    void flexCheckIconKeepsItsId() {
        // Regression: a fresh CheckIcon per flush has identity equality and minted a new id every flush.
        IconRegistry<Icon> r = FtbIcons.newRegistry();
        assertEquals(r.ref(BookExtractor.flexCheckIcon()), r.ref(BookExtractor.flexCheckIcon()));
    }
}
