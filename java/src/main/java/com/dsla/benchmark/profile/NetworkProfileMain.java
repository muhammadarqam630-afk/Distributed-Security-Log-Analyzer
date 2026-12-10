package com.dsla.benchmark.profile;

import com.dsla.benchmark.phase6.NetworkProbe;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Measures the existing echo protocol over a real loopback TCP connection. */
public final class NetworkProfileMain {
    private static final int[] SIZES = {32, 1024, 65_536, 1_048_576};

    private NetworkProfileMain() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 3) {
            throw new IllegalArgumentException("Usage: NetworkProfileMain OUTPUT WARMUPS RUNS");
        }
        Path output = Path.of(args[0]);
        if (Files.exists(output)) {
            throw new IllegalArgumentException("Network output already exists");
        }
        var samples = loopback(Integer.parseInt(args[1]), Integer.parseInt(args[2]));
        try (var writer = Files.newBufferedWriter(output, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            ProfileCsv.row(writer, "schema_version", "scope", "bytes", "trial", "rtt_ms", "roundtrip_payload_mbps");
            for (var sample : samples) {
                ProfileCsv.row(writer, ProfileCsv.VERSION, "tcp_loopback", sample.bytes(), sample.run(),
                        sample.rttMs(), sample.roundTripPayloadMbps());
            }
        }
    }

    static List<NetworkProbe.Sample> loopback(int warmups, int runs) throws Exception {
        if (warmups < 0 || warmups > 20 || runs < 1 || runs > 100) {
            throw new IllegalArgumentException("Invalid network benchmark run count");
        }
        var executor = Executors.newSingleThreadExecutor();
        try (var listener = new ServerSocket()) {
            var address = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
            listener.bind(new InetSocketAddress(address, 0));
            listener.setSoTimeout(10_000);
            var service = executor.submit(() -> {
                for (int ignored : SIZES) {
                    NetworkProbe.handle(listener.accept());
                }
                return null;
            });
            var samples = new ArrayList<NetworkProbe.Sample>();
            for (int size : SIZES) {
                samples.addAll(NetworkProbe.measure(address.getHostAddress(), listener.getLocalPort(),
                        size, warmups, runs));
            }
            try {
                service.get(10, TimeUnit.SECONDS);
            } catch (ExecutionException failure) {
                throw new IOException("Loopback probe failed", failure.getCause());
            }
            return List.copyOf(samples);
        } finally {
            executor.shutdownNow();
        }
    }
}
