package logisticspipes.utils;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class PlayerIdentifierTest {

    @Test
    void separatesPlayersWithTheSameName() {
        PlayerIdentifier first = PlayerIdentifier.get("Reused", null).setID(UUID.randomUUID());
        UUID secondId = UUID.randomUUID();
        PlayerIdentifier second = PlayerIdentifier.get("Reused", secondId);
        assertNotSame(first, second);
        assertEquals(secondId, second.getId());
    }

    @Test
    void recognizesFileNames() {
        for (String name : new String[] { "Steve", "Player_1", "Old-Name", "Old Name", "Console", "a.b" }) {
            assertTrue(PlayerIdentifier.get(name, UUID.randomUUID()).canUseUsernameAsFileName(), name);
        }
        for (String name : new String[] { "", "a/b", "a\\b", "a:b", "Con", "nul.x", "com1", "a\nb",
                UUID.randomUUID().toString() }) {
            assertFalse(PlayerIdentifier.get(name, UUID.randomUUID()).canUseUsernameAsFileName(), name);
        }
    }
}
