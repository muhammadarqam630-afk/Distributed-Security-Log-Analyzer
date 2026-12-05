
package com.dsla.producerconsumer;

import com.dsla.model.LogEntry;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QueueMessageTest {

    private LogEntry log() {

        return new LogEntry(
                "2026-11-25 10:00:01",
                "192.168.1.10",
                "admin",
                "FAILED"
        );
    }

    @Test
    void shouldCreateDataMessage() {

        LogEntry entry = log();

        QueueMessage message =
                QueueMessage.data(5, entry);

        assertEquals(5, message.index());

        assertSame(entry, message.log());

        assertFalse(message.termination());
    }

    @Test
    void shouldCreateTerminationMessage() {

        QueueMessage message =
                QueueMessage.poisonPill();

        assertTrue(message.termination());

        assertEquals(-1, message.index());

        assertNull(message.log());
    }

    @Test
    void shouldRejectNegativeDataIndex() {

        assertThrows(
                IllegalArgumentException.class,
                () -> QueueMessage.data(-1, log())
        );
    }

    @Test
    void shouldRejectNullData() {

        assertThrows(
                NullPointerException.class,
                () -> QueueMessage.data(0, null)
        );
    }

    @Test
    void shouldRejectInvalidTerminationMessage() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new QueueMessage(0, log(), true)
        );
    }
}
