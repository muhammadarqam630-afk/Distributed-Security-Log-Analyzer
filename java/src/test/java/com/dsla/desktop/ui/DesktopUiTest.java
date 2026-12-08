package com.dsla.desktop.ui;

import java.io.IOException;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.List;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DesktopUiTest {
    @Test void csvSupportsQuotedCommaAndQuote()throws Exception {var c=CsvTable.parse("engine,detail\r\nMPI,\"a,b\"\r\nCUDA,\"a\"\"b\"\r\n");assertEquals(2,c.getRowCount());assertEquals("a,b",c.getValueAt(0,1));assertEquals("a\"b",c.getValueAt(1,1));}
    @Test void csvSupportsEmbeddedNewlineAndBom()throws Exception {var c=CsvTable.parse("\uFEFFengine,note\nMPI,\"line1\nline2\"\n");assertEquals("engine",c.getColumnName(0));assertEquals("line1\nline2",c.getValueAt(0,1));}
    @Test void csvRejectsWidthMismatch(){assertThrows(IOException.class,()->CsvTable.parse("a,b\n1,2,3\n"));}
    @Test void csvRejectsUnclosedQuote(){assertThrows(IOException.class,()->CsvTable.parse("a,b\n1,\"2"));}
    @Test void csvRejectsDuplicateHeaders(){assertThrows(IOException.class,()->CsvTable.parse("a,a\n1,2\n"));}
    @Test void csvRejectsTextAfterQuote(){assertThrows(IOException.class,()->CsvTable.parse("a,b\n1,\"x\"z\n"));}
    @Test void csvKeepsTrailingEmptyField()throws Exception {assertEquals("",CsvTable.parse("a,b\n1,").getValueAt(0,1));}
    @Test void chartPaintsZeroAndActualBarsOnEdt()throws Exception {SwingUtilities.invokeAndWait(()->{var chart=new ChartPanel();chart.setSize(400,220);var image=new BufferedImage(400,220,BufferedImage.TYPE_INT_RGB);var g=image.createGraphics();try{chart.paint(g);chart.setBars(List.of(new ChartPanel.Bar("Zero",0,Color.RED,"0"),new ChartPanel.Bar("Five",5,Color.GREEN,"5")),"Empty");chart.paint(g);}finally{g.dispose();}});}
}
