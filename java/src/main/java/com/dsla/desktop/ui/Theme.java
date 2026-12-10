package com.dsla.desktop.ui;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.FontUIResource;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;

/** Shared obsidian design system. No third-party dependencies. */
final class Theme {
    static final Color BG=Color.decode("#0B0D11"), PANEL=Color.decode("#12151C"), FIELD=Color.decode("#1A1E27"), BORDER=Color.decode("#21242B"), TEXT=Color.decode("#F8FAFC"), MUTED=Color.decode("#94A3B8"), META=Color.decode("#64748B"), CYAN=Color.decode("#38BDF8"), GREEN=Color.decode("#6CCDA6"), RED=Color.decode("#F28B82"), GOLD=Color.decode("#E7B86B"), PURPLE=Color.decode("#B5A0E6");
    private static final Color ACTIVE=mix(PANEL,CYAN,.12f), HAIRLINE=new Color(255,255,255,15);
    private static final String FONT=chooseFont();
    private Theme(){}
    private static String chooseFont(){var names=Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());for(String f:new String[]{"Inter","Segoe UI Variable","Segoe UI","SF Pro Text","SansSerif"})if(names.contains(f))return f;return Font.SANS_SERIF;}
    static Font font(int size,boolean bold){return new Font(FONT,bold?Font.BOLD:Font.PLAIN,size);}
    static void install(){
        try{UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());}catch(Exception ignored){}
        var font=new FontUIResource(font(14,false));
        for(Object key:UIManager.getDefaults().keySet().toArray())if(UIManager.get(key) instanceof FontUIResource)UIManager.put(key,font);
        for(String key:new String[]{"Panel.background","Viewport.background","ScrollPane.background","OptionPane.background","FileChooser.background","PopupMenu.background","List.background","Table.background","TextArea.background","TextField.background","ComboBox.background","Spinner.background","CheckBox.background","ToolTip.background","MenuItem.background","Menu.background"})UIManager.put(key,PANEL);
        for(String key:new String[]{"Label.foreground","Panel.foreground","Table.foreground","List.foreground","TextField.foreground","TextArea.foreground","ComboBox.foreground","Spinner.foreground","CheckBox.foreground","OptionPane.messageForeground","MenuItem.foreground","Button.foreground","TitledBorder.titleColor","ToolTip.foreground","Menu.foreground","FormattedTextField.foreground","TabbedPane.foreground"})UIManager.put(key,TEXT);
        for(String prefix:new String[]{"TextField","TextArea","FormattedTextField"}){UIManager.put(prefix+".caretForeground",TEXT);UIManager.put(prefix+".selectionBackground",ACTIVE);UIManager.put(prefix+".selectionForeground",TEXT);}
        for(String prefix:new String[]{"Table","List","ComboBox"}){UIManager.put(prefix+".selectionBackground",ACTIVE);UIManager.put(prefix+".selectionForeground",TEXT);}
        UIManager.put("Table.gridColor",BORDER);UIManager.put("TableHeader.background",FIELD);UIManager.put("TableHeader.foreground",MUTED);UIManager.put("Button.background",FIELD);UIManager.put("Button.select",ACTIVE);UIManager.put("Button.disabledText",META);UIManager.put("ProgressBar.foreground",CYAN);UIManager.put("ProgressBar.background",FIELD);
        for(String key:new String[]{"TabbedPane.background","TabbedPane.selected","TabbedPane.contentAreaColor","SplitPane.background","SplitPaneDivider.draggingColor","ScrollBar.track","ScrollBar.background"})UIManager.put(key,PANEL);
        UIManager.put("ScrollBar.thumb",FIELD);UIManager.put("FormattedTextField.background",FIELD);
        for(String key:new String[]{"TabbedPane.highlight","TabbedPane.light","TabbedPane.darkShadow","TabbedPane.shadow","SplitPane.highlight","SplitPane.darkShadow","SplitPane.shadow","ScrollBar.thumbHighlight","ScrollBar.thumbShadow","ScrollBar.thumbDarkShadow"})UIManager.put(key,BORDER);
        UIManager.put("TextField.border",new CompoundBorder(new LineBorder(BORDER,1,true),new EmptyBorder(7,9,7,9)));
    }
    private static Color mix(Color a,Color b,float t){t=Math.max(0,Math.min(1,t));return new Color(Math.round(a.getRed()+(b.getRed()-a.getRed())*t),Math.round(a.getGreen()+(b.getGreen()-a.getGreen())*t),Math.round(a.getBlue()+(b.getBlue()-a.getBlue())*t));}
    static Graphics2D smooth(Graphics graphics){Graphics2D g=(Graphics2D)graphics.create();g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);return g;}
    private static void surface(Graphics2D g,int w,int h,int radius,Paint fill,Color outline){if(w<2||h<2)return;var shape=new RoundRectangle2D.Float(.5f,.5f,w-1f,h-1f,radius*2f,radius*2f);g.setPaint(fill);g.fill(shape);g.setColor(outline);g.draw(shape);}
    /** EDT timer, 150 ms smoothstep; no timers remain active after the transition. */
    private static final class Motion {
        private float value,start,target;private long began;private final Timer timer;
        Motion(JComponent c){timer=new Timer(15,e->{float t=Math.min(1,(System.nanoTime()-began)/150_000_000f);value=start+(target-start)*t*t*(3-2*t);c.repaint();if(t>=1)((Timer)e.getSource()).stop();});}
        void to(float next){if(next==target)return;start=value;target=next;began=System.nanoTime();timer.restart();}
    }
    private static final class Card extends JPanel {
        private final Motion motion=new Motion(this);
        Card(LayoutManager layout){super(layout);setOpaque(false);setBackground(PANEL);setBorder(new EmptyBorder(20,20,20,20));addMouseListener(new MouseAdapter(){public void mouseEntered(MouseEvent e){motion.to(1);}public void mouseExited(MouseEvent e){motion.to(0);}});}
        @Override protected void paintComponent(Graphics graphics){Graphics2D g=smooth(graphics);try{surface(g,getWidth(),getHeight(),10,mix(PANEL,FIELD,motion.value*.30f),new Color(255,255,255,15+Math.round(motion.value*10)));}finally{g.dispose();}super.paintComponent(graphics);}
    }
    private static final class ModernButton extends JButton {
        private final boolean primary,nav;private boolean active;private final Motion motion=new Motion(this);
        ModernButton(String text,boolean primary,boolean nav){super(text);this.primary=primary;this.nav=nav;setOpaque(false);setContentAreaFilled(false);setBorderPainted(false);setFocusPainted(false);setRolloverEnabled(true);setForeground(primary?BG:TEXT);setBackground(FIELD);setFont(font(13,true));setBorder(new EmptyBorder(9,14,9,14));setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));getModel().addChangeListener(e->{motion.to(isEnabled()&&(getModel().isRollover()||getModel().isPressed())?1:0);repaint();});addFocusListener(new FocusAdapter(){public void focusGained(FocusEvent e){repaint();}public void focusLost(FocusEvent e){repaint();}});}
        void active(boolean value){active=value;setForeground(value?CYAN:MUTED);repaint();}
        @Override protected void paintComponent(Graphics graphics){Graphics2D g=smooth(graphics);try{int w=getWidth(),h=getHeight();if(w>1&&h>1){float hover=motion.value;Color base=nav?(active?ACTIVE:PANEL):FIELD;Color fill=mix(base,nav?ACTIVE:TEXT,hover*(nav?.45f:.06f));if(getModel().isPressed())fill=mix(fill,CYAN,.12f);Paint paint=fill;if(primary&&isEnabled()){Color top=mix(CYAN,Color.WHITE,.14f+hover*.12f);paint=new GradientPaint(0,0,top,0,h,Color.decode("#38A9DC"));}if(!isEnabled())paint=FIELD;surface(g,w,h,6,paint,nav&&!active?new Color(0,0,0,0):HAIRLINE);if(nav&&active){g.setColor(CYAN);g.fillRoundRect(2,8,3,Math.max(1,h-16),3,3);}if(hasFocus()){g.setColor(new Color(56,189,248,155));g.drawRoundRect(2,2,w-5,h-5,10,10);}}}finally{g.dispose();}super.paintComponent(graphics);}
    }
    static JPanel panel(LayoutManager layout){JPanel p=new JPanel(layout);p.setBackground(BG);return p;}
    static JPanel card(LayoutManager layout){return new Card(layout);}
    static JLabel label(String text,int size,boolean bold,Color color){JLabel l=new JLabel(text);l.setForeground(color);l.setFont(font(size,bold));return l;}
    static JButton button(String text,boolean primary){return new ModernButton(text,primary,false);}
    static JButton navButton(String text){return new ModernButton(text,false,true);}
    static void navActive(JButton button,boolean active){if(button instanceof ModernButton b)b.active(active);}
    static JLabel pill(String text,Color color){JLabel l=new JLabel(text,SwingConstants.CENTER){@Override protected void paintComponent(Graphics graphics){Graphics2D g=smooth(graphics);try{surface(g,getWidth(),getHeight(),5,mix(PANEL,color,.09f),HAIRLINE);}finally{g.dispose();}super.paintComponent(graphics);}};l.setFont(font(10,true));l.setForeground(color);l.setOpaque(false);l.setBorder(new EmptyBorder(4,6,4,6));return l;}
    static JLabel metric(){JLabel l=new JLabel("\u2014"){@Override protected void paintComponent(Graphics g){int size=34;while(size>14&&getFontMetrics(new Font(Font.MONOSPACED,Font.BOLD,size)).stringWidth(getText())>getWidth())size--;Font desired=new Font(Font.MONOSPACED,Font.BOLD,size);if(!desired.equals(getFont()))setFont(desired);super.paintComponent(g);}};l.setForeground(TEXT);l.setFont(new Font(Font.MONOSPACED,Font.BOLD,34));return l;}
    static JTextField text(String value){JTextField f=new JTextField(value);f.setBackground(FIELD);f.setForeground(TEXT);f.setCaretColor(TEXT);f.setBorder(new CompoundBorder(new LineBorder(BORDER,1,true),new EmptyBorder(8,10,8,10)));return f;}
    static JTextArea area(){JTextArea a=new JTextArea();a.setEditable(false);a.setBackground(PANEL);a.setForeground(TEXT);a.setCaretColor(TEXT);a.setFont(new Font(Font.MONOSPACED,Font.PLAIN,12));a.setBorder(new EmptyBorder(10,12,10,12));return a;}
    static JScrollPane scroll(Component c){JScrollPane s=new JScrollPane(c);s.setBorder(new LineBorder(BORDER,1,true));s.getVerticalScrollBar().setUnitIncrement(16);return s;}
    static JPanel flow(Component... children){JPanel p=panel(new FlowLayout(FlowLayout.LEFT,8,4));p.setOpaque(false);for(Component c:children)p.add(c);return p;}
    static JPanel page(String title,String subtitle,Component body){JPanel p=panel(new BorderLayout(0,22));p.setBorder(new EmptyBorder(24,24,24,24));JPanel head=panel(new GridLayout(2,1,0,5));head.add(label(title,28,true,TEXT));head.add(label(subtitle,13,false,MUTED));p.add(head,BorderLayout.NORTH);p.add(body,BorderLayout.CENTER);return p;}
    static void table(JTable table){table.setRowHeight(34);table.setBackground(PANEL);table.setForeground(TEXT);table.setShowGrid(false);table.setFillsViewportHeight(true);table.setSelectionBackground(ACTIVE);table.setAutoCreateRowSorter(true);table.getTableHeader().setReorderingAllowed(false);table.getTableHeader().setFont(font(12,true));table.setIntercellSpacing(new Dimension(8,0));}
}
