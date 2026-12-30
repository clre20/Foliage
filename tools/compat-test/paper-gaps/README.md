# Paper has it, Foliage has not

`PaperDiff` compares two unpacked server jars (`versions/26.3/*.jar`) with ASM and lists

- `ABS`: abstract methods Folia added to interfaces a plugin can implement. A plugin class without them throws
  `AbstractMethodError` in the middle of server code. SuperiorSkyblock2's crop ticker did that on a region merge and
  took the whole server down (r35).
- `FIELD`, `METHOD`, `CLASS MISSING`: internals plugins compiled against Paper can use, which Folia removed or changed.

```
java -cp asm.jar:. PaperDiff paper-26.3.jar foliage-26.3.jar all
```

`PaperGapsTest` is a plugin that uses what r36 brought back: custom block entity tickers through a merge and a split of
regions, `Level.blockEntityTickers`, `MinecraftServer.currentTick`, `EntityReference.of`, `SaplingBlock.treeType`, and block
reads from async threads. Compile it against the Paper server jar. All checks pass on Paper too.
