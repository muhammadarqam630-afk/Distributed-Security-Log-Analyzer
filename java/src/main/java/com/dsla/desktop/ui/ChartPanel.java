package com.dsla.desktop.ui;
import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.*;
import java.util.List;

/** Actual-value bar chart; no placeholder data and no external chart dependency. */
final class ChartPanel extends JPanel {
    record Bar(String label,double value,Color color,String display){}
    private List<Bar> bars=List.of();private String empty="Run an analysis to populate this chart.";
    ChartPanel(){setOpaque(true);setBackground(Theme.PANEL);setPreferredSize(new Dimension(360,200));getAccessibleContext().setAccessibleName("Bar chart of actual measured values");ToolTipManager.sharedInstance().registerComponent(this);}
    void setBars(List<Bar> bars, String empty) {
        this.bars = List.copyOf(bars);
        this.empty = empty;
        String description = this.bars.isEmpty() ? empty : String.join(", ",
                this.bars.stream().map(bar -> bar.label() + " " + bar.display()).toList());
        getAccessibleContext().setAccessibleDescription(description);
        repaint();
    }
    private static final Font CHART_FONT = new Font("SansSerif", Font.PLAIN, 12);

    @Override public String getToolTipText(MouseEvent event) {
        if (bars.isEmpty()) return null;
        FontMetrics metrics = getFontMetrics(CHART_FONT);
        int line = rowHeight(metrics, getHeight());
        int top = firstRow(line, getHeight());
        if (event.getY() < top) return null;
        int row = (event.getY() - top) / line;
        if (row >= bars.size() || top + row * line + line / 2 + metrics.getDescent() + 4 > getHeight()) return null;
        Bar bar = bars.get(row);
        return bar.label() + " (" + bar.display() + ")";
    }

    private int rowHeight(FontMetrics metrics, int height) {
        return Math.max(metrics.getHeight(), Math.min(58, (height - 8) / bars.size()));
    }

    private int firstRow(int line, int height) {
        return Math.max(4, (height - line * bars.size()) / 2);
    }
    @Override protected void paintComponent(Graphics graphics){
        super.paintComponent(graphics);Graphics2D g=(Graphics2D)graphics.create();try{
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setFont(CHART_FONT);int width=getWidth(),height=getHeight();
            if(bars.isEmpty()){g.setColor(Theme.MUTED);g.drawString(empty,10,Math.max(24,height/2));return;}
            double max=bars.stream().mapToDouble(Bar::value).filter(Double::isFinite).max().orElse(0);if(max<=0)max=1;
            FontMetrics fm=g.getFontMetrics();
            int line=rowHeight(fm,height);
            int top=firstRow(line,height);
            int labelWidth=Math.min(205,Math.max(94,width*2/5)),end=Math.max(labelWidth+3,width-64);
            int track=Math.max(1,end-labelWidth);
            for(int i=0;i<bars.size()&&top+i*line+line/2+fm.getDescent()+4<=height;i++){
                Bar b=bars.get(i);int y=top+i*line,base=y+line/2+4;String label=b.label();while(label.length()>1&&fm.stringWidth(label)>labelWidth-12)label=label.substring(0,Math.max(0,label.length()-2))+"…";g.setColor(Theme.MUTED);g.drawString(label,3,base);g.setColor(Theme.FIELD);g.fillRoundRect(labelWidth,y+line/2-7,track,14,7,7);int filled=(int)Math.round(track*Math.max(0,b.value())/max);g.setColor(b.color());if(filled>0)g.fillRoundRect(labelWidth,y+line/2-7,filled,14,7,7);g.setColor(Theme.TEXT);g.drawString(b.display(),end+6,base);
            }
        }finally{g.dispose();}
    }
}
