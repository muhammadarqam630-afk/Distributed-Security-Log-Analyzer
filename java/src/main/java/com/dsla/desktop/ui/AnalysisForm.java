package com.dsla.desktop.ui;
import com.dsla.desktop.backend.*;
import java.awt.*;
import java.nio.file.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** One validated form serves individual analysis and comparative benchmark requests. */
final class AnalysisForm extends JPanel {
    final JComboBox<Engine> engine=new JComboBox<>(Engine.values());
    final JTextField dataset=Theme.text(""),workerFile=Theme.text(""),cudaExe=Theme.text(""),python=Theme.text(System.getenv().getOrDefault("DSLA_PYTHON","python"));
    final JSpinner threads=spin(4,1,16),ranks=spin(4,1,16),workers=spin(2,1,4),threshold=spin(5,1,1000000),chunk=spin(1024,1,4096),queue=spin(128,1,65536),timeout=spin(1800,10,1800);
    final JComboBox<Integer> block=new JComboBox<>(new Integer[]{32,64,128,256,512,1024});final JCheckBox external=new JCheckBox("Use existing worker TSV (trusted network only)");
    final JLabel capability=Theme.label("",12,false,Theme.MUTED);final JButton run=Theme.button("Run security analysis",true),cancel=Theme.button("Cancel",false);
    private final Path root;private final JPanel options=new JPanel(new GridBagLayout());private final JButton datasetBrowse=Theme.button("Browse…",false),workerBrowse=Theme.button("Browse…",false),cudaBrowse=Theme.button("Browse…",false),sample=Theme.button("Use sample CSV",false);
    AnalysisForm(Path root){super(new BorderLayout(0,12));this.root=root;setOpaque(false);dataset.setText(root.resolve("datasets/sample/auth_sample.csv").toString());cudaExe.setText(root.resolve("native/cuda/build/dsla_cuda.exe").toString());block.setSelectedItem(256);engine.setSelectedItem(Engine.MULTITHREADED);
        JPanel box=Theme.card(new GridBagLayout());GridBagConstraints c=new GridBagConstraints();c.insets=new Insets(5,3,5,3);c.anchor=GridBagConstraints.WEST;c.fill=GridBagConstraints.HORIZONTAL;
        row(box,c,0,"Authentication CSV",dataset,datasetBrowse);row(box,c,1,"Processing engine",engine,sample);row(box,c,2,"Failure threshold",threshold,null);row(box,c,3,"Timeout (seconds)",timeout,null);
        options.setOpaque(false);c.gridx=0;c.gridy=4;c.gridwidth=3;c.weightx=1;box.add(options,c);c.gridy=5;box.add(capability,c);JScrollPane sc=Theme.scroll(box);sc.setBorder(null);sc.setMinimumSize(new Dimension(450,150));add(sc,BorderLayout.CENTER);add(Theme.flow(run,cancel),BorderLayout.SOUTH);cancel.setEnabled(false);
        datasetBrowse.addActionListener(e->choose(dataset,"Select authentication CSV"));workerBrowse.addActionListener(e->choose(workerFile,"Select worker TSV"));cudaBrowse.addActionListener(e->choose(cudaExe,"Select native CUDA executable"));sample.addActionListener(e->dataset.setText(root.resolve("datasets/sample/auth_sample.csv").toString()));engine.addActionListener(e->rebuild());external.addActionListener(e->rebuild());cudaExe.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){public void insertUpdate(javax.swing.event.DocumentEvent e){refresh();}public void removeUpdate(javax.swing.event.DocumentEvent e){refresh();}public void changedUpdate(javax.swing.event.DocumentEvent e){refresh();}});rebuild();
    }
    private static JSpinner spin(int value,int min,int max){JSpinner s=new JSpinner(new SpinnerNumberModel(value,min,max,1));s.setPreferredSize(new Dimension(130,30));return s;}
    private static void row(JPanel box,GridBagConstraints c,int y,String label,Component value,Component extra){c.gridy=y;c.gridwidth=1;c.gridx=0;c.weightx=0;c.fill=GridBagConstraints.HORIZONTAL;JLabel l=Theme.label(label,13,true,Theme.TEXT);if(value instanceof JComponent j)l.setLabelFor(j);box.add(l,c);c.gridx=1;c.weightx=1;box.add(value,c);if(extra!=null){c.gridx=2;c.weightx=0;box.add(extra,c);}}
    private void choose(JTextField field,String title){JFileChooser picker=new JFileChooser(root.toFile());picker.setDialogTitle(title);try{Path p=Path.of(field.getText());if(Files.exists(p))picker.setSelectedFile(p.toFile());}catch(Exception ignored){}if(picker.showOpenDialog(this)==JFileChooser.APPROVE_OPTION)field.setText(picker.getSelectedFile().getAbsolutePath());}
    void refresh(){try{capability.setText(Capabilities.status((Engine)engine.getSelectedItem(),root,path(cudaExe)));}catch(RuntimeException ex){capability.setText("Invalid executable path");}}
    private void rebuild(){options.removeAll();GridBagConstraints c=new GridBagConstraints();c.insets=new Insets(5,3,5,3);c.anchor=GridBagConstraints.WEST;c.fill=GridBagConstraints.HORIZONTAL;int i=0;Engine e=(Engine)engine.getSelectedItem();
        switch(e){case MULTITHREADED->row(options,c,i++,"Java threads",threads,null);case PRODUCER_CONSUMER->{row(options,c,i++,"Consumer threads",threads,null);row(options,c,i++,"Queue capacity",queue,null);}case FORK_JOIN->{row(options,c,i++,"Fork/Join threads",threads,null);row(options,c,i++,"Task threshold",chunk,null);}case DISTRIBUTED->{row(options,c,i++,"Local worker processes",workers,null);row(options,c,i++,"Task threshold",chunk,null);c.gridy=i++;c.gridx=0;c.gridwidth=3;options.add(external,c);if(external.isSelected())row(options,c,i++,"Worker TSV",workerFile,workerBrowse);}case MPI->{row(options,c,i++,"MPI ranks (multicore)",ranks,null);row(options,c,i++,"Python executable",python,null);}case CUDA->{row(options,c,i++,"Native executable",cudaExe,cudaBrowse);row(options,c,i++,"CUDA block size",block,null);}default->{}}
        refresh();options.revalidate();options.repaint();
    }
    private static int n(JSpinner s){try{s.commitEdit();}catch(java.text.ParseException e){throw new IllegalArgumentException("Invalid numeric field",e);}return ((Number)s.getValue()).intValue();}
    private Path path(JTextField f){return f.getText().isBlank()?null:root.resolve(f.getText()).normalize();}
    RunRequest request(){return request((Engine)engine.getSelectedItem());}
    RunRequest request(Engine mode){if(external.isSelected()&&mode==Engine.DISTRIBUTED&&path(workerFile)==null)throw new IllegalArgumentException("Choose the existing worker TSV or disable external workers.");return new RunRequest(mode,path(dataset),n(threads),n(ranks),n(workers),n(threshold),n(chunk),n(queue),n(timeout),external.isSelected()?path(workerFile):null,path(cudaExe),(Integer)block.getSelectedItem(),python.getText().trim());}
    void busy(boolean busy){for(JComponent c:new JComponent[]{engine,dataset,datasetBrowse,sample,workerFile,workerBrowse,cudaExe,cudaBrowse,python,threads,ranks,workers,threshold,chunk,queue,timeout,block,external,run})c.setEnabled(!busy);cancel.setEnabled(busy);}
}
