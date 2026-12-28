### Startup and scrolling (Macrobenchmark)

Measured on sdk_gphone64_x86_64, Android API 34, demo mode, release build, 10 runs each (median).

| Measure | Without profile | With Baseline Profile | Change |
|---|---|---|---|
| Cold start to Início (time to initial display) | 1142 ms | 1024 ms | −10% |
| Customer list: typical frame (P50 CPU time) | 57.9 ms | 54.5 ms | −6% |
| Customer list: slow frames (P90 CPU time) | 85.9 ms | 86.3 ms | +0% |
