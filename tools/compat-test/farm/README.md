# 機器產量測試

比較 Paper 與 Foliage 上機器的產量。每個掛機點蓋：鐵巨人農場、6 格村民繁殖、12 個漏斗的傳輸線、8 個熔爐、漏斗時鐘、40 格小麥、殭屍生怪磚；裝了 Slimefun 時再加一條短物流線，以及一條從掛機點 1 橫跨未載入區塊接到掛機點 2 的長物流線。

- `-Dfarm.spots=` 掛機點數（1＝單人，4＝大型基地旁多人掛機），`-Dfarm.seconds=` 計時秒數；其餘參數見 `Farm.java` 開頭。
- `node afk.js <連接埠> <人數> <秒數>` 讓假玩家站著不動。
- 結束時印出 `FARM RESULT`。漏斗、熔爐、時鐘、物流應與 Paper 相同；鐵巨人、生怪磚、小麥是隨機的，比較同一數量級。
- 量真實基地：`truth` 插件（在 `bedrock/truth`）的後台指令 `truth <世界> <x> <y> <z> <秒數>`，每 5 秒比對附近所有容器與 Slimefun 機器的內容，結束時印出 `BASE … working= slotChanges= itemsMoved=`；`afk-remote.js` 是站著不動的假玩家（讀 `bots.json` 的 `host`、`port`、`count`）。
