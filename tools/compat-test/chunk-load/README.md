# Arriving at an existing place while others explore

`LoadBench` requests 900 new chunks and, while they are generated, loads places that already exist. One worker thread
(`chunk-system.worker-threads: 1`, the default on 4 cores), time until the chunk under the player is there:

| | Paper 278 | r35 | r36 |
|---|---|---|---|
| median | 3006 ms | 2603 ms | 150 ms |
| longest | 9952 ms | 9108 ms | 452 ms |
| all new chunks done | 19.0 s | 18.2 s | 18.0 s |
