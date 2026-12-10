package com.dsla.desktop.ui;
import com.dsla.desktop.backend.*;
import javax.swing.*;
import javax.swing.table.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.nio.file.Path;
import java.util.*;
import java.util.List;

final class BenchmarkPanel extends JPanel {
    final JButton run=Theme.button("Run selected engines",true),cancel=Theme.button("Cancel",false),export=Theme.button("Export raw CSV",false),importCsv=Theme.button("Open existing CSV",false);
    final JList<Engine> engines=new JList<>(java.util.Arrays.stream(Engine.values()).filter(engine -> engine != Engine.ADVANCED_DETECTION).toArray(Engine[]::new));final JSpinner warmups=new JSpinner(new SpinnerNumberModel(1,0,5,1)),runs=new JSpinner(new SpinnerNumberModel(3,1,10,1));
    final JLabel message=Theme.label("Select engines; the sequential reference is always included.",12,false,Theme.MUTED);
    private final JTable results=new JTable(),archive=new JTable();private final ChartPanel chart=new ChartPanel();private final JLabel archiveName=Theme.label("No imported file",12,false,Theme.MUTED);private final JTabbedPane tabs=new JTabbedPane();
    BenchmarkPanel(){super(new BorderLayout(0,12));setOpaque(false);engines.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);engines.setSelectedIndices(new int[]{0,1,2,3,4});engines.setVisibleRowCount(7);engines.setFixedCellHeight(25);
        JPanel config=Theme.card(new BorderLayout(8,8));config.add(Theme.scroll(engines),BorderLayout.WEST);JPanel controls=Theme.panel(new GridLayout(4,1,0,5));controls.setOpaque(false);controls.add(Theme.label("Uses dataset and settings from Log analysis",14,true,Theme.TEXT));controls.add(Theme.flow(Theme.label("Trial launches",12,true,Theme.MUTED),warmups,Theme.label("Repeats",12,true,Theme.MUTED),runs));controls.add(Theme.flow(run,cancel,export));controls.add(message);config.add(controls,BorderLayout.CENTER);
        Theme.table(results);Theme.table(archive);archive.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);JPanel fresh=Theme.panel(new BorderLayout(0,10));fresh.add(config,BorderLayout.NORTH);JSplitPane split=new JSplitPane(JSplitPane.VERTICAL_SPLIT,Theme.scroll(results),chart);split.setResizeWeight(.55);split.setBorder(null);fresh.add(split,BorderLayout.CENTER);JPanel foot=Theme.panel(new BorderLayout());foot.add(Theme.label("Chart and speedup use analysis time. End-to-end includes launch, reading and verification.",12,false,Theme.MUTED));foot.add(Theme.label("Analysis includes global detection and engine-specific work such as network or GPU transfers.",12,false,Theme.MUTED),BorderLayout.NORTH);fresh.add(foot,BorderLayout.SOUTH);
        JPanel old=Theme.panel(new BorderLayout(0,10));old.add(Theme.flow(importCsv,archiveName),BorderLayout.NORTH);old.add(Theme.scroll(archive),BorderLayout.CENTER);old.add(Theme.label("Existing files are displayed verbatim; verify comparison_status and timing_scope before comparing.",12,false,Theme.MUTED),BorderLayout.SOUTH);
        tabs.addTab("Live comparison",fresh);tabs.addTab("Existing evidence",old);add(tabs,BorderLayout.CENTER);cancel.setEnabled(false);export.setEnabled(false);chart.setBars(List.of(),"Run a comparison to display measured medians.");
    }
    void update(DesktopBenchmark.Result r){Object[][] rows=new Object[r.summaries().size()][6];List<ChartPanel.Bar> bars=new ArrayList<>();int i=0;for(var s:r.summaries().stream().sorted(Comparator.comparingDouble(DesktopBenchmark.Summary::medianMillis)).toList()){rows[i++]=new Object[]{s.engine().toString(),s.runs(),s.medianMillis(),s.wallMedianMillis(),s.speedup(),s.recordsPerSecond()};bars.add(new ChartPanel.Bar(s.engine().toString(),s.medianMillis(),Theme.CYAN,String.format(Locale.ROOT,"%.1f",s.medianMillis())));}
        results.setModel(new DefaultTableModel(rows,new Object[]{"Engine","Runs","Analysis (ms)","End-to-end (ms)","Analysis speedup","Analysis records / s"}){@Override public boolean isCellEditable(int row,int column){return false;}@Override public Class<?> getColumnClass(int c){return c==0?String.class:c==1?Integer.class:Double.class;}});Theme.table(results);results.setDefaultRenderer(Double.class,new DefaultTableCellRenderer(){@Override protected void setValue(Object v){setHorizontalAlignment(SwingConstants.RIGHT);setBorder(new EmptyBorder(0,4,0,8));setText(v instanceof Number n?String.format(Locale.ROOT,"%.3f",n.doubleValue()):"");}});chart.setBars(bars,"No measured comparisons");message.setText("Verified: "+r.samples().size()+" measured executions · "+r.records()+" records · threshold "+r.threshold());export.setEnabled(true);tabs.setSelectedIndex(0);
    }
    void imported(CsvTable model,Path file){archive.setModel(model);Theme.table(archive);for(int i=0;i<archive.getColumnCount();i++)archive.getColumnModel().getColumn(i).setPreferredWidth(Math.max(120,Math.min(240,model.getColumnName(i).length()*8+20)));archiveName.setText(model.getRowCount()+" rows · "+file.getFileName());tabs.setSelectedIndex(1);}
    void busy(boolean busy,boolean hasResults){run.setEnabled(!busy);cancel.setEnabled(busy);engines.setEnabled(!busy);warmups.setEnabled(!busy);runs.setEnabled(!busy);export.setEnabled(!busy&&hasResults);importCsv.setEnabled(!busy);}
    int count(JSpinner spinner){try{spinner.commitEdit();}catch(java.text.ParseException e){throw new IllegalArgumentException("Invalid repeat count",e);}return ((Number)spinner.getValue()).intValue();}
}
