# paused-mobs
`threaded-regions.parallel-pathfinding: true` 時的壓力測試：260 隻一直尋路的生物，插件在事件裡隨機把牠們殺掉、移除、傳送（同區、跨區、跨世界）、騎乘、改方塊、叫牠們尋路（包含正在等尋路結果的那隻）。

每 200 tick 印一行 `PT tick`。通過條件：沒有例外；`BAD` 和關閉功能時差不多（ticksLived 不是每 tick 加 1，騎乘換順序時 Paper 也會發生，約每 1000 tick 200 次）。`-Dpt.noblocks=true` 不改方塊。
