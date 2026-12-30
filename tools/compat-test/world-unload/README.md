# world-unload
反覆建立、卸載、再建立同一個世界（單數輪存檔、雙數輪不存檔，每三輪有一輪從別的區域卸載），檢查：卸載後生物不再 tick、不再被自動存檔、方塊有沒有存對、伺服器沒有停。`bukkit.yml` 的 `ticks-per.autosave` 請設 40。結果看 log 的 `UNLOAD DONE`，`bad=0` 為通過；原版 Paper 也能跑，可用來對照。
