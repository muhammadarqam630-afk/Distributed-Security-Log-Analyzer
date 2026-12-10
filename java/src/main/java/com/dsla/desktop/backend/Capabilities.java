package com.dsla.desktop.backend;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.TimeUnit;

/** Availability is a prerequisite check, not proof of working hardware or runtime. */
public final class Capabilities {
    private Capabilities(){}
    public static Path mpjHome(){String home=System.getenv("MPJ_HOME");return Path.of(home==null||home.isBlank()?"C:/mpj":home);}
    public static boolean mpiReady(Path root){return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")&&Files.isRegularFile(mpjHome().resolve("bin/mpjrun.bat"))&&Files.isRegularFile(root.resolve("java/target/mpi-classes/com/dsla/mpi/MpiMain.class"))&&Files.isRegularFile(root.resolve("scripts/phase7/launch.py"));}
    /** Best-effort real driver inventory; never equates inventory with kernel success. */
    public static String gpuInventory() throws InterruptedException {
        Path log=null;Process p=null;
        try{
            log=Files.createTempFile("dsla-gpu-inventory-",".txt");
            p=new ProcessBuilder("nvidia-smi","--query-gpu=name,driver_version,memory.total","--format=csv,noheader").redirectErrorStream(true).redirectOutput(log.toFile()).start();
            if(!p.waitFor(5,TimeUnit.SECONDS))return "NVIDIA inventory timed out. No kernel was executed.";
            String text=ProcessSupport.tail(log,8192).strip();
            return p.exitValue()==0&&!text.isBlank()?"NVIDIA driver inventory (name, driver, memory):\n"+text:"NVIDIA inventory unavailable: "+text;
        }catch(IOException e){return "nvidia-smi unavailable: "+e.getMessage();}
        finally{if(p!=null&&p.isAlive())ProcessSupport.stop(p);if(log!=null)try{Files.deleteIfExists(log);}catch(IOException ignored){}}
    }
    public static String status(Engine engine,Path root,Path exe){return switch(engine){case MPI->mpiReady(root)?"MPJ files present; runtime verified on execution":"MPJ unavailable/unbuilt (run scripts/phase7/build.ps1)";case CUDA->exe!=null&&Files.isRegularFile(exe)?"Native executable present; GPU verified on execution":"CUDA executable missing; NVIDIA host required";case ADVANCED_DETECTION->"60-second detection windows; expected login hours 09:00 to 17:00 (log time)";case DISTRIBUTED->"Local TCP workers or trusted remote TSV";default->"Available with Java";};}
}
