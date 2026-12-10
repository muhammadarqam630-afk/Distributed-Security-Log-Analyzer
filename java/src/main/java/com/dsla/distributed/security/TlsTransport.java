package com.dsla.distributed.security;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.Objects;

/** Explicit mutual TLS transport that never falls back to plaintext. */
public final class TlsTransport {
    private static final String[] PROTOCOLS = {"TLSv1.3", "TLSv1.2"};
    private static final String SERVER_AUTH = "1.3.6.1.5.5.7.3.1";
    private static final String CLIENT_AUTH = "1.3.6.1.5.5.7.3.2";
    private final SSLContext context;

    public TlsTransport(SSLContext context) {
        this.context = Objects.requireNonNull(context);
    }

    public SSLServerSocket listener() throws IOException {
        var server = (SSLServerSocket) context.getServerSocketFactory().createServerSocket();
        server.setEnabledProtocols(PROTOCOLS);
        server.setNeedClientAuth(true);
        return server;
    }

    public SSLSocket clientSocket() throws IOException {
        var socket = (SSLSocket) context.getSocketFactory().createSocket();
        socket.setEnabledProtocols(PROTOCOLS);
        var parameters = socket.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        socket.setSSLParameters(parameters);
        return socket;
    }

    public static void authenticateWorker(SSLSocket socket, InetSocketAddress endpoint) throws IOException {
        X509Certificate certificate = authenticate(socket, SERVER_AUTH);
        String ip = endpoint.getAddress().getHostAddress();
        try {
            var names = certificate.getSubjectAlternativeNames();
            if (names != null && names.stream().anyMatch(name -> name.size() == 2
                    && Integer.valueOf(7).equals(name.get(0)) && ip.equals(name.get(1)))) {
                return;
            }
        } catch (CertificateException invalid) {
            throw rejected("Invalid worker certificate", invalid);
        }
        throw rejected("Worker certificate does not match the configured IP address", null);
    }

    public static void authenticateCoordinator(Socket socket) throws IOException {
        if (socket instanceof SSLSocket tls) {
            authenticate(tls, CLIENT_AUTH);
        }
    }

    private static X509Certificate authenticate(SSLSocket socket, String usage) throws IOException {
        socket.startHandshake();
        var peer = socket.getSession().getPeerCertificates();
        if (peer.length == 0 || !(peer[0] instanceof X509Certificate certificate)) {
            throw rejected("Peer did not present an X.509 certificate", null);
        }
        try {
            certificate.checkValidity();
            var usages = certificate.getExtendedKeyUsage();
            if (usages == null || !usages.contains(usage)) {
                throw rejected("Peer certificate is not valid for its configured TLS role", null);
            }
        } catch (CertificateException invalid) {
            throw rejected("Peer certificate failed validity checks", invalid);
        }
        return certificate;
    }

    private static SSLHandshakeException rejected(String message, Throwable cause) {
        var error = new SSLHandshakeException(message);
        if (cause != null) {
            error.initCause(cause);
        }
        return error;
    }
}
