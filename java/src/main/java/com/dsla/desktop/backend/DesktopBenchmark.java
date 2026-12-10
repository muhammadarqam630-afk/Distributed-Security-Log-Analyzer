package com.dsla.desktop.backend;

import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.util.function.Consumer;

/** Measures engine analysis and full report latency for isolated, verified executions. */
public final class DesktopBenchmark {
    public record Sample(Engine engine,int run,double wallMillis,double analysisMillis,String datasetHash,String securityHash,Path directory){}
    public record Summary(Engine engine,double medianMillis,double wallMedianMillis,double speedup,double recordsPerSecond,int runs){}
    public record Result(List<Sample> samples,List<Summary> summaries,int records,int threshold,String datasetHash,String securityHash,String analysisTimingScope) {
        public Result{samples=List.copyOf(samples);summaries=List.copyOf(summaries);}
        public void export(Path destination)throws IOException{
            StringBuilder b=new StringBuilder("engine,run,records,threshold,timing_scope,wall_ms,dataset_sha256,security_sha256,analysis_timing_scope,analysis_ms\n");
            for(var s:samples)b.append(String.format(Locale.ROOT,"%s,%d,%d,%d,desktop_child_end_to_end,%.6f,%s,%s,%s,%.6f%n",s.engine().name(),s.run(),records,threshold,s.wallMillis(),s.datasetHash(),s.securityHash(),analysisTimingScope,s.analysisMillis()));
            Files.writeString(destination,b.toString(),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
        }
    }
    private DesktopBenchmark(){}
    public static Result run(RunController controller,RunRequest base,List<Engine> selected,int warmups,int runs,RunController.Cancellation cancel,Consumer<String> status,Consumer<String> console)throws Exception{
        if (selected.contains(Engine.ADVANCED_DETECTION)) {
            throw new IllegalArgumentException("Advanced detection uses a different rule set and cannot be included in an engine comparison.");
        }
        LinkedHashSet<Engine> unique=new LinkedHashSet<>();unique.add(Engine.SEQUENTIAL);unique.addAll(selected);var engines=List.copyOf(unique);
        if(warmups<0||warmups>5||runs<1||runs>10||engines.size()<2)throw new IllegalArgumentException("Select another engine; warm-ups 0–5, repeats 1–10");
        cancel.check();
        if(engines.contains(Engine.MPI))base=base.withPython(controller.resolveMpiPython(base.python()));
        var samples=new ArrayList<Sample>();String hash=null,digest=null;int records=-1;
        for(int run=-warmups;run<runs;run++)for(int i=0;i<engines.size();i++){
            cancel.check();Engine e=engines.get(Math.floorMod(run+i,engines.size()));status.accept((run<0?"Warm-up ":"Measured ")+(run<0?run+warmups+1:run+1)+" · "+e);
            var result=controller.executePrepared(base.withEngine(e),cancel,console);
            if(hash==null){hash=result.datasetHash();digest=result.securityHash();records=result.snapshot().total();}
            if(!hash.equals(result.datasetHash())||!digest.equals(result.securityHash())||records!=result.snapshot().total())throw new IllegalStateException("Benchmark security or dataset mismatch");
            if(run>=0)samples.add(new Sample(e,run+1,result.wallMillis(),result.snapshot().analysisMillis(),hash,digest,result.directory()));
        }
        double baseline=median(samples.stream().filter(s->s.engine()==Engine.SEQUENTIAL).mapToDouble(Sample::analysisMillis).toArray());
        var summaries=new ArrayList<Summary>();
        for(Engine e:engines){
            var engineSamples=samples.stream().filter(s->s.engine()==e).toList();
            double analysis=median(engineSamples.stream().mapToDouble(Sample::analysisMillis).toArray());
            double wall=median(engineSamples.stream().mapToDouble(Sample::wallMillis).toArray());
            summaries.add(new Summary(e,analysis,wall,baseline/analysis,records*1000.0/analysis,runs));
        }
        String scope=LargeDatasetAnalysis.applies(base.dataset())?"desktop_batched_analysis":"desktop_parsed_to_global";
        return new Result(samples,summaries,records,base.threshold(),hash,digest,scope);
    }
    static double median(double[] data){if(data.length==0)throw new IllegalArgumentException("No samples");double[] x=data.clone();Arrays.sort(x);for(double d:x)if(!Double.isFinite(d)||d<=0)throw new IllegalArgumentException("Invalid timing");int n=x.length;return n%2==0?x[n/2-1]/2+x[n/2]/2:x[n/2];}
}
