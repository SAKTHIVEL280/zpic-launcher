| Build | Cold start, ms (median of 5) | CPU in first 6 s, ticks | Frames | Janky | p50 ms | p90 ms | p99 ms | Memory PSS, KB |
|---|---|---|---|---|---|---|---|---|
| 2.5.0 beta 6 | 383 ( 383 379 360 384 529 ) | 40 | 138 | 13 (9.42%) | 16 | 16 | 34 | 61959 |
| this commit | 382 ( 370 375 393 383 382 ) | 40 | 138 | 9 (6.52%) | 16 | 16 | 17 | 63215 |

| Build | Gesture | Frames | Janky | p50 ms | p90 ms | p99 ms |
|---|---|---|---|---|---|---|
| 2.5.0 beta 6 | swipe home pages | 0 | 0 | 4950 | 4950 | 4950 |
| 2.5.0 beta 6 | open app pages (first) | 5 | 5 | 150 | 350 | 350 |
| 2.5.0 beta 6 | scroll app pages | 114 | 15 | 16 | 30 | 101 |
| 2.5.0 beta 6 | close app pages | 0 | 0 | 4950 | 4950 | 4950 |
| 2.5.0 beta 6 | open app pages (again) | 1 | 0 | 6 | 6 | 6 |
| 2.5.0 beta 6 | close again | 0 | 0 | 4950 | 4950 | 4950 |
| 2.5.0 beta 6 | hold to arrange, back | 8 | 2 | 23 | 150 | 150 |
| this commit | swipe home pages | 1 | 1 | 14 | 14 | 14 |
| this commit | open app pages (first, sampled) | 4 | 4 | 200 | 250 | 250 |
| this commit | scroll app pages | 124 | 15 | 16 | 32 | 150 |
| this commit | close app pages | 1 | 1 | 17 | 17 | 17 |
| this commit | open app pages (again) | 13 | 1 | 16 | 16 | 16 |
| this commit | close again | 4 | 2 | 16 | 17 | 17 |
| this commit | hold to arrange, back | 8 | 4 | 16 | 129 | 129 |
