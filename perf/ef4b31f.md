| Build | Cold start, ms (median of 5) | CPU in first 6 s, ticks | Frames | Janky | p50 ms | p90 ms | p99 ms | Memory PSS, KB |
|---|---|---|---|---|---|---|---|---|
| 2.5.0 beta 6 | 344 ( 331 343 352 361 344 ) | 30 | 134 | 9 (6.72%) | 16 | 16 | 17 | 60586 |
| this commit | 324 ( 317 312 324 344 325 ) | 30 | 135 | 9 (6.67%) | 16 | 16 | 16 | 62914 |

| Build | Gesture | Frames | Janky | p50 ms | p90 ms | p99 ms |
|---|---|---|---|---|---|---|
| 2.5.0 beta 6 | swipe home pages | 0 | 0 | 4950 | 4950 | 4950 |
| 2.5.0 beta 6 | open app pages (first) | 6 | 4 | 150 | 300 | 300 |
| 2.5.0 beta 6 | scroll app pages | 117 | 14 | 16 | 26 | 89 |
| 2.5.0 beta 6 | close app pages | 1 | 1 | 20 | 20 | 20 |
| 2.5.0 beta 6 | open app pages (again) | 10 | 2 | 16 | 101 | 101 |
| 2.5.0 beta 6 | close again | 4 | 2 | 16 | 16 | 16 |
| 2.5.0 beta 6 | hold to arrange, back | 8 | 3 | 16 | 133 | 133 |
| this commit | swipe home pages | 1 | 0 | 12 | 12 | 12 |
| this commit | open app pages (first, sampled) | 5 | 5 | 150 | 300 | 300 |
| this commit | scroll app pages | 117 | 14 | 16 | 31 | 73 |
| this commit | close app pages | 0 | 0 | 4950 | 4950 | 4950 |
| this commit | open app pages (again) | 1 | 1 | 16 | 16 | 16 |
| this commit | close again | 0 | 0 | 4950 | 4950 | 4950 |
| this commit | hold to arrange, back | 8 | 4 | 20 | 150 | 150 |

**2.5.0 beta 6**: 4793 KiB
```
    4628 KiB packed     4628 KiB raw  classes.dex
      22 KiB packed       22 KiB raw  resources.arsc
      10 KiB packed       10 KiB raw  lib/x86_64/libandroidx.graphics.path.so
      10 KiB packed       10 KiB raw  lib/arm64-v8a/libdatastore_shared_counter.so
       9 KiB packed        9 KiB raw  lib/x86/libandroidx.graphics.path.so
       9 KiB packed        9 KiB raw  lib/arm64-v8a/libandroidx.graphics.path.so
       7 KiB packed        7 KiB raw  lib/x86_64/libdatastore_shared_counter.so
       7 KiB packed        7 KiB raw  lib/armeabi-v7a/libandroidx.graphics.path.so
       6 KiB packed        6 KiB raw  lib/x86/libdatastore_shared_counter.so
       5 KiB packed        5 KiB raw  lib/armeabi-v7a/libdatastore_shared_counter.so
```

**this commit**: 2505 KiB
```
    2338 KiB packed     4634 KiB raw  classes.dex
      22 KiB packed       22 KiB raw  resources.arsc
      10 KiB packed       10 KiB raw  lib/x86_64/libandroidx.graphics.path.so
      10 KiB packed       10 KiB raw  lib/arm64-v8a/libdatastore_shared_counter.so
       9 KiB packed        9 KiB raw  lib/x86/libandroidx.graphics.path.so
       9 KiB packed        9 KiB raw  lib/arm64-v8a/libandroidx.graphics.path.so
       7 KiB packed        7 KiB raw  lib/x86_64/libdatastore_shared_counter.so
       7 KiB packed        7 KiB raw  lib/armeabi-v7a/libandroidx.graphics.path.so
       6 KiB packed        6 KiB raw  lib/x86/libdatastore_shared_counter.so
       5 KiB packed        5 KiB raw  lib/armeabi-v7a/libdatastore_shared_counter.so
```
