### Startup and scrolling (Macrobenchmark)

Measured on sdk_gphone64_x86_64, Android API 34, demo mode, release build, 10 runs each (median).

| Measure | Without profile | With Baseline Profile | Change |
|---|---|---|---|
| Cold start to Início (time to initial display) | 1682 ms | 1270 ms | −24% |
| Customer list: typical frame (P50 CPU time) | 67.6 ms | 71.7 ms | +6% |
| Customer list: slow frames (P90 CPU time) | 102.5 ms | 104.5 ms | +2% |
