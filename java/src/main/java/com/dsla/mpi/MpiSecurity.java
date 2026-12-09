package com.dsla.mpi;
import com.dsla.distributed.model.*;
import com.dsla.distributed.analysis.DistributedResultAggregator;
import com.dsla.model.*;
import com.dsla.benchmark.ResultValidator;
import java.util.*;
import java.io.*;
import java.security.*;
import java.nio.charset.StandardCharsets;

public final class MpiSecurity {
    private MpiSecurity() {}
    public static AnalysisResult aggregate(List<List<DistributedTask>> plan,
            List<List<TaskResponse>> responses,int records,int invalid,int threshold) throws InterruptedException {
        if(plan.size()!=responses.size()) throw new IllegalArgumentException("Rank count mismatch");
        for(int rank=0;rank<plan.size();rank++) {
            if(plan.get(rank).size()!=responses.get(rank).size()) throw new IllegalArgumentException("Missing rank responses");
            for(int i=0;i<plan.get(rank).size();i++) {
                var response=responses.get(rank).get(i);
                if(!response.workerId().equals("rank-"+rank)||!response.matchesTask(plan.get(rank).get(i)))
                    throw new IllegalArgumentException("Wrong rank or assigned task response");
            }
        }
        return new DistributedResultAggregator().aggregate(plan.stream().flatMap(List::stream).toList(),
            responses.stream().flatMap(List::stream).toList(),records,invalid,threshold).securityResult();
    }
    public static void requireMatch(AnalysisResult expected,AnalysisResult actual) {
        new ResultValidator().requireMatch(expected,actual);
    }
    /** Stable fingerprint of all fields compared by ResultValidator, excluding timing/mode. */
    public static String digest(AnalysisResult a) {
        try {
            var bytes=new ByteArrayOutputStream(); var out=new DataOutputStream(bytes);
            out.writeInt(a.getTotalLogs());out.writeInt(a.getValidLogs());out.writeInt(a.getSuccessfulLogins());
            out.writeInt(a.getFailedLogins());out.writeInt(a.getInvalidLogs());
            for(var map:List.of(a.getFailuresByIp(),a.getFailuresByUsername(),a.getSuspiciousIps(),a.getSuspiciousUsernames())) {
                out.writeInt(map.size()); for(var e:new TreeMap<>(map).entrySet()){str(out,e.getKey());out.writeInt(e.getValue());}
            }
            List<byte[]> alerts=new ArrayList<>();
            for(var alert:a.getAlerts()) {
                var buf=new ByteArrayOutputStream();var row=new DataOutputStream(buf);
                str(row,alert.getRule());str(row,alert.getTarget());row.writeInt(alert.getFailedAttempts());
                str(row,alert.getSeverity());str(row,alert.getDescription());
                // Keep the original fingerprint encoding for unscored alerts.
                var score = alert.getRiskScore();
                if (score.isPresent()) row.writeInt(score.getAsInt());
                alerts.add(buf.toByteArray());
            }
            alerts.sort(Arrays::compareUnsigned);out.writeInt(alerts.size());
            for(var alert:alerts){out.writeInt(alert.length);out.write(alert);}
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()));
        }catch(IOException|NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static void str(DataOutputStream out,String s) throws IOException {
        if(s==null){out.writeInt(-1);return;}byte[] bytes=s.getBytes(StandardCharsets.UTF_8);out.writeInt(bytes.length);out.write(bytes);
    }
}
