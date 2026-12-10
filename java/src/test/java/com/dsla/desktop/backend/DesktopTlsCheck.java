package com.dsla.desktop.backend;

import com.dsla.finalbench.ComparisonMain;

import java.nio.file.Path;

/** Runs the same TLS-enabled child path as the desktop, using disposable test stores. */
public final class DesktopTlsCheck {
    public static void main(String[] args) throws Exception {
        Path input = Path.of(args[0]);
        var request = new RunRequest(Engine.DISTRIBUTED, input, 2, 2, 2, 5,
                16, 16, 30, Path.of(args[1]), null, 256, "python");
        var profile = new DesktopTlsProfile(file("DSLA_TLS_IDENTITY"), file("DSLA_TLS_IDENTITY_PASSWORD_FILE"),
                file("DSLA_TLS_TRUST"), file("DSLA_TLS_TRUST_PASSWORD_FILE"));
        profile.validate();
        var result = new RunController(Path.of("."), profile).execute(request, new RunController.Cancellation(), ignored -> {});
        if (!ComparisonMain.reference(input, 5).equals(result.securityHash())) {
            throw new AssertionError("TLS desktop results differed from the sequential reference");
        }
        var audit = java.nio.file.Files.readString(result.directory().resolve("console.txt"));
        if (!audit.contains("\"event\":\"TLS_JOB_COMPLETED\"")) throw new AssertionError("Missing TLS audit completion");
        System.out.println("DSLA_DESKTOP_TLS_PASS records=" + result.snapshot().total() + " security_equivalence=true");
    }

    private static Path file(String name) {
        return Path.of(System.getenv(name));
    }
}
