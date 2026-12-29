| Build | Cold start, ms (median of 5) | CPU in first 6 s, ticks | Frames | Janky | p50 ms | p90 ms | p99 ms | Memory PSS, KB |
|---|---|---|---|---|---|---|---|---|
| 2.5.0 beta 6 | 379 ( 379 356 405 382 370 ) | 36 | 133 | 10 (7.52%) | 16 | 16 | 46 | 61921 |
| this commit | 385 ( 385 382 376 425 398 ) | 38 | 132 | 10 (7.58%) | 16 | 22 | 57 | 63240 |

| Build | Gesture | Frames | Janky | p50 ms | p90 ms | p99 ms |
|---|---|---|---|---|---|---|
| 2.5.0 beta 6 | swipe home pages | 0 | 0 | 4950 | 4950 | 4950 |
| 2.5.0 beta 6 | open app pages (first) | 4 | 4 | 200 | 350 | 350 |
| 2.5.0 beta 6 | scroll app pages | 119 | 18 | 16 | 81 | 200 |
| 2.5.0 beta 6 | close app pages | 1 | 0 | 5 | 5 | 5 |
| 2.5.0 beta 6 | open app pages (again) | 9 | 2 | 23 | 101 | 101 |
| 2.5.0 beta 6 | close again | 4 | 2 | 16 | 16 | 16 |
| 2.5.0 beta 6 | hold to arrange, back | 8 | 3 | 16 | 150 | 150 |
| this commit | swipe home pages | 0 | 0 | 4950 | 4950 | 4950 |
| this commit | open app pages (first, sampled) | 4 | 3 | 300 | 400 | 400 |
| this commit | scroll app pages | 117 | 10 | 16 | 22 | 250 |
| this commit | close app pages | 1 | 1 | 16 | 16 | 16 |
| this commit | open app pages (again) | 12 | 4 | 22 | 65 | 65 |
| this commit | close again | 4 | 2 | 16 | 16 | 16 |
| this commit | hold to arrange, back | 8 | 4 | 16 | 150 | 150 |
