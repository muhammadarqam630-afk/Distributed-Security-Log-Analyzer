package com.dsla.desktop.backend;

import java.io.IOException;
import java.util.*;
import java.util.regex.*;

/** Read the existing DSLA report without guessing or manufacturing findings. */
public record ReportSnapshot(int total,int valid,int successful,int failed,int invalid,int alertCount,
        double analysisMillis,List<Alert> alerts,String report) {
    public record Alert(String severity,String rule,String details){
        private static final Pattern FIELDS = Pattern.compile(
                "^Target: (.*?) \\| (?:Failed attempts|Distinct accounts|Distinct IPs): [0-9]+"
                        + "(?: \\| Risk score: (100|[0-9]{1,2}))? \\| ");

        public OptionalInt riskScore() {
            Matcher matcher = FIELDS.matcher(details);
            return matcher.find() && matcher.group(2) != null
                    ? OptionalInt.of(Integer.parseInt(matcher.group(2))) : OptionalInt.empty();
        }

        public Optional<String> target() {
            Matcher matcher = FIELDS.matcher(details);
            return matcher.find() ? Optional.of(matcher.group(1)) : Optional.empty();
        }
    }
    public ReportSnapshot { alerts=List.copyOf(alerts); }
    public static ReportSnapshot parse(String report)throws IOException{
        report = report.replace("\r\n", "\n");
        int total=count(report,"Total Logs"),valid=count(report,"Valid Logs"),success=count(report,"Successful Logins"),failed=count(report,"Failed Logins"),invalid=count(report,"Invalid Logs"),count=count(report,"Total Alerts");
        if((long)success+failed!=valid||(long)valid+invalid!=total)throw new IOException("Inconsistent report totals");
        String time=field(report,"Execution Time");double ms;
        try{if(!time.endsWith(" ms"))throw new NumberFormatException();ms=Double.parseDouble(time.substring(0,time.length()-3));}catch(NumberFormatException e){throw new IOException("Invalid execution time",e);}
        if(!Double.isFinite(ms)||ms<0)throw new IOException("Invalid execution time");
        int section=report.indexOf("SECURITY ALERTS\n");if(section<0)throw new IOException("Missing alert section");
        List<Alert> alerts=new ArrayList<>();Pattern pattern=Pattern.compile("^([0-9]+)\\. \\[([^\\]]+)] ([^|]+) \\| (.*)$");
        for(String line:report.substring(section).split("\n")){
            Matcher m=pattern.matcher(line.stripTrailing());if(m.matches()){
                if(!m.group(1).equals(Integer.toString(alerts.size()+1)))throw new IOException("Nonsequential alert number");
                alerts.add(new Alert(m.group(2),m.group(3).trim(),m.group(4)));
            }
        }
        if(alerts.size()!=count)throw new IOException("Alert count mismatch");
        return new ReportSnapshot(total,valid,success,failed,invalid,count,ms,alerts,report);
    }
    private static String field(String report,String name)throws IOException{
        Matcher m=Pattern.compile("(?m)^"+Pattern.quote(name)+": (.+)\\s*$").matcher(report);if(!m.find())throw new IOException("Missing report field: "+name);String v=m.group(1).trim();if(m.find())throw new IOException("Duplicate report field: "+name);return v;
    }
    private static int count(String report,String name)throws IOException{try{int n=Integer.parseInt(field(report,name));if(n<0)throw new NumberFormatException();return n;}catch(NumberFormatException e){throw new IOException("Invalid count: "+name,e);}}
    public Map<String,Long> rules(){Map<String,Long> m=new TreeMap<>();for(var a:alerts)m.merge(a.rule(),1L,Long::sum);return Collections.unmodifiableMap(m);}
}
