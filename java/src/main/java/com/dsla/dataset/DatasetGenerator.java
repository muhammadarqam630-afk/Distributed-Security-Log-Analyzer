package com.dsla.dataset;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;

public final class DatasetGenerator {

    private static final String HEADER =
            "timestamp,ip,username,status";

    private static final LocalDateTime START_TIME =
            LocalDateTime.of(2026, 1, 1, 0, 0);

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern(
                "uuuu-MM-dd HH:mm:ss"
            );

    public static final long DEFAULT_SEED = 42L;

    public void generate(
            Path output,
            int records,
            long seed) throws IOException {

        if (records < 1) {
            throw new IllegalArgumentException(
                "Record count must be positive"
            );
        }

        Path parent = output.getParent();

        if (parent != null) {
            Files.createDirectories(parent);
        }

        Random random = new Random(seed);

        try (BufferedWriter writer =
                Files.newBufferedWriter(
                    output,
                    StandardCharsets.UTF_8
                )) {

            writer.write(HEADER);
            writer.newLine();

            for (int i = 0; i < records; i++) {

                LocalDateTime timestamp =
                        START_TIME.plusSeconds(i);

                String ip;
                String username;
                String status;

                int position = i % 100;

                if (position < 5) {

                    // Repeated failures against one account.
                    ip = "203.0.113.50";
                    username = "admin";
                    status = "FAILED";

                } else if (position < 10) {

                    // Multiple IPs targeting one account.
                    ip = "198.51.100."
                            + (position - 4);

                    username = "root";
                    status = "FAILED";

                } else if (position < 15) {

                    // One IP targeting multiple accounts.
                    ip = "203.0.113.77";

                    username = "target_"
                            + (position - 9);

                    status = "FAILED";

                } else if (position < 20) {

                    // Other failed authentication attempts.
                    ip = randomPrivateIp(random);

                    username = "user_"
                            + random.nextInt(500);

                    status = "FAILED";

                } else {

                    // Ordinary successful logins.
                    ip = randomPrivateIp(random);

                    username = "user_"
                            + random.nextInt(500);

                    status = "SUCCESS";
                }

                writer.write(
                    timestamp.format(FORMATTER)
                    + "," + ip
                    + "," + username
                    + "," + status
                );

                writer.newLine();
            }
        }
    }

    private String randomPrivateIp(Random random) {

        return "10.0."
                + random.nextInt(256)
                + "."
                + (1 + random.nextInt(254));
    }

    public static void main(String[] args)
            throws IOException {

        if (args.length < 2 || args.length > 3) {

            System.out.println(
                "Usage: DatasetGenerator "
                + "<output.csv> <records> [seed]"
            );

            return;
        }

        Path output = Path.of(args[0]);

        int records = Integer.parseInt(args[1]);

        long seed = args.length == 3
                ? Long.parseLong(args[2])
                : DEFAULT_SEED;

        long start = System.nanoTime();

        new DatasetGenerator().generate(
            output, records, seed
        );

        double elapsedMillis =
                (System.nanoTime() - start)
                / 1_000_000.0;

        System.out.println("Dataset generated: " + output);
        System.out.println("Records: " + records);
        System.out.println("Seed: " + seed);

        System.out.printf(
            java.util.Locale.ROOT,
            "Generation time: %.3f ms%n",
            elapsedMillis
        );
    }
}