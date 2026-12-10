package com.dsla.desktop.ui;

import javax.swing.*;
import java.awt.*;
import java.util.List;

/** Actual-value bar chart; no placeholder data or external chart dependency. */
final class ChartPanel extends JPanel {
    record Bar(String label,double value,Color color,String display){}
    private List<Bar> bars=List.of();private String empty="Run an analysis to populate this chart.";
    ChartPanel(){setOpaque(false);setBackground(Theme.PANEL);setPreferredSize(new Dimension(360,200));getAccessibleContext().setAccessibleName("Bar chart of actual measured values");}
    void setBars(List<Bar> bars,String empty){this.bars=List.copyOf(bars);this.empty=empty;repaint();}
    @Override protected void paintComponent(Graphics graphics){
        super.paintComponent(graphics);Graphics2D g=Theme.smooth(graphics);try{
            g.setFont(Theme.font(12,false));int width=getWidth(),height=getHeight();
            if(bars.isEmpty()){paintEmpty(g,width,height);return;}
            double max=bars.stream().mapToDouble(Bar::value).filter(Double::isFinite).max().orElse(0);if(max<=0)max=1;
            int line=Math.max(18,Math.min(58,(height-16)/Math.max(1,bars.size()))),labelWidth=Math.min(180,Math.max(94,width/3));
            FontMetrics fm=g.getFontMetrics();int valueWidth=bars.stream().mapToInt(b->fm.stringWidth(b.display())).max().orElse(0)+12;int end=Math.max(labelWidth+3,width-valueWidth);int track=Math.max(1,end-labelWidth);
            for(int i=0;i<bars.size()&&12+i*line+line/2<height;i++){
                Bar b=bars.get(i);int y=Math.max(8,(height-line*bars.size())/2)+i*line,base=y+line/2+4;String label=b.label();while(label.length()>1&&fm.stringWidth(label)>labelWidth-12)label=label.substring(0,Math.max(0,label.length()-2))+"…";
                g.setColor(Theme.MUTED);g.drawString(label,3,base);g.setColor(Theme.FIELD);g.fillRoundRect(labelWidth,y+line/2-5,track,10,10,10);
                int filled=Double.isFinite(b.value())?(int)Math.round(track*Math.max(0,b.value())/max):0;g.setColor(b.color());if(filled>0)g.fillRoundRect(labelWidth,y+line/2-5,filled,10,10,10);g.setColor(Theme.TEXT);g.drawString(b.display(),end+6,base);
            }
        }finally{g.dispose();}
    }
    private void paintEmpty(Graphics2D g,int width,int height){
        int cx=width/2,cy=Math.max(24,height/2-12);g.setColor(new Color(148,163,184,30));g.fillRoundRect(cx-24,cy-30,48,48,16,16);g.setColor(new Color(148,163,184,110));g.setStroke(new BasicStroke(1.5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.drawLine(cx-13,cy+6,cx-13,cy-17);g.drawLine(cx-13,cy+6,cx+14,cy+6);g.drawRoundRect(cx-8,cy-3,4,8,2,2);g.drawRoundRect(cx,cy-11,4,16,2,2);g.drawRoundRect(cx+8,cy-17,4,22,2,2);
        g.setFont(Theme.font(12,false));g.setColor(Theme.MUTED);FontMetrics fm=g.getFontMetrics();int y=cy+38;String line="";for(String word:empty.split(" ")){String next=line.isEmpty()?word:line+" "+word;if(!line.isEmpty()&&fm.stringWidth(next)>Math.max(20,width-16)){g.drawString(line,Math.max(4,(width-fm.stringWidth(line))/2),y);y+=fm.getHeight();line=word;}else line=next;}g.drawString(line,Math.max(4,(width-fm.stringWidth(line))/2),y);
    }
}
