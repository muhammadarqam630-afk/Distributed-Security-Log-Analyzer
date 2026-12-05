# Phase 4 Synchronization Benchmark

Fixed total workload per configuration.
Worker pool creation is excluded from timing.
Unsafe counter timings are not correctness-qualified speedups.
Speedup compares against one worker using the same technique.

| Mode | Threads | Median ms | Correct runs | Lost updates | Attempted ops/s | Speedup | Efficiency % |
|---|---:|---:|---:|---:|---:|---:|---:|
| UNSAFE | 1 | 1.2325 | 5/5 | 0 | 649087221.10 | NA | NA |
| UNSAFE | 2 | 1.0182 | 0/5 | 1875651 | 785700255.35 | NA | NA |
| UNSAFE | 4 | 0.7666 | 0/5 | 2395410 | 1043569006.00 | NA | NA |
| UNSAFE | 8 | 0.7781 | 0/5 | 2720336 | 1028145482.59 | NA | NA |
| SYNCHRONIZED_METHOD | 1 | 15.0403 | 5/5 | 0 | 53190428.38 | 0.997301 | 99.730059 |
| SYNCHRONIZED_METHOD | 2 | 15.7158 | 5/5 | 0 | 50904185.60 | 0.970247 | 48.512325 |
| SYNCHRONIZED_METHOD | 4 | 21.5605 | 5/5 | 0 | 37104890.89 | 0.706927 | 17.673175 |
| SYNCHRONIZED_METHOD | 8 | 24.2404 | 5/5 | 0 | 33002755.73 | 0.621326 | 7.766580 |
| SYNCHRONIZED_BLOCK | 1 | 15.2107 | 5/5 | 0 | 52594555.15 | 1.003951 | 100.395117 |
| SYNCHRONIZED_BLOCK | 2 | 19.4941 | 5/5 | 0 | 41038057.67 | 0.769012 | 38.450608 |
| SYNCHRONIZED_BLOCK | 4 | 27.3098 | 5/5 | 0 | 29293513.68 | 0.549327 | 13.733165 |
| SYNCHRONIZED_BLOCK | 8 | 27.9642 | 5/5 | 0 | 28608005.95 | 0.537208 | 6.715104 |
| REENTRANT_LOCK | 1 | 13.8998 | 5/5 | 0 | 57554784.96 | 1.000187 | 100.018705 |
| REENTRANT_LOCK | 2 | 28.4961 | 5/5 | 0 | 28074017.15 | 0.490014 | 24.500721 |
| REENTRANT_LOCK | 4 | 19.8469 | 5/5 | 0 | 40308562.04 | 0.700578 | 17.514448 |
| REENTRANT_LOCK | 8 | 20.0517 | 5/5 | 0 | 39896866.60 | 0.687214 | 8.590169 |
| ATOMIC | 1 | 6.0812 | 5/5 | 0 | 131552982.96 | 0.996662 | 99.666184 |
| ATOMIC | 2 | 22.9561 | 5/5 | 0 | 34849125.07 | 0.266361 | 13.318029 |
| ATOMIC | 4 | 23.3742 | 5/5 | 0 | 34225770.29 | 0.261767 | 6.544181 |
| ATOMIC | 8 | 19.8353 | 5/5 | 0 | 40332135.13 | 0.307306 | 3.841321 |
