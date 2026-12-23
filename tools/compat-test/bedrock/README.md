# 基岩版測試玩家

用 [bedrock-protocol](https://github.com/PrismarineJS/bedrock-protocol) 連進 Geyser 的假玩家，會走動、下指令、關閉表單與介面、死亡重生、換世界。只用在自己的測試伺服器。

```bash
npm install --ignore-scripts
node bed.js config.json   # 第一次會補上每個玩家各自的 XUID 後結束，再執行一次即可
```

`config.json`：`host`、`port`、`count`、`minutes`、`joinDelayMs`、`scenario`（`./pressure.js`）、`commands`（要輪流下的指令）。

Geyser 設定：`transport: both`、`webrtc-port` 用另一個連接埠、`validate-bedrock-login: false`（測完改回 `true`）；伺服器開白名單。
