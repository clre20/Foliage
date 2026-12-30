# lock-chain
四個插件：C 在一次呼叫裡生成 800 個實體，A、B 監聽生成事件，D 的定時任務同時需要 A、B、C。看 C 一次要多久（`CHAIN avg/worst`）；`overlap` 必須是 0（同一個插件的程式不會同時跑兩份）。原版 Paper 也能跑。
