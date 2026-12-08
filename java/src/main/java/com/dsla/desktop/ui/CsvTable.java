package com.dsla.desktop.ui;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import javax.swing.table.AbstractTableModel;

/** Bounded, strict CSV viewer supporting quoted commas, quotes and embedded newlines. */
final class CsvTable extends AbstractTableModel {
    private final List<String> headers;private final List<List<String>> rows;
    CsvTable(List<String> headers,List<List<String>> rows){this.headers=List.copyOf(headers);this.rows=rows.stream().map(List::copyOf).toList();}
    static CsvTable read(Path path)throws IOException{if(Files.size(path)>8L*1024*1024)throw new IOException("CSV preview is limited to 8 MB. Use a smaller summary file.");return parse(Files.readString(path));}
    static CsvTable parse(String text)throws IOException{
        text=text.replaceFirst("^\uFEFF","");List<List<String>> all=new ArrayList<>();List<String> row=new ArrayList<>();StringBuilder cell=new StringBuilder();boolean quoted=false,closed=false;
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            if(quoted){if(c=='"'){if(i+1<text.length()&&text.charAt(i+1)=='"'){cell.append('"');i++;}else{quoted=false;closed=true;}}else cell.append(c);continue;}
            if(c=='"'){if(closed||cell.length()!=0)throw new IOException("Misplaced CSV quote");quoted=true;continue;}
            if(c==','||c=='\n'||c=='\r'){
                row.add(cell.toString());cell.setLength(0);closed=false;
                if(c!=','){if(c=='\r'&&i+1<text.length()&&text.charAt(i+1)=='\n')i++;all.add(List.copyOf(row));row.clear();if(all.size()>50001)throw new IOException("CSV exceeds 50,000 preview rows");}continue;
            }
            if(closed)throw new IOException("Text after closing CSV quote");cell.append(c);
        }
        if(quoted)throw new IOException("Unclosed CSV quote");if(!row.isEmpty()||cell.length()>0||closed){row.add(cell.toString());all.add(List.copyOf(row));}
        if(all.isEmpty()||all.size()>50001)throw new IOException("Empty or oversized CSV");List<String> h=all.remove(0);if(h.size()>128||h.stream().anyMatch(String::isBlank)||new HashSet<>(h).size()!=h.size())throw new IOException("Invalid CSV headers");for(var line:all)if(line.size()!=h.size())throw new IOException("CSV row width mismatch");return new CsvTable(h,all);
    }
    @Override public int getRowCount(){return rows.size();}@Override public int getColumnCount(){return headers.size();}@Override public String getColumnName(int column){return headers.get(column);}@Override public Object getValueAt(int r,int c){return rows.get(r).get(c);}
}
