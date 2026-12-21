### Startup and scrolling (Macrobenchmark)

Measured on sdk_gphone64_x86_64, Android API 34, demo mode, release build, 10 runs each (median).

| Measure | Without profile | With Baseline Profile | Change |
|---|---|---|---|
| Cold start to Início (time to initial display) | 1600 ms | 1299 ms | −19% |
| Customer list: typical frame (P50 CPU time) | 83.2 ms | 78.1 ms | −6% |
| Customer list: slow frames (P90 CPU time) | 120.3 ms | 111.8 ms | −7% |
