package io.github.they4kman.ftbquestsweb;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SmokeTest {
    @Test
    void configDefaults() {
        assertEquals(8765, WebConfig.PORT.getDefault());
        assertEquals("127.0.0.1", WebConfig.BIND_ADDRESS.getDefault());
    }
}
