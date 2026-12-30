forceload add 9000 9000 9040 9040
setblock 9000 100 9000 stone
setblock 9030 100 9030 stone
execute if block 9030 100 9030 stone run say FL OK
execute unless block 9030 100 9030 stone run say FL BAD
summon cow 9030 101 9030 {Tags:[fl]}
execute if entity @e[tag=fl] run say COW OK
