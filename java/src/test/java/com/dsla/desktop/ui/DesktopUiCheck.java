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
    private static void await()throws Exception{long deadline=System.nanoTime()+120_000_000_000L;while(System.nanoTime()<deadline){if(error.get()!=null)throw new AssertionError(error.get());boolean[] b={false};SwingUtilities.invokeAndWait(()->b[0]=frame.isBusy());if(!b[0])return;Thread.sleep(150);}throw new AssertionError("UI smoke timed out");}
    private static void capture(Path dir,String filename)throws Exception{if(dir==null)return;Thread.sleep(180);Rectangle[] b={null};SwingUtilities.invokeAndWait(()->b[0]=frame.getBounds());BufferedImage image=new Robot().createScreenCapture(b[0]);ImageIO.write(image,"png",dir.resolve(filename).toFile());}
}
