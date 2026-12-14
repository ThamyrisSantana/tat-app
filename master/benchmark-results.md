### Startup and scrolling (Macrobenchmark)

Measured on sdk_gphone64_x86_64, Android API 34, demo mode, release build, 10 runs each (median).

| Measure | Without profile | With Baseline Profile | Change |
|---|---|---|---|
| Cold start to Início (time to initial display) | 1255 ms | 1113 ms | −11% |
| Customer list: typical frame (P50 CPU time) | 59.3 ms | 56.5 ms | −5% |
| Customer list: slow frames (P90 CPU time) | 93.4 ms | 97.2 ms | +4% |
