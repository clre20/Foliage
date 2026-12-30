# Foliage

以 [Paper](https://github.com/PaperMC/Paper) 為基礎的 Minecraft 伺服器核心，目標是在**不修改任何 Paper 插件**的前提下，把主執行緒的工作分散到多核心。

> 基底是 Paper 26.3 build 278。所有 Paper 插件、設定檔與世界直接沿用，換上 jar 就能開服。

## 特點
| 功能 | 說明 |
|---|---|
| 平行區域 | 玩家分散在不同地方時，各區域同時在多條執行緒上運算；一處很卡不會拖慢其他地方 |
| 插件相容 | 插件不用支援 Folia：每個插件有自己的鎖，跨區操作自動處理，行為和 Paper 一致 |
| 光錐區域 | 依區域內最快的東西決定兩區要不要合併，玩家靠得更近也能分開運算 |
| CPU 分配 | 有 CPU 額度的容器會替遊戲運算留下額度，減少整個伺服器被暫停 |
| 生物 AI | 尋路最佳化、可調整的 AI 頻率，村民大廳可用多核心尋路 |
| 狀態指令 | `/foliage` 直接看區域數、體感 TPS、卡頓玩家比例 |

## 平行區域（階段 C，預設開啟）
設定在 `config/paper-global.yml`（改完要重開服）：
```yaml
threaded-regions:
  parallel:
    enabled: true            # 各區域同時運算；false 則所有區域在一條執行緒上依序執行，等同 Paper
    threads: -1              # 區域執行緒數：-1 自動（依可用 CPU，4 核用 4 條）
    bridge-wait-millis: 1000
```
- 同一個插件的程式不會同時跑兩份；需要整個伺服器的操作（例如 `/kill @e`）會先讓其他區域停下來，和 Paper 的先後順序一致。
- 效果要看玩家有多分散：全部擠在同一個區域時，和 Paper 差不多。
- `/foliage plugins` 顯示每個插件的分類與等待時間。

## 插件相容
插件呼叫到其他區域的實體、方塊、區塊、物品欄或世界座標時，會切換到該區域執行，效果與 Paper 相同：
- 所有 Paper 插件都能載入（不需要標示 folia-supported）。
- BukkitScheduler 同步排程、同步傳送、計分板、建立與卸載世界都可以使用。
- 這些包裝由 Foliage 在載入插件時改寫插件的位元組碼完成，插件本身不用修改。
- 直接使用伺服器內部方法的插件（例如 WorldEdit）也一樣：呼叫會在該方塊或實體所在的區域執行。
- 插件一律看到 Paper（`Bukkit.getName()` 也是 Paper，因為「Foliage」裡面有「folia」），不會切換到自己的「Folia 模式」而關掉功能；標示 folia-supported 的插件不加鎖，但同樣受跨區保護。測試用 `-Dfoliage.folia-visible-plugins=插件名稱,...` 可以讓指定的插件看到 Folia。
- 和 Paper 的逐項比對工具在 [tools/compat-test/api-compare](tools/compat-test/api-compare)（API 約 3,650 個方法、內部方法約 2,200 個）與 [two-objects](tools/compat-test/two-objects)（兩個物件在不同區域）。
- Folia 關掉的原版與 Paper 功能都已恢復：指令方塊、定位條、片尾、`/reload`、`/restart`、`/mspt`、`/save-all`、`/tick`、`/waypoint`、`/datapack`、對話 API、終界珍珠跟著玩家存取，以及傳送、傳送門、換世界、重生事件；原版指令會立即執行並回傳正確結果。
- 仍然沒有的：`/debug`、`/perf`（請改用 `/spark`）、`/test`（遊戲測試）、新世界的獎勵箱。

測試用 `-Dfoliage.serial-mode=false` 可以關閉相容層（之後只有標示 folia-supported 的插件能載入）。相容層的回歸測試插件在 [tools/compat-test](tools/compat-test)。

## 光錐區域（階段 B，預設開啟）
設定在 `config/paper-global.yml`（改完要重開服）：
```yaml
threaded-regions:
  light-cone:
    enabled: true            # false 則用 Folia 固定大小的區域
    gap-chunks: 2            # 每個區域在已載入範圍外保留幾個空區塊，兩區的留白會碰到就合併（Folia 固定為 8）
    section-exponent: 2      # 區段大小上限：2 = 4×4 區塊；gap-chunks 較小時會自動用更小的區段
    lookahead-ticks: 10      # 最快的實體往前推算幾 tick
    margin-blocks: 8         # 推算距離再加幾格
    decouple-after: 20       # 連續幾次更新都不需要那麼遠，才縮回去（避免反覆合併拆開）
    update-interval-ticks: 5
```
- 是否合併看的是「區域內最快的東西會不會碰到另一邊」：每個區段依裡面最快實體的「速度 × lookahead + margin」往外延伸，碰到另一個區域就先合併；最遠不超過模擬距離。實體慢下來後，連續 decouple-after 次更新都不需要時才縮回，區域再拆開。
- 不會動但看得很遠的東西（烽火台、潮湧核心、呼叫同伴的生物）搜尋到另一個區域時，兩區也會合併，10 秒沒有再搜尋才拆開。
- 只為了產生地形而存在、不會 tick 的外圍區塊不再把兩個區域連在一起（Folia 會），所以玩家距離近很多就能分成不同區域。
- 機器的運作範圍不受影響：會 tick 的區塊與 Paper 相同（由 `simulation-distance` 決定），需要跨過未載入區塊的插件（例如粘液科技的長距離物流）會照常運作。
- `gap-chunks: 8` 等於 Folia 原本的規則。
- `/foliage` 的「光錐區域」一行顯示留白、區段大小、正在延伸的區段數與最遠延伸距離、最快實體速度、累計延伸／縮回與實際合併／拆開次數。

## CPU 分配（階段 E，只有 Linux）
容器有 CPU 額度時（翼龍面板的 CPU 限制），所有執行緒合起來用完額度，整個伺服器會被暫停到下一個 0.1 秒週期，遊戲運算也一起停。Foliage 會限制背景工作（插件、Geyser 的執行緒）能同時用的 CPU 數，留下額度給 tick 執行緒。設定在 `config/paper-global.yml`（改完要重開服）：
```yaml
threaded-regions:
  cpu-placement:
    background-cpus: -1      # 背景工作最多用幾顆 CPU：-1 自動（額度減掉 tick 執行緒的用量，至少一半），0 不限制
    pin-tick-threads: false  # 每條 tick 執行緒固定在一顆 CPU（最閒的實體核心）；實測沒有可靠的差別，預設關閉
    avoid-cpus: ""           # 不要用的 CPU，例如 "4,14" 或 "0-3"；忙著處理網路卡中斷的 CPU 會自動避開
```
- 沒有 CPU 額度的主機不會限制。網路的執行緒用另外幾顆（額度的一半），不和插件搶。記憶體回收、編譯、區塊的執行緒不受限制，因為遊戲運算或玩家會等它們。背景工作本來就忙不過來時（例如剛開服）會暫時不限制。
- 選最閒的 CPU，每 5 秒重新量；不用安裝任何東西，系統不允許時什麼都不改。
- 限制之後，在背景執行緒裡呼叫 `Runtime.availableProcessors()` 會看到限制後的數量（啟動參數有 `-XX:ActiveProcessorCount` 時不變）。
- `/foliage` 的「CPU 分配」一行顯示背景工作與網路在哪幾顆 CPU、tick 執行緒排隊等 CPU 的比例、額度用光被暫停的比例。

## 區域內尋路平行（階段 F，實驗性，預設關閉）
同一個區域有很多生物要尋路時（村民大廳最明顯），把尋路交給另外幾條執行緒算。在 `config/paper-global.yml` 打開（改完要重開服）：
```yaml
threaded-regions:
  parallel-pathfinding: true
```
- 需要尋路的生物先暫停，區域繼續處理下一隻，算完在同一個 tick 內、同一條 tick 執行緒上接著做，所以生物不會慢一拍；交出去的只有「讀方塊、算路線」，其他都還在原本的執行緒。
- 協助執行緒最多 3 條，只在有核心空著時才用；呼叫來自插件，或那隻生物的尋路平常很快時，照原本當場算。
- 總 CPU 用量不會變少，是把一個很重的區域分給別的核心。
- `/foliage` 的「區域內尋路平行」一行顯示交出幾次、協助執行緒算了多久。
- 有 CPU 額度的容器：額度用到 85% 以上會自動暫停（這時多算一點只會讓整個伺服器更早被暫停），有剩再恢復。

## 卡頓時的生物尋路

生物找床、找工作站、近戰追人的冷卻時間算的是自己活了幾 tick。原版 Paper 卡頓時世界時間會跟著變慢；Foliage 的世界時間不會，所以用世界時間算的話，超過負荷的區域裡每隻生物每 tick 都會重新尋路，越算越卡。

## 下載與安裝
1. 到 [Releases](https://github.com/clre20/Foliage/releases) 下載 `Foliage-<Minecraft 版本>-<build>.jar`，例如 `Foliage-26.3-<build>.jar`。
2. 取代原本的 Paper jar，啟動參數不變（需要 Java 25）。
3. 所有 Paper 插件、設定檔與世界直接沿用。

## 指令
| 指令 | 說明 |
|---|---|
| `/version` | 顯示 Foliage 版本，並向 GitHub Releases 比對同一個 Minecraft 版本的最新 build（結果快取 10 分鐘） |
| `/foliage` | 狀態總覽：模式、可用 CPU（含容器額度）、執行緒數、伺服器 tick 時間、時空（區域）數與每個時空平均人數、體感 TPS（玩家所在區域依人數平均）、卡頓玩家比例（所在區域低於 15 TPS）、第 1／5／10／20 差的區域 TPS，以及光錐區域、CPU 分配、區域內尋路平行的狀態。權限 `foliage.command.status`（預設 OP） |
| `/foliage threads` | 目前所有執行緒依名稱分組統計（前 20 組） |
| `/foliage host` | 母機狀態：環境（容器或直接執行）、CPU 型號、CPU 額度、Java 堆積、伺服器實體記憶體與容器上限、母機可用記憶體、每顆 CPU 的忙碌率（量 1 秒） |
| `/foliage plugins [插件]` | 插件分析（階段 C）：開服後在背景讀每個插件的位元組碼（依 jar 的 SHA-256 快取），每個事件處理各自沿呼叫圖分類成「不需鎖／自己的插件鎖／自己＋被呼叫插件的鎖／全域鎖」並列出原因，插件整體再分成「可平行（已支援 Folia）」「可平行（各自加鎖）」「需排隊（全域鎖）」；平行模式會另外列出全域 tick 裡最花時間的插件定時任務；檔案在 `foliage/analysis/`。`threaded-regions.plugin-locks.enabled: true` 時，事件處理、排程任務、指令，以及伺服器從其他入口呼叫的插件程式碼（插件自訂的實體與 AI 目標、地圖繪製器、對話、點擊回呼、非同步結果的後續動作、地形裝飾）執行時會照分類加鎖（預設關閉；單執行緒模式下不會互搶，只用來量成本） |
| `/foliage ai [生物\|reset]` | 各種生物的 AI 花費（每秒毫秒數、隻數、尋路次數與成功率）；指定生物時列出目前設定與 AI 目標名稱；`reset` 重新計算 |
| `/tps` | 區域健康報告（Folia 原有），另加體感 TPS、卡頓玩家比例與最差區域 TPS。權限 `bukkit.command.tps` |

開服時也會非同步檢查一次；兩者都可用 `paper-global.yml` 的 `update-checker.enabled` 關閉。


### 卡死時完整存檔再關閉

任何一個 tick 超過 `spigot.yml` 的 `settings.timeout-time`（預設 60 秒）沒有結束時，伺服器會自動關閉並以結束碼 70 離開，讓面板（例如翼龍的 crash detection）或啟動腳本重新開服；`settings.restart-on-crash` 與 `restart-script` 和 Paper 相同。關閉前會完整存檔，不會回溯：

1. 等其他區域跑完手上的 tick（最多 10 秒），卡住的那個不再理會。
2. 先存一次所有世界（區塊、實體、世界資料）與玩家。
3. 逐一關閉插件，讓它們存自己的資料。每個插件各自計時（停在同一處 20 秒，或總共 120 秒），卡住的先跳過，不影響其他插件，最後再回頭等它。
4. 全部再存一次才結束。

紀錄最後會寫「卡死存檔完成」；有插件沒做完時會列出是哪一個。伺服器卡住超過 5 秒時，後台的 `stop` 也會直接走這個流程（結束碼 0），不會排在卡住的 tick 後面。整台機器或容器暫停的時間不算在內。不想自動關閉時加上 `-Ddisable.watchdog=true`。

### 內建啟動器（預設停用）

第一次開服會產生 `config/foliage-launcher.yml`。把 `enabled` 改成 `true` 後，核心會先用很小的 Java 啟動，再依設定開啟真正的伺服器，不必在面板寫一長串參數。面板的啟動指令請用：

```
java -Xmx32m -jar Foliage-26.3-<build>.jar
```

| 設定 | 預設 | 說明 |
|---|---|---|
| `enabled` | `false` | 是否啟用；停用時照面板的指令開服，其他設定都不生效 |
| `max-ram-percentage` | `auto` | Java 堆積佔容器記憶體的上限。`auto` 會留 3 GB 或 25% 給堆積以外的記憶體，避免超過容器上限被強制結束（結束碼 137） |
| `processors` | `auto` | 使用的核心數。`auto` 依容器的 CPU 額度計算（cgroup v1／v2） |
| `optimized-flags` | `true` | 是否加上內建的 G1GC 最佳化參數 |
| `jvm-args`、`server-args` | 空 | 自訂的 Java 參數與伺服器參數，一行一個；`jvm-args` 放在內建參數後面，相同時以自訂的為準 |
| `java-path`、`server-jar` | 空 | 改用別的 java、改開根目錄的另一個核心檔（換版不必改面板） |
| `join-uploaded-jar` | `false` | 開服前合併分塊上傳的核心（`scratch/up/part.*` 與 `join.txt`），雜湊不符就不使用 |
| `monitor`、`monitor-interval-seconds`、`monitor-cpus` | `true`、`60`、`true` | 定時把執行緒數、記憶體、母機每顆 CPU 的忙碌率與中斷次數寫到 `logs/host/host.log`，可在執行中修改 |
| `keep-logs` | `30` | `logs/host` 最多保留幾個壓縮過的舊紀錄 |

面板指令裡的 `-D` 參數與 jar 後面的參數會帶給伺服器；主控台輸入、關閉指令與結束碼都照常傳遞。每次開服也會記下 CPU 拓撲與實際啟動指令，關服時記下執行時間與結束碼。

### 生物 AI 設定

`config/paper-world-defaults.yml`（所有世界）或各世界的 `paper-world.yml` 裡的 `mob-ai`。預設值的行為與 Paper 完全相同，改完可用 `/paper reload` 套用。

| 設定 | 預設 | 說明 |
|---|---|---|
| `decision-interval` | `1` | 多久決定一次「接下來做什麼」：2 是原版的一半頻率。走路、轉頭、正在做的事不受影響 |
| `target-search-interval` | `default` | 敵對生物平均幾 tick 找一次攻擊目標（原版多為 10） |
| `villager-poi-search-interval` | `20` | 村民找床、工作站、集合點的間隔 |
| `distance-throttle.*` | 關閉 | 離玩家越遠越少決策：`start-distance` 內照常，之後每 `blocks-per-step` 格加 1，最多 `max-interval`；`full-rate-with-target` 讓有目標的生物不降頻 |
| `pathfinding.enabled` | `true` | 關閉後生物不會自己走路 |
| `pathfinding.node-multiplier` | `1.0` | 一次尋路最多看多少位置，越小越省，但複雜的路會提早放棄 |
| `pathfinding.recompute-interval` | `20` | 目標移動或方塊改變後，多久才能重算路徑 |
| `pathfinding.failures-before-cooldown`、`failure-cooldown` | `10`、`40` | 連續找不到路超過幾次，就休息幾 tick |
| `per-type` | 空 | 依生物種類覆蓋：`enabled`、`decision-interval`、`target-search-interval`、`distance-throttle`、`pathfinding`、`node-multiplier`、`recompute-interval` |
| `disabled-goals` | 空 | 拿掉某種生物的特定 AI 目標，名稱用 `/foliage ai <生物>` 查；對之後載入的生物有效 |

```yaml
mob-ai:
  distance-throttle:
    enabled: true
  per-type:
    zombie:
      decision-interval: 2
      node-multiplier: 0.5
    bat:
      enabled: false
  disabled-goals:
    zombie: [zombie_attack_turtle_egg]
```

## 相容性
- 對插件回報的品牌為 `clre20:foliage`，但 `ServerBuildInfo#isBrandCompatible(papermc:paper)` 仍回傳 `true`，檢查 Paper 的插件可正常運作。
- 支援的 Minecraft 版本：26.3。

## 分支與版本
| 分支 | 用途 | 推送後 |
|---|---|---|
| `main` | 最新開發 | 自動建置，jar 放在 Actions 的 Artifacts |
| `26.3` | Minecraft 26.3 穩定版 | 自動建置並發布 Release，標籤 `v26.3-<build>`，jar `Foliage-26.3-<build>.jar` |

build 號碼是 GitHub Actions 的執行次數，每次建置自動加一。正式服使用 `26.3` 分支的 Release。

## 建置環境
需要 **JDK 25** 與 **Git**（Gradle 會自動下載，不用另外安裝）。

**Windows**
1. 安裝 JDK 25：https://adoptium.net/temurin/releases/?version=25 （選 Windows x64 的 `.msi`，安裝時勾選「Set JAVA_HOME」）。
2. 安裝 Git：https://git-scm.com/download/win
3. 開新的命令提示字元確認：`java -version` 顯示 25、`git --version` 有版本號。

**Linux**
```bash
# Debian / Ubuntu（套件庫沒有 25 時改用 adoptium.net 的 tar.gz）
sudo apt install git openjdk-25-jdk
```

**建置**
```bash
git config --global user.name "你的名字"
git config --global user.email "你的信箱"
./gradlew applyAllPatches                     # Windows: gradlew.bat applyAllPatches
./gradlew :foliage-server:createPaperclipJar
# 產物：foliage-server/build/libs/foliage-paperclip-26.3.build.0-local.jar（本地建置的 build 號碼是 0）
```
第一次建置會下載 Minecraft 與相依套件，約需 10～20 分鐘、4 GB 以上記憶體。

**修改 Paper 原始碼**
1. 先執行 `applyAllPatches`，修改 `paper-server/` 裡的檔案。
2. 在 `paper-server/` 裡 `git commit`。
3. 回到專案根目錄執行 `./gradlew :foliage-server:rebuildPaperServerPatches`，補丁會寫進 `foliage-server/paper-patches/`。

## 授權
GPL-3.0，詳見 [LICENSE](LICENSE)。本專案包含 Paper 與 Folia 的建置設定。
