### Startup and scrolling (Macrobenchmark)

Measured on sdk_gphone64_x86_64, Android API 34, demo mode, release build, 10 runs each (median).

| Measure | Without profile | With Baseline Profile | Change |
|---|---|---|---|
| Cold start to Início (time to initial display) | 1085 ms | 1130 ms | +4% |
| Customer list: typical frame (P50 CPU time) | 60.1 ms | 62.5 ms | +4% |
| Customer list: slow frames (P90 CPU time) | 92.5 ms | 89.7 ms | −3% |
