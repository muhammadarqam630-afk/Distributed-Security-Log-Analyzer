package com.dsla.desktop.ui;

import com.dsla.desktop.backend.*;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;

/** Visible UI smoke check; screenshots are rendered from real local execution. */
public final class DesktopUiCheck {
    private static DesktopFrame frame;
    private static final AtomicReference<Throwable> error=new AtomicReference<>();
    public static void main(String[] args)throws Exception{
        if(GraphicsEnvironment.isHeadless())throw new IllegalStateException("Run on an interactive desktop or Xvfb");
        Path root=Path.of(".").toAbsolutePath().normalize();Path screenshots=args.length>0?Path.of(args[0]).toAbsolutePath():null;
        if(screenshots!=null)Files.createDirectories(screenshots);
        Thread.setDefaultUncaughtExceptionHandler((thread,e)->error.compareAndSet(null,e));
        try{
            SwingUtilities.invokeAndWait(()->{Theme.install();frame=new DesktopFrame(root);frame.setVisible(true);});
            if (args.length > 1 && "--advanced".equals(args[1])) {
                checkAdvanced(root, screenshots);
                return;
            }
            if (args.length > 1 && "--workers".equals(args[1])) {
                checkWorkers(screenshots);
                return;
            }
            if (args.length > 1 && "--live".equals(args[1])) {
                checkLive(root, screenshots);
                return;
            }
            capture(screenshots,"01-initial-dashboard.png");
            SwingUtilities.invokeAndWait(()->frame.smokeClickAnalysis(Engine.MULTITHREADED));await();
            SwingUtilities.invokeAndWait(()->{var r=frame.latestResult();if(r==null||r.engine()!=Engine.MULTITHREADED||r.snapshot().total()!=112||r.snapshot().alertCount()!=9||!frame.visibleReport().contains("Total Logs: 112"))throw new AssertionError("Dashboard did not receive verified sample result");});
            capture(screenshots,"02-verified-dashboard.png");
            SwingUtilities.invokeAndWait(()->frame.navigate("Threat detection"));capture(screenshots,"03-threat-detection.png");
            SwingUtilities.invokeAndWait(()->frame.navigate("Reports"));capture(screenshots,"04-security-report.png");
            SwingUtilities.invokeAndWait(()->frame.smokeClickBenchmark());await();
            SwingUtilities.invokeAndWait(()->{var r=frame.benchmarkResult();if(r==null||r.samples().size()!=4||r.summaries().size()!=2||r.records()!=112)throw new AssertionError("Benchmark GUI did not receive verified results");});
            capture(screenshots,"05-live-benchmark.png");
            SwingUtilities.invokeAndWait(()->frame.navigate("Runtime settings"));capture(screenshots,"06-runtime-settings.png");
            if(error.get()!=null)throw new AssertionError(error.get());System.out.println("DSLA_DESKTOP_UI_PASS sample=112 alerts=9 benchmark_samples=4 screens=6");
        }finally{if(frame!=null)SwingUtilities.invokeAndWait(()->frame.dispose());}
    }
    private static void checkLive(Path root, Path screenshots) throws Exception {
        Path fixture = Files.createTempFile(root.resolve("java/target"), "phase18-live-", ".csv");
        Files.writeString(fixture, "timestamp,ip,username,status\n2026-12-10 09:00:00,192.0.2.1,alice,FAILED\n");
        SwingUtilities.invokeAndWait(() -> {
            frame.navigate("Live monitoring");
            frame.liveMonitor().smokeStart(fixture);
        });
        awaitLiveRows(1);
        Files.writeString(fixture, """
                2026-12-10 09:00:01,192.0.2.1,alice,FAILED
                2026-12-10 09:00:02,192.0.2.1,alice,SUCCESS
                """, StandardOpenOption.APPEND);
        awaitLiveRows(3);
        capture(screenshots, "01-live-authentication.png");
        int[] alerts = {0};
        long deadline = System.nanoTime() + 5_000_000_000L;
        while (alerts[0] == 0 && System.nanoTime() < deadline) {
            SwingUtilities.invokeAndWait(() -> alerts[0] = frame.liveMonitor().smokeShowAlerts());
            if (alerts[0] == 0) Thread.sleep(50);
        }
        if (alerts[0] == 0) throw new AssertionError("No live alerts displayed");
        capture(screenshots, "02-live-alerts.png");
        SwingUtilities.invokeAndWait(() -> frame.liveMonitor().requestStop());
        System.out.printf("DSLA_PHASE18_DESKTOP_PASS authentication_rows=3 streamed_alerts=%d%n", alerts[0]);
    }

