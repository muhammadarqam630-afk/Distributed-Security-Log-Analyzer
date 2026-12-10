package com.dsla.distributed.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TlsMaterialTest {
    @TempDir Path directory;

    @Test
    void requiresExplicitNonemptyTrustAndAnUnlockableIdentity() throws Exception {
        var identity = TlsFixtures.identity(directory, "identity", "127.0.0.1", "serverAuth");
        var trust = TlsFixtures.trustStore(directory.resolve("trust.p12"), identity.certificate());
        assertNotNull(TlsMaterial.load(identity.store(), identity.password(), trust, identity.password()));
        var empty = TlsFixtures.trustStore(directory.resolve("empty.p12"), null);
        assertThrows(IOException.class, () -> TlsMaterial.load(identity.store(), identity.password(),
                empty, identity.password()));
        var wrong = Files.writeString(directory.resolve("wrong"), "incorrect");
        TlsFixtures.protect(wrong);
        assertThrows(IOException.class, () -> TlsMaterial.load(identity.store(), wrong, trust, identity.password()));
        assertThrows(IOException.class, () -> TlsMaterial.load(identity.store(), identity.password(),
                identity.store(), identity.password()));
    }
}
