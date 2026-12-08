package com.dsla.desktop.ui;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;

final class Theme {
    static final Color BG=new Color(15,23,42), PANEL=new Color(25,37,56), FIELD=new Color(35,49,70), BORDER=new Color(53,69,91), TEXT=new Color(235,242,250), MUTED=new Color(164,181,203), CYAN=new Color(56,189,248), GREEN=new Color(52,211,153), RED=new Color(248,113,113), GOLD=new Color(251,191,36), PURPLE=new Color(167,139,250);
    private Theme(){}
    static void install(){
        try{UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());}catch(Exception ignored){}
        var font=new javax.swing.plaf.FontUIResource("SansSerif",Font.PLAIN,14);
        for(Object key:UIManager.getDefaults().keySet().toArray())if(UIManager.get(key) instanceof javax.swing.plaf.FontUIResource)UIManager.put(key,font);
        for(String key:new String[]{"Panel.background","Viewport.background","ScrollPane.background","OptionPane.background","FileChooser.background","PopupMenu.background","List.background","Table.background","TextArea.background","TextField.background","ComboBox.background","Spinner.background","CheckBox.background"})UIManager.put(key,BG);
        for(String key:new String[]{"Label.foreground","Panel.foreground","Table.foreground","List.foreground","TextField.foreground","TextArea.foreground","ComboBox.foreground","Spinner.foreground","CheckBox.foreground","OptionPane.messageForeground","MenuItem.foreground","Button.foreground","TitledBorder.titleColor","ToolTip.foreground"})UIManager.put(key,TEXT);
        UIManager.put("TextField.caretForeground",TEXT);UIManager.put("TextArea.caretForeground",TEXT);UIManager.put("Table.selectionBackground",new Color(21,75,115));UIManager.put("Table.selectionForeground",Color.WHITE);UIManager.put("List.selectionBackground",new Color(21,75,115));UIManager.put("List.selectionForeground",Color.WHITE);UIManager.put("ComboBox.selectionBackground",new Color(21,75,115));UIManager.put("ComboBox.selectionForeground",Color.WHITE);UIManager.put("Table.gridColor",BORDER);UIManager.put("TableHeader.background",FIELD);UIManager.put("TableHeader.foreground",TEXT);UIManager.put("Button.background",FIELD);UIManager.put("Button.select",BORDER);UIManager.put("Button.disabledText",MUTED);UIManager.put("ProgressBar.foreground",CYAN);UIManager.put("ProgressBar.background",FIELD);
        for(String key:new String[]{"TabbedPane.background","TabbedPane.selected","TabbedPane.contentAreaColor","SplitPane.background","SplitPaneDivider.draggingColor"})UIManager.put(key,PANEL);
        for(String key:new String[]{"TabbedPane.foreground","FormattedTextField.foreground"})UIManager.put(key,TEXT);
        UIManager.put("FormattedTextField.background",FIELD);UIManager.put("FormattedTextField.caretForeground",TEXT);
        for(String key:new String[]{"TabbedPane.highlight","TabbedPane.light","TabbedPane.darkShadow","TabbedPane.shadow","SplitPane.highlight","SplitPane.darkShadow","SplitPane.shadow"})UIManager.put(key,BORDER);
    }
    static JPanel panel(LayoutManager layout){JPanel p=new JPanel(layout);p.setBackground(BG);return p;}
    static JPanel card(LayoutManager layout){JPanel p=new JPanel(layout);p.setBackground(PANEL);p.setBorder(new CompoundBorder(new LineBorder(BORDER,1,true),new EmptyBorder(14,16,14,16)));return p;}
    static JLabel label(String text,int size,boolean bold,Color color){JLabel l=new JLabel(text);l.setForeground(color);l.setFont(new Font("SansSerif",bold?Font.BOLD:Font.PLAIN,size));return l;}
    static JButton button(String text,boolean primary){JButton b=new JButton(text);b.setForeground(primary?BG:TEXT);b.setBackground(primary?CYAN:FIELD);b.setOpaque(true);b.setContentAreaFilled(true);b.setFocusPainted(true);b.setBorder(new CompoundBorder(new LineBorder(primary?CYAN:BORDER,1,true),new EmptyBorder(8,13,8,13)));b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));return b;}
    static JTextField text(String value){JTextField f=new JTextField(value);f.setBackground(FIELD);f.setForeground(TEXT);f.setCaretColor(TEXT);f.setBorder(new CompoundBorder(new LineBorder(BORDER),new EmptyBorder(7,8,7,8)));return f;}
    static JTextArea area(){JTextArea a=new JTextArea();a.setEditable(false);a.setBackground(PANEL);a.setForeground(TEXT);a.setCaretColor(TEXT);a.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));a.setBorder(new EmptyBorder(8,10,8,10));return a;}
    static JScrollPane scroll(Component c){JScrollPane s=new JScrollPane(c);s.setBorder(new LineBorder(BORDER));s.getVerticalScrollBar().setUnitIncrement(16);return s;}
    static JPanel flow(Component... children){JPanel p=panel(new FlowLayout(FlowLayout.LEFT,8,4));p.setOpaque(false);for(Component c:children)p.add(c);return p;}
    static JPanel page(String title,String subtitle,Component body){JPanel p=panel(new BorderLayout(0,18));p.setBorder(new EmptyBorder(20,24,20,24));JPanel head=panel(new GridLayout(2,1,0,5));head.add(label(title,27,true,TEXT));head.add(label(subtitle,13,false,MUTED));p.add(head,BorderLayout.NORTH);p.add(body,BorderLayout.CENTER);return p;}
    static void table(JTable table){table.setRowHeight(30);table.setBackground(PANEL);table.setForeground(TEXT);table.setShowGrid(false);table.setFillsViewportHeight(true);table.setSelectionBackground(new Color(21,75,115));table.setAutoCreateRowSorter(true);table.getTableHeader().setReorderingAllowed(false);table.getTableHeader().setFont(new Font("SansSerif",Font.BOLD,12));table.setIntercellSpacing(new Dimension(8,0));}
}
