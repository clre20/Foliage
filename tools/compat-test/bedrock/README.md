# 基岩版測試玩家

用 [bedrock-protocol](https://github.com/PrismarineJS/bedrock-protocol) 連進 Geyser 的假玩家，會走動、下指令、關閉表單與介面、死亡重生、換世界。只用在自己的測試伺服器。

```bash
npm install --ignore-scripts
node bed.js config.json   # 第一次會補上每個玩家各自的 XUID 後結束，再執行一次即可
```

`config.json`：`host`、`port`、`count`、`minutes`、`joinDelayMs`、`scenario`（`./pressure.js`）、`commands`（要輪流下的指令）。

Geyser 設定：`transport: both`、`webrtc-port` 用另一個連接埠、`validate-bedrock-login: false`（測完改回 `true`）；伺服器開白名單。

## 看基岩版玩家收到的畫面

沒有真的遊戲畫面，而是把用戶端收到的介面、表單、記分板、Boss 條、標題、聊天記下來畫成圖，再與伺服器端的真實狀態比對。

1. `truth/` 是 Paper 插件，`/truth` 把玩家目前開著的介面與記分板寫進後台（只裝在測試服）。
2. `config.json` 的 `scenario` 設為 `./view.js`，`commands` 填要看的指令，`shots` 填輸出資料夾，`truth` 設為 `true`。
3. `python3 draw.py <shots> <圖片資料夾>` 畫成 PNG；`python3 compare.py <shots> <伺服器 log>` 逐項比對。
