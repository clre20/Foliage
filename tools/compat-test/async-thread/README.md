# async-thread
插件在 `runTaskAsynchronously` 裡常做的事：`getTPS`、`getChunkAt`、`BlockState.update`、`setBiome`、`refreshChunk`、`getHighestBlockYAt`、世界底部以下的方塊，並確認結果真的寫進世界。

正常：`ASYNC 對 11 錯 0`。Paper 是 9 對 2 錯（背景執行緒更新告示牌，Paper 不會寫入文字）。
