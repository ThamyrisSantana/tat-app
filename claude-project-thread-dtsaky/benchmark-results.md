### Startup and scrolling (Macrobenchmark)

Measured on sdk_gphone64_x86_64, Android API 34, demo mode, release build, 10 runs each (median).

| Measure | Without profile | With Baseline Profile | Change |
|---|---|---|---|
| Cold start to Início (time to initial display) | 1757 ms | 1367 ms | −22% |
| Customer list: typical frame (P50 CPU time) | 82.4 ms | 81.3 ms | −1% |
| Customer list: slow frames (P90 CPU time) | 116.1 ms | 127.0 ms | +9% |
