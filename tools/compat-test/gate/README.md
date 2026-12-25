# gate
區域一直忙不過來時，全域 tick 會不會被晾在一邊。八個區域每 tick 都花 70 ms，用四條 tick 執行緒跑，每 50 個全域 tick 印一次間隔。

正常：平均間隔和 Paper 差不多（2 核心的機器約 0.5 秒）。r40 用 `StampedLock` 時讀鎖會插隊，全域 tick 完全停住。
