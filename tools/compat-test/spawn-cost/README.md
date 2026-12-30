# spawn-cost

Puts mobs with a natural spawn reason into soul sand valley, warped forest and plains and compares the charges that `NaturalSpawner.createState` collects with looking up the biome of every single mob. `equal` has to be true, and `want` is 20 in every world on Paper and on Foliage.

The setup calls `setChunkForceLoaded` and then `setBiome` in the same tick; up to r42 three of the four chunks were not loaded yet and `want` was 12.
