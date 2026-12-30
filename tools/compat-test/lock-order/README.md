# lock-order

A timer task of a plugin works on entities of six regions while handlers of the same plugin (`EntityMoveEvent`) run in those regions. On Paper the two never overlap; `overlap` has to stay 0.

Freeze the server process for 60 of every 100 ms (`kill -STOP` / `kill -CONT`) to get what a CPU quota does to it.

| | normal | frozen |
|---|---|---|
| r42 | 2 of 73,555 | 40 of 45,644 |
| r43 | 0 of 87,263 and 0 of 87,081 | 0 of 47,081 and 0 of 45,324 |