    private static void awaitLiveRows(int expected) throws Exception {
        long deadline = System.nanoTime() + 5_000_000_000L;
        int[] rows = {0};
        do {
            SwingUtilities.invokeAndWait(() -> rows[0] = frame.liveMonitor().visibleEventCount());
            if (rows[0] == expected) return;
            Thread.sleep(50);
        } while (System.nanoTime() < deadline);
        throw new AssertionError("Expected live rows " + expected + ", found " + rows[0]);
    }
    private static void checkWorkers(Path screenshots) throws Exception {
        SwingUtilities.invokeAndWait(() -> frame.smokeClickAnalysis(Engine.DISTRIBUTED));
        await();
        var result = frame.latestResult();
        if (result == null || result.engine() != Engine.DISTRIBUTED || result.snapshot().total() != 112) {
            throw new AssertionError("Expected the verified local TCP sample");
        }
        if (!Files.isRegularFile(result.directory().resolve("worker-monitor.properties"))
                || !Files.isRegularFile(result.directory().resolve("worker-attempts.csv"))) {
            throw new AssertionError("Missing worker telemetry files");
        }
        SwingUtilities.invokeAndWait(() -> frame.navigate("Workers"));
        capture(screenshots, "worker-monitor.png");
        if (error.get() != null) throw new AssertionError(error.get());
        System.out.println("DSLA_PHASE15_DESKTOP_PASS records=112 alerts=" + result.snapshot().alertCount());
    }
    private static void checkAdvanced(Path root, Path screenshots) throws Exception {
        Path input = root.resolve("java/src/test/resources/phase-13/advanced-scenarios.csv");
        SwingUtilities.invokeAndWait(() -> frame.smokeClickAnalysis(Engine.ADVANCED_DETECTION, input, 2));
        await();
        SwingUtilities.invokeAndWait(() -> {
            var result = frame.latestResult();
            if (result == null || result.engine() != Engine.ADVANCED_DETECTION || result.snapshot().total() != 12) {
                throw new AssertionError("Dashboard did not receive the advanced run");
            }
            var expected = java.util.Set.of("PASSWORD_SPRAY", "DISTRIBUTED_BRUTE_FORCE",
                    "SUCCESS_AFTER_FAILURES", "UNUSUAL_LOGIN_TIME");
            var scored = result.snapshot().alerts().stream().filter(alert -> alert.riskScore().isPresent())
                    .map(ReportSnapshot.Alert::rule).collect(java.util.stream.Collectors.toSet());
            if (!scored.equals(expected)) throw new AssertionError("Unexpected scored rules: " + scored);
        });
        capture(screenshots, "01-advanced-dashboard.png");
        SwingUtilities.invokeAndWait(() -> {
            if (frame.smokeShowScoredAlerts() != 4) throw new AssertionError("Expected four visible scored alerts");
        });
        capture(screenshots, "02-advanced-threats.png");
        if (error.get() != null) throw new AssertionError(error.get());
        var snapshot = frame.latestResult().snapshot();
        System.out.printf("DSLA_PHASE13_DESKTOP_PASS records=%d alerts=%d scored_rules=4%n",
                snapshot.total(), snapshot.alertCount());
    }
    private static void await()throws Exception{long deadline=System.nanoTime()+120_000_000_000L;while(System.nanoTime()<deadline){if(error.get()!=null)throw new AssertionError(error.get());boolean[] b={false};SwingUtilities.invokeAndWait(()->b[0]=frame.isBusy());if(!b[0])return;Thread.sleep(150);}throw new AssertionError("UI smoke timed out");}
    private static void capture(Path dir,String filename)throws Exception{if(dir==null)return;Thread.sleep(180);Rectangle[] b={null};SwingUtilities.invokeAndWait(()->b[0]=frame.getBounds());BufferedImage image=new Robot().createScreenCapture(b[0]);ImageIO.write(image,"png",dir.resolve(filename).toFile());}
}
