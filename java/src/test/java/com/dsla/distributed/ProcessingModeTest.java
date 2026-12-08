
package com.dsla.distributed;

import com.dsla.distributed.model.ProcessingMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProcessingModeTest {

    @Test
    void sequentialCodeIsStable() {

        assertEquals(
                1,
                ProcessingMode.SEQUENTIAL.wireCode()
        );
    }

    @Test
    void multithreadedCodeIsStable() {

        assertEquals(
                2,
                ProcessingMode.MULTITHREADED.wireCode()
        );
    }

    @Test
    void forkJoinCodeIsStable() {

        assertEquals(
                3,
                ProcessingMode.FORK_JOIN.wireCode()
        );
    }

    @Test
    void everyModeRoundTrips() {

        for (ProcessingMode mode
                : ProcessingMode.values()) {

            assertEquals(
                    mode,
                    ProcessingMode.fromWireCode(
                            mode.wireCode()
                    )
            );
        }
    }

    @Test
    void rejectsUnknownModes() {

        for (int code : new int[]{
                -1, 0, 4, 255
        }) {

            assertThrows(
                    IllegalArgumentException.class,
                    () -> ProcessingMode
                            .fromWireCode(code)
            );
        }
    }
}
