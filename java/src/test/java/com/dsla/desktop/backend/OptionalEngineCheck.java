package com.dsla.desktop.backend;

import com.dsla.finalbench.ComparisonMain;

import java.nio.file.Path;

/** Executes an installed optional engine through the same desktop result checks. */
public final class OptionalEngineCheck {
    public static void main(String[] args) throws Exception {
        if (args.length < 1 || args.length > 2) throw new IllegalArgumentException("Use MPI or CUDA <executable>");
        Engine engine = Engine.valueOf(args[0]);
        if ((engine == Engine.MPI && args.length != 1) || (engine == Engine.CUDA && args.length != 2)
                || (engine != Engine.MPI && engine != Engine.CUDA)) {
            throw new IllegalArgumentException("Use MPI or CUDA <executable>");
        }
        Path root = Path.of(".").toAbsolutePath();
        Path dataset = root.resolve("datasets/sample/auth_sample.csv");
        Path executable = args.length == 2 ? Path.of(args[1]) : null;
        Path python = Path.of(System.getenv().getOrDefault("DSLA_PYTHON", "python"));
        var request = new RunRequest(engine, dataset, 2, 2, 2, 5, 16, 16, 60, null, executable,
                256, python.toString());
        var result = new RunController(root).execute(request, new RunController.Cancellation(), ignored -> {});
        if (!ComparisonMain.reference(dataset, 5).equals(result.securityHash())) {
            throw new AssertionError("Optional engine produced different findings");
        }
        System.out.printf("DSLA_DESKTOP_OPTIONAL_PASS engine=%s records=%d alerts=%d%n",
                engine.name(), result.snapshot().total(), result.snapshot().alertCount());
    }
}
