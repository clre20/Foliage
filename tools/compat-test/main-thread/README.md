# main-thread
兩個一起放進 `plugins` 的測試插件（世界類型 flat），約 20 秒後在主控台列出結果。

- `C37A`：記住主執行緒再與 `Thread.currentThread()` 比較的插件（`==`、`!=`、`equals`），以及同步等待自己排的工作。
- `C37A`＋`C37B`：一個區域拿著 Java 鎖等另一個區域，另一個區域停下全部區域後等同一把 Java 鎖。r36 會一直卡住。
