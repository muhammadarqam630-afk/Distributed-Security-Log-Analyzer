package com.dsla.distributed.security;

import org.junit.jupiter.api.Test;
import java.util.Set;
import javax.net.ssl.SSLContext;

import static org.junit.jupiter.api.Assertions.*;

class TlsTransportTest {
    @Test
    void requiresClientCertificatesAndUsesModernTlsVersions() throws Exception {
        var transport = new TlsTransport(SSLContext.getDefault());
        var protocols = Set.of("TLSv1.3", "TLSv1.2");
        try (var server = transport.listener(); var client = transport.clientSocket()) {
            assertTrue(server.getNeedClientAuth());
            assertEquals(protocols, Set.of(server.getEnabledProtocols()));
            assertEquals(protocols, Set.of(client.getEnabledProtocols()));
            assertEquals("HTTPS", client.getSSLParameters().getEndpointIdentificationAlgorithm());
        }
    }
}
