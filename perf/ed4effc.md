| Build | Cold start, ms (median of 5) | CPU in first 6 s, ticks | Frames | Janky | p50 ms | p90 ms | p99 ms | Memory PSS, KB |
|---|---|---|---|---|---|---|---|---|
| 2.5.0 beta 6 | 402 ( 408 399 486 399 402 ) | 51 | 132 | 12 (9.09%) | 16 | 16 | 16 | 41679 |
| this commit | 401 ( 407 403 401 401 393 ) | 52 | 129 | 13 (10.08%) | 16 | 20 | 32 | 43043 |

| Build | Gesture | Frames | Janky | p50 ms | p90 ms | p99 ms |
|---|---|---|---|---|---|---|
| 2.5.0 beta 6 | swipe home pages | 0 | 0 | 4950 | 4950 | 4950 |
| 2.5.0 beta 6 | open app pages (first) | 4 | 4 | 200 | 400 | 400 |
| 2.5.0 beta 6 | scroll app pages | 112 | 19 | 17 | 69 | 300 |
| 2.5.0 beta 6 | close app pages | 1 | 0 | 6 | 6 | 6 |
| 2.5.0 beta 6 | open app pages (again) | 13 | 1 | 16 | 16 | 16 |
| 2.5.0 beta 6 | close again | 4 | 2 | 16 | 16 | 16 |
| 2.5.0 beta 6 | hold to arrange, back | 8 | 5 | 32 | 200 | 200 |
| this commit | swipe home pages | 0 | 0 | 4950 | 4950 | 4950 |
| this commit | open app pages (first) | 4 | 4 | 200 | 300 | 300 |
| this commit | scroll app pages | 115 | 13 | 16 | 28 | 250 |
| this commit | close app pages | 1 | 0 | 5 | 5 | 5 |
| this commit | open app pages (again) | 8 | 2 | 34 | 125 | 125 |
| this commit | close again | 4 | 2 | 16 | 16 | 16 |
| this commit | hold to arrange, back | 8 | 4 | 32 | 200 | 200 |
