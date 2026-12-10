package com.dsla.distributed.security;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Arrays;

/** Builds an isolated JSSE context from explicit PKCS#12 stores. */
public final class TlsMaterial {
    private static final int MAX_STORE_BYTES = 4 * 1024 * 1024;

    private TlsMaterial() {}

    public static SSLContext load(Path identityStore, Path identityPassword,
                                  Path trustStore, Path trustPassword) throws IOException {
        char[] identity = SecretFiles.password(identityPassword);
        char[] trust = null;
        try {
            trust = SecretFiles.password(trustPassword);
            SecretFiles.requirePrivate(identityStore);
            var keys = readStore(identityStore, identity);
            var authorities = readStore(trustStore, trust);
            requireIdentity(keys);
            requireTrustAnchors(authorities);
            var keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagers.init(keys, identity);
            var trustManagers = TrustManagerFactory.getInstance("PKIX");
            trustManagers.init(authorities);
            var context = SSLContext.getInstance("TLS");
            context.init(keyManagers.getKeyManagers(), trustManagers.getTrustManagers(), null);
            return context;
        } catch (GeneralSecurityException | IOException failure) {
            throw new IOException("Could not initialize TLS identity or trust material", failure);
        } finally {
            Arrays.fill(identity, '\0');
            if (trust != null) {
                Arrays.fill(trust, '\0');
            }
        }
    }

    private static KeyStore readStore(Path path, char[] password) throws IOException, GeneralSecurityException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("TLS store must be a regular file");
        }
        byte[] contents;
        try (var input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            contents = input.readNBytes(MAX_STORE_BYTES + 1);
        }
        try {
            if (contents.length > MAX_STORE_BYTES) {
                throw new IOException("TLS store exceeds the size limit");
            }
            var store = KeyStore.getInstance("PKCS12");
            store.load(new ByteArrayInputStream(contents), password);
            return store;
        } finally {
            Arrays.fill(contents, (byte) 0);
        }
    }

    private static void requireIdentity(KeyStore store) throws GeneralSecurityException {
        for (var aliases = store.aliases(); aliases.hasMoreElements(); ) {
            if (store.entryInstanceOf(aliases.nextElement(), KeyStore.PrivateKeyEntry.class)) {
                return;
            }
        }
        throw new GeneralSecurityException("TLS identity store needs a private key and certificate chain");
    }

    private static void requireTrustAnchors(KeyStore store) throws GeneralSecurityException {
        boolean anchor = false;
        for (var aliases = store.aliases(); aliases.hasMoreElements(); ) {
            if (!store.isCertificateEntry(aliases.nextElement())) {
                throw new GeneralSecurityException("TLS trust store may contain only trusted certificates");
            }
            anchor = true;
        }
        if (!anchor) {
            throw new GeneralSecurityException("TLS trust store is empty");
        }
    }
}
