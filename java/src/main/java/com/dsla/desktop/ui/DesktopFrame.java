package com.dsla.desktop.ui;

import com.dsla.desktop.backend.*;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/** Swing shell: all analysis and benchmark operations run away from the event dispatch thread. */
public final class DesktopFrame extends JFrame {
    private final Path root;private final RunController controller;private final CardLayout layout=new CardLayout();private final JPanel pages=Theme.panel(layout);
    private final Map<String,JButton> navigation=new LinkedHashMap<>();private final JLabel header=Theme.label("Dashboard",16,true,Theme.TEXT),status=Theme.label("Ready · choose an input dataset",13,false,Theme.MUTED);
    private final JProgressBar activity=new JProgressBar();private final JButton globalCancel=Theme.button("Cancel operation",false);private final AnalysisForm form;private final DashboardPanel dashboard;private final ThreatPanel threats=new ThreatPanel();private final BenchmarkPanel benchmark=new BenchmarkPanel();
    private final JTextArea console=Theme.area(),report=Theme.area(),settings=Theme.area();private final JButton saveReport=Theme.button("Export security report",true),saveBundle=Theme.button("Export run evidence ZIP",false);private final JLabel reportSource=Theme.label("No analysis loaded",13,false,Theme.MUTED);
    private final DesktopAuditPanel audit = new DesktopAuditPanel();
    private final SecuritySettingsPanel securitySettings;
    private final LiveMonitorPanel liveMonitor;
    private final WorkerMonitorPanel workerMonitor = new WorkerMonitorPanel();
    private RunController.Result latest;private DesktopBenchmark.Result lastBenchmark;private RunController.Cancellation cancellation;private boolean busy=false,closing=false;
    public DesktopFrame(Path root){super("DSLA | Security Operations Center");this.root=root.toAbsolutePath().normalize();controller=new RunController(this.root);form=new AnalysisForm(this.root);liveMonitor=new LiveMonitorPanel(this.root);securitySettings=new SecuritySettingsPanel(this.root);dashboard=new DashboardPanel(()->navigate("Log analysis"));
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);setMinimumSize(new Dimension(1000,650));Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();setSize(Math.min(1300,screen.width),Math.min(820,screen.height-20));setLocationRelativeTo(null);
        JPanel shell=Theme.panel(new BorderLayout());setContentPane(shell);
        JPanel side=new JPanel(new BorderLayout(0,12));side.setBackground(new Color(11,19,32));side.setPreferredSize(new Dimension(225,0));side.setBorder(new CompoundBorder(new MatteBorder(0,0,0,1,Theme.BORDER),new EmptyBorder(20,14,18,14)));
        JPanel brand=new JPanel(new GridLayout(3,1,0,4));brand.setOpaque(false);brand.add(Theme.label("DSLA",31,true,Theme.CYAN));brand.add(Theme.label("SECURITY OPERATIONS",11,true,Theme.TEXT));brand.add(Theme.label("DESKTOP ANALYZER",11,false,Theme.MUTED));side.add(brand,BorderLayout.NORTH);
        JPanel nav=new JPanel();nav.setOpaque(false);nav.setLayout(new BoxLayout(nav,BoxLayout.Y_AXIS));String[] names={"Dashboard","Log analysis","Threat detection","Benchmarks","Workers","Live monitoring","Security settings","Audit log","Reports","Runtime settings"};String[] nums={"01","02","03","04","05","06","07","08","09","10"};for(int i=0;i<names.length;i++){String name=names[i];JButton b=Theme.button(nums[i]+"   "+name,false);b.setHorizontalAlignment(SwingConstants.LEFT);b.setMaximumSize(new Dimension(Integer.MAX_VALUE,44));b.setAlignmentX(Component.LEFT_ALIGNMENT);b.setBorder(new EmptyBorder(11,10,11,10));b.addActionListener(e->navigate(name));nav.add(b);nav.add(Box.createVerticalStrut(7));navigation.put(name,b);}side.add(nav,BorderLayout.CENTER);
        JPanel sideFoot=new JPanel(new GridLayout(3,1,0,4));sideFoot.setOpaque(false);sideFoot.add(Theme.label("7 processing engines",13,true,Theme.GREEN));sideFoot.add(Theme.label("Java • TCP • MPI • CUDA",11,false,Theme.MUTED));sideFoot.add(Theme.label("Academic security analyzer",11,false,Theme.MUTED));side.add(sideFoot,BorderLayout.SOUTH);shell.add(side,BorderLayout.WEST);
        JPanel right=Theme.panel(new BorderLayout());JPanel top=Theme.panel(new BorderLayout());top.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,Theme.BORDER),new EmptyBorder(12,24,12,24)));top.add(header,BorderLayout.WEST);top.add(Theme.label("DSLA / Verified analysis workspace",12,false,Theme.MUTED),BorderLayout.EAST);right.add(top,BorderLayout.NORTH);
        pages.add(Theme.page("Security overview","Verified authentication findings from the selected processing engine.",dashboard),"Dashboard");
        JPanel analysis=Theme.panel(new BorderLayout(0,12));JPanel output=Theme.card(new BorderLayout(0,8));output.add(Theme.label("Execution console",17,true,Theme.TEXT),BorderLayout.NORTH);console.setRows(7);console.setText("Ready. Processing runs in an isolated child JVM.\n");output.add(Theme.scroll(console),BorderLayout.CENTER);JSplitPane split=new JSplitPane(JSplitPane.VERTICAL_SPLIT,form,output);split.setBorder(null);split.setResizeWeight(.64);split.setDividerSize(8);analysis.add(split,BorderLayout.CENTER);pages.add(Theme.page("Log analysis","Choose an engine, configure its parameters, and analyze a real authentication CSV.",analysis),"Log analysis");
        pages.add(Theme.page("Threat detection","Search and inspect the actual security alerts emitted by DSLA.",threats),"Threat detection");
        pages.add(Theme.page("Performance workspace","Compare available engines with a common dataset, or inspect archived benchmark CSVs.",benchmark),"Benchmarks");
        pages.add(Theme.page("Distributed workers","Heartbeat and task observations from local TCP analysis.",workerMonitor),"Workers");
        pages.add(Theme.page("Live monitoring", "Follow a local authentication log and review incoming detections.", liveMonitor), "Live monitoring");
        pages.add(Theme.page("Security settings","Mutual TLS configuration for external worker connections.",securitySettings),"Security settings");
        pages.add(Theme.page("Security audit","Structured events from recent desktop analysis processes.",audit),"Audit log");
        JPanel reportBody=Theme.panel(new BorderLayout(0,12));reportBody.add(Theme.flow(saveReport,saveBundle,reportSource),BorderLayout.NORTH);reportBody.add(Theme.scroll(report),BorderLayout.CENTER);report.setText("Run an analysis to view a report.");pages.add(Theme.page("Security reports","Read and export the verified report; run bundles include local execution evidence.",reportBody),"Reports");
        JPanel settingsBody=Theme.panel(new BorderLayout(0,12));JButton refresh=Theme.button("Refresh prerequisite checks",false);refresh.addActionListener(e->refreshSettings());JButton probe=Theme.button("Probe NVIDIA driver",false);probe.addActionListener(e->{probe.setEnabled(false);new SwingWorker<String,Void>(){protected String doInBackground()throws Exception{return Capabilities.gpuInventory();}protected void done(){try{settings.append("\n\n"+get());}catch(Exception ex){settings.append("\nInventory unavailable: "+ex.getMessage());}finally{probe.setEnabled(true);}}}.execute();});settingsBody.add(Theme.flow(refresh,probe),BorderLayout.NORTH);settingsBody.add(Theme.scroll(settings),BorderLayout.CENTER);settings.setLineWrap(true);settings.setWrapStyleWord(true);pages.add(Theme.page("Runtime settings","Optional runtimes are checked without installing software or executing GPU code.",settingsBody),"Runtime settings");
        right.add(pages,BorderLayout.CENTER);JPanel bottom=Theme.panel(new BorderLayout(15,0));bottom.setBorder(new CompoundBorder(new MatteBorder(1,0,0,0,Theme.BORDER),new EmptyBorder(8,24,8,24)));bottom.add(status,BorderLayout.CENTER);activity.setPreferredSize(new Dimension(125,8));activity.setIndeterminate(false);activity.setVisible(false);globalCancel.addActionListener(e->cancel());globalCancel.setVisible(false);bottom.add(Theme.flow(activity,globalCancel),BorderLayout.EAST);right.add(bottom,BorderLayout.SOUTH);shell.add(right,BorderLayout.CENTER);
        form.run.addActionListener(e->startAnalysis());form.cancel.addActionListener(e->cancel());benchmark.run.addActionListener(e->startBenchmark());benchmark.cancel.addActionListener(e->cancel());saveReport.addActionListener(e->exportReport());saveBundle.addActionListener(e->exportBundle());benchmark.export.addActionListener(e->exportBenchmark());benchmark.importCsv.addActionListener(e->importCsv());saveReport.setEnabled(false);saveBundle.setEnabled(false);
        addWindowListener(new WindowAdapter(){@Override public void windowClosing(WindowEvent e){if(busy){if(JOptionPane.showConfirmDialog(DesktopFrame.this,"Cancel the active operation and exit after local cleanup?","Exit DSLA",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION){closing=true;cancel();}}else dispose();}});navigate("Dashboard");refreshSettings();
    }
    @Override public void dispose() {
        liveMonitor.requestStop();
        super.dispose();
    }
    void navigate(String name){layout.show(pages,name);header.setText(name);for(var e:navigation.entrySet()){boolean active=e.getKey().equals(name);e.getValue().setBackground(active?new Color(24,59,86):new Color(11,19,32));e.getValue().setForeground(active?Theme.CYAN:Theme.MUTED);}if(name.equals("Runtime settings"))refreshSettings();}
    private void refreshSettings(){Path exe=null;try{exe=root.resolve(form.cudaExe.getText());}catch(RuntimeException ignored){}StringBuilder b=new StringBuilder();b.append("RUNTIME INVENTORY\n-----------------\nJava: ").append(System.getProperty("java.version")).append("\nOS: ").append(System.getProperty("os.name")).append(" ").append(System.getProperty("os.version")).append("\nAvailable logical processors: ").append(Runtime.getRuntime().availableProcessors()).append("\nRepository: ").append(root).append("\nMPJ_HOME: ").append(Capabilities.mpjHome()).append("\n\n");for(Engine e:Engine.values())b.append(e).append(": ").append(Capabilities.status(e,root,exe)).append("\n");b.append("\nDEPLOYMENT\n----------\nTCP: automatically created worker JVMs bind loopback only; external TSV is for a trusted laboratory network (no TLS/authentication).\nMPI: multicore mode only in this desktop release. A present runtime is not proof of successful execution.\nCUDA: the selected native executable must work on NVIDIA hardware; never silently falls back to the CPU.\n\nOUTPUT\n------\nTemporary run evidence: java/target/dsla-desktop-runs (Maven clean may remove it). Export reports, evidence ZIPs or raw CSVs before cleaning. Evidence may contain sensitive usernames, IPs and local paths.\nDesktop live benchmark includes JVM launch, file reading, global analysis and verification; do not mix it with Phase 10 parsed-to-global metrics.");settings.setText(b.toString());settings.setCaretPosition(0);form.refresh();}
    private RunController configuredController() {
        return securitySettings.tlsRequired() ? new RunController(root, securitySettings.profile()) : controller;
    }
    private boolean remoteConsent(RunRequest r,boolean usesTcp){if(!usesTcp||r.workerFile()==null)return true;if(securitySettings.tlsRequired()){if(securitySettings.profile()==null){navigate("Security settings");JOptionPane.showMessageDialog(this,"Validate the TLS files before using external workers.");return false;}return true;}return JOptionPane.showConfirmDialog(this,"Authentication records will be sent to the worker endpoints in the selected TSV without TLS or authentication. Use only your authorized trusted lab network. Continue?","External TCP workers",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE)==JOptionPane.YES_OPTION;}
    private void setBusy(boolean value,String text){busy=value;status.setText(text);status.setForeground(value?Theme.CYAN:Theme.MUTED);activity.setVisible(value);activity.setIndeterminate(value);globalCancel.setVisible(value);form.busy(value);benchmark.busy(value,lastBenchmark!=null);saveReport.setEnabled(!value&&latest!=null);saveBundle.setEnabled(!value&&latest!=null);}
    private void updateConsole(String text){if(!console.getText().equals(text)){console.setText(text);console.setCaretPosition(console.getDocument().getLength());}}
    private void fail(Throwable error){String message=error.getMessage()==null?error.toString():error.getMessage();status.setText("Failed · see execution console");status.setForeground(Theme.RED);console.append("\nERROR: "+message+"\n");navigate("Log analysis");if(!closing)JOptionPane.showMessageDialog(this,message,"DSLA execution failed",JOptionPane.ERROR_MESSAGE);}
    private void cancel(){if(cancellation!=null){cancellation.cancel();status.setText("Cancellation requested · terminating owned local processes…");}}
    private void startAnalysis(){if(busy)return;try{RunRequest request=form.request();if(!remoteConsent(request,request.engine()==Engine.DISTRIBUTED))return;executeAnalysis(request);}catch(Exception e){fail(e);}}
    // Also used by the deterministic UI smoke harness; actual analysis, not mock data.
    void executeAnalysis(RunRequest request){if(busy)throw new IllegalStateException("Operation in progress");cancellation=new RunController.Cancellation();var token=cancellation;setBusy(true,"Running "+request.engine());updateConsole("Starting "+request.engine()+"…\n");
        if (request.engine() == Engine.DISTRIBUTED && request.workerFile() == null) {
            workerMonitor.reset();
            navigate("Workers");
        }
        var selectedController = configuredController();
        new SwingWorker<RunController.Result,Object>(){
            @Override protected RunController.Result doInBackground()throws Exception{return selectedController.execute(request,token,this::publish,this::publish);}
            @Override protected void process(List<Object> chunks) {
                for (Object chunk : chunks) {
                    if (chunk instanceof WorkerSnapshot snapshot) workerMonitor.update(snapshot);
                    else if (chunk instanceof String consoleText) { updateConsole(consoleText); audit.acceptConsole(consoleText); }
                }
            }
            @Override protected void done(){setBusy(false,"Ready");cancellation=null;try{RunController.Result result=get();latest=result;dashboard.update(result);threats.update(result.snapshot());report.setText(result.snapshot().report());report.setCaretPosition(0);reportSource.setText("Verified · "+result.engine());saveReport.setEnabled(true);saveBundle.setEnabled(true);status.setText("PASS · "+result.engine()+" · "+result.snapshot().total()+" records · complete fingerprint verified");status.setForeground(Theme.GREEN);navigate("Dashboard");}catch(InterruptedException e){Thread.currentThread().interrupt();fail(e);}catch(ExecutionException e){if(token.requested()||e.getCause() instanceof InterruptedException)status.setText("Cancelled · previous verified report retained");else fail(e.getCause());}finally{if(closing)dispose();}}
        }.execute();
    }
    private void startBenchmark(){if(busy)return;try{List<Engine> chosen=benchmark.engines.getSelectedValuesList();if(chosen.stream().noneMatch(e->e!=Engine.SEQUENTIAL))throw new IllegalArgumentException("Select at least one nonsequential engine");RunRequest base=form.request(Engine.SEQUENTIAL);for(Engine engine:chosen){form.request(engine);if(engine==Engine.MPI&&!Capabilities.mpiReady(root))throw new IllegalArgumentException("Build MPI before selecting it for comparison.");}if(!remoteConsent(base,chosen.contains(Engine.DISTRIBUTED)))return;int warm=benchmark.count(benchmark.warmups),runs=benchmark.count(benchmark.runs);cancellation=new RunController.Cancellation();var token=cancellation;setBusy(true,"Starting live comparison");updateConsole("Desktop benchmark: independent JVM per run.\n");
        var selectedController = configuredController();
        new SwingWorker<DesktopBenchmark.Result,String>(){
            @Override protected DesktopBenchmark.Result doInBackground()throws Exception{return DesktopBenchmark.run(selectedController,base,chosen,warm,runs,token,s->publish("STATUS:"+s),s->publish("CONSOLE:"+s));}
            @Override protected void process(List<String> chunks){for(String x:chunks){if(x.startsWith("STATUS:"))status.setText(x.substring(7));else if(x.startsWith("CONSOLE:")){updateConsole(x.substring(8));audit.acceptConsole(x.substring(8));}}}
            @Override protected void done(){setBusy(false,"Ready");cancellation=null;try{lastBenchmark=get();benchmark.update(lastBenchmark);status.setText("PASS · all selected engines matched full security fingerprints");status.setForeground(Theme.GREEN);navigate("Benchmarks");}catch(InterruptedException e){Thread.currentThread().interrupt();fail(e);}catch(ExecutionException e){if(token.requested()||e.getCause() instanceof InterruptedException)status.setText("Benchmark cancelled · previous results retained");else fail(e.getCause());}finally{if(closing)dispose();}}
        }.execute();}catch(Exception e){fail(e);}}
    private Path savePath(String name){JFileChooser picker=new JFileChooser(root.toFile());picker.setSelectedFile(new File(name));if(picker.showSaveDialog(this)!=JFileChooser.APPROVE_OPTION)return null;Path dest=picker.getSelectedFile().toPath().toAbsolutePath();if(Files.exists(dest)){JOptionPane.showMessageDialog(this,"Choose a new filename; existing files are not overwritten.");return null;}return dest;}
    private void exportReport(){if(latest==null||busy)return;Path dest=savePath("dsla-security-report.txt");if(dest==null)return;try{Files.writeString(dest,latest.snapshot().report(),StandardOpenOption.CREATE_NEW);status.setText("Exported report: "+dest.getFileName());}catch(IOException e){fail(e);}}
    private void exportBenchmark(){if(lastBenchmark==null||busy)return;Path dest=savePath("dsla-desktop-benchmark.csv");if(dest==null)return;try{lastBenchmark.export(dest);status.setText("Exported measured benchmark: "+dest.getFileName());}catch(IOException e){fail(e);}}
    private void exportBundle(){if(latest==null||busy)return;Path dest=savePath("dsla-run-evidence.zip");if(dest==null)return;var dir=latest.directory();if(!Files.isDirectory(dir)){fail(new IOException("Original run evidence is unavailable. Export the report instead."));return;}if(dest.startsWith(dir)){fail(new IOException("Choose a destination outside the run directory."));return;}if(JOptionPane.showConfirmDialog(this,"The bundle contains actual security findings, process logs and local paths. Export to a safe location?","Sensitive evidence",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        try(var zip=new java.util.zip.ZipOutputStream(Files.newOutputStream(dest,StandardOpenOption.CREATE_NEW));var files=Files.walk(dir)){for(Path p:files.filter(q->Files.isRegularFile(q,LinkOption.NOFOLLOW_LINKS)).sorted().toList()){zip.putNextEntry(new java.util.zip.ZipEntry(dir.relativize(p).toString().replace(File.separatorChar,'/')));Files.copy(p,zip);zip.closeEntry();}status.setText("Exported run evidence: "+dest.getFileName());}catch(IOException e){fail(e);}}
    private void importCsv(){if(busy)return;JFileChooser picker=new JFileChooser(root.resolve("results").toFile());picker.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("CSV evidence","csv"));if(picker.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;Path path=picker.getSelectedFile().toPath();try{benchmark.imported(CsvTable.read(path),path);status.setText("Loaded archived evidence · original data unchanged");}catch(IOException e){fail(e);}}
    boolean isBusy(){return busy;}RunController.Result latestResult(){return latest;}DesktopBenchmark.Result benchmarkResult(){return lastBenchmark;}
    LiveMonitorPanel liveMonitor() { return liveMonitor; }
    void smokeClickAnalysis(Engine engine){form.engine.setSelectedItem(engine);navigate("Log analysis");form.run.doClick();}
    void smokeClickAnalysis(Engine engine, Path dataset, int threshold) {
        form.dataset.setText(dataset.toString());
        form.threshold.setValue(threshold);
        smokeClickAnalysis(engine);
    }
    int smokeShowScoredAlerts() {
        navigate("Threat detection");
        return threats.smokeShowScoredAlerts();
    }
    void smokeClickBenchmark(){benchmark.engines.setSelectedIndices(new int[]{0,1});benchmark.warmups.setValue(1);benchmark.runs.setValue(2);navigate("Benchmarks");benchmark.run.doClick();}
    String visibleReport(){return report.getText();}
}
