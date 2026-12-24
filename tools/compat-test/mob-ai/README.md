# 生物 AI 測試

- `path-check`：同一隻生物、同一目標，用核心的尋路和原版尋路各算一次，逐節點比對（座標、路面類型、代價）。
  `oldpf` 套件是原版類別，不放進倉庫：把未修改的 `net/minecraft/world/level/pathfinder/*.java`（`PathType`、`PathTypeCache` 除外）與 `PathNavigationRegion.java` 複製到 `src/oldpf/`，套件名改成 `oldpf`，`PathfindingContext` 拿掉 `PathTypeCache`。
  通過條件：`PC RESULT ... different=0`。`-Dpc.seed=`、`-Dpc.n=` 可換地形與次數。
- `mob-bench`：沒有玩家、固定種子，大量生物的 CPU 時間（每 tick 毫秒）。`-Dmb.scene=mix|war|farm|hall|brain`，結果在 `MB RESULT`，取樣存成 `mb.jfr`。Paper 與 Foliage 都能跑；`spigot.yml` 的 `entity-activation-range` 要全部設 0。同一台機器請交替跑幾次再比較。
