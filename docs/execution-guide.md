# Engine Execution Guide

Build the project from the repository root. The following examples share one generated dataset.

~~~powershell
mvn -B -ntp -f java/pom.xml package
$jar = 'java/target/distributed-security-log-analyzer-1.0-SNAPSHOT.jar'
$inputCsv = 'java/target/auth-demo.csv'
java -jar $jar generate $inputCsv 1000 42
~~~

## Four local Java engines

~~~powershell
java -jar $jar $inputCsv
java -jar $jar parallel $inputCsv 4 RUNNABLE
java -jar $jar producer-consumer $inputCsv 4 128
java -jar $jar forkjoin $inputCsv 4 128
~~~

The parallel command also accepts `THREAD`. Its thread count is separate from the producer-consumer queue capacity and Fork/Join task threshold.

## Three additional batch engines

To use **distributed execution**, run the worker and coordinator commands in separate terminals. Configure both processes with [TLS settings](phase-19-backend-security.md) for authenticated transport.

~~~powershell
java -cp java/target/classes com.dsla.distributed.cli.WorkerMain 127.0.0.1 5001 worker-a
java -cp java/target/classes com.dsla.distributed.cli.CoordinatorMain --dataset $inputCsv --workers worker-a@127.0.0.1:5001 --verify
~~~

For **MPI**, build the optional MPJ classes and invoke the local multicore launcher.

~~~powershell
powershell -NoProfile -File scripts/phase7/build.ps1
python scripts/phase7/launch.py --dataset $inputCsv --output java/target/mpi-demo --ranks 4 --device multicore
~~~

For **CUDA**, build the native executable and pass it explicitly.

~~~powershell
java -jar $jar cuda $inputCsv native/cuda/build/dsla_cuda.exe
~~~

## Live and advanced commands

~~~powershell
java -jar $jar advanced-detection --help
java -jar $jar advanced-detection-parallel --help
java -jar $jar monitor $inputCsv --threshold 5 --run-seconds 2
~~~

The [monitor guide](phase-18-realtime-monitoring.md) covers following an active writer, rotation, and GUI callbacks. The [desktop guide](gui/user-guide.md) lists the available desktop launch modes.
