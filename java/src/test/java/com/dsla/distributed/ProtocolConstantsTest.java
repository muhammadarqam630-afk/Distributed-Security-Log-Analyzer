
package com.dsla.distributed;

import com.dsla.distributed.protocol.ProtocolConstants;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProtocolConstantsTest {

    @Test
    void magicRepresentsDsla() {

        assertEquals(
                0x44534C41,
                ProtocolConstants.MAGIC
        );
    }

    @Test
    void versionIsOne() {

        assertEquals(
                1,
                ProtocolConstants.VERSION
        );
    }

    @Test
    void messageTypesAreDistinct() {

        assertNotEquals(
                ProtocolConstants.TASK_MESSAGE,
                ProtocolConstants.RESPONSE_MESSAGE
        );
    }

    @Test
    void headerContainsElevenBytes() {

        assertEquals(
                4 + 2 + 1 + 4,
                ProtocolConstants.HEADER_BYTES
        );
    }

    @Test
    void resourceLimitsAreCorrect() {

        assertEquals(
                16 * 1024 * 1024,
                ProtocolConstants.MAX_PAYLOAD_BYTES
        );

        assertEquals(
                4096,
                ProtocolConstants.MAX_RECORDS_PER_TASK
        );

        assertEquals(
                256,
                ProtocolConstants.MAX_STRING_BYTES
        );

        assertEquals(
                4096,
                ProtocolConstants.MAX_MAP_ENTRIES
        );

        assertEquals(
                32,
                ProtocolConstants.MAX_PARALLELISM
        );
    }
}
