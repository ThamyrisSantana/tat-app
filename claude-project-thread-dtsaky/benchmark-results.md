### Startup and scrolling (Macrobenchmark)

Measured on sdk_gphone64_x86_64, Android API 34, demo mode, release build, 10 runs each (median).

| Measure | Without profile | With Baseline Profile | Change |
|---|---|---|---|
| Cold start to Início (time to initial display) | 1460 ms | 1177 ms | −19% |
| Customer list: typical frame (P50 CPU time) | 59.5 ms | 61.3 ms | +3% |
| Customer list: slow frames (P90 CPU time) | 85.5 ms | 85.8 ms | +0% |
