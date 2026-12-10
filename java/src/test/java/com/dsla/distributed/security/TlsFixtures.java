package com.dsla.distributed.security;

import javax.net.ssl.SSLContext;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.util.concurrent.TimeUnit;

final class TlsFixtures {
    // Test-only credentials for keys generated under the JUnit temporary directory.
    private static final String PASSWORD = "fixture-password";

    record Identity(Path store, Path password, Certificate certificate) {
        SSLContext trusts(Path path, Certificate peer) throws Exception {
            Path trust = trustStore(path, peer);
            return TlsMaterial.load(store, password, trust, password);
        }
    }

    static Identity identity(Path directory, String name, String ip, String usage) throws Exception {
        Path store = directory.resolve(name + ".p12");
        Path passwordFile = directory.resolve(name + ".password");
        Files.writeString(passwordFile, PASSWORD);
        protect(passwordFile);
        String executable = System.getProperty("os.name").startsWith("Windows") ? "keytool.exe" : "keytool";
        Path keytool = Path.of(System.getProperty("java.home"), "bin", executable);
        Path log = directory.resolve(name + ".keytool.txt");
        var process = new ProcessBuilder(keytool.toString(), "-genkeypair", "-alias", name,
                "-keyalg", "EC", "-groupname", "secp256r1", "-dname", "CN=" + name,
                "-validity", "7", "-ext", "SAN=ip:" + ip + ",uri:urn:dsla:worker:" + name, "-ext", "EKU=" + usage,
                "-storetype", "PKCS12", "-keystore", store.toString(),
                "-storepass", PASSWORD, "-noprompt").redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if (!process.waitFor(20, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IllegalStateException("Test key generation timed out");
        }
        if (process.exitValue() != 0) {
            throw new IllegalStateException(Files.readString(log));
        }
        protect(store);
        var keys = KeyStore.getInstance("PKCS12");
        try (var input = Files.newInputStream(store)) {
            keys.load(input, PASSWORD.toCharArray());
        }
        return new Identity(store, passwordFile, keys.getCertificate(name));
    }

    static Path trustStore(Path path, Certificate certificate) throws Exception {
        var store = KeyStore.getInstance("PKCS12");
        store.load(null, PASSWORD.toCharArray());
        if (certificate != null) {
            store.setCertificateEntry("peer", certificate);
        }
        try (var output = Files.newOutputStream(path)) {
            store.store(output, PASSWORD.toCharArray());
        }
        return path;
    }

    static void protect(Path path) throws java.io.IOException {
        if (Files.getFileStore(path).supportsFileAttributeView("posix")) {
            Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"));
        }
    }
}
