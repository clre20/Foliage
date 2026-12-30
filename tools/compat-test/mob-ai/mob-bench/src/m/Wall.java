package m;
import io.papermc.paper.threadedregions.commands.FoliageMetrics;
/** Foliage only: a class of its own, so that Paper never looks for the type. */
final class Wall { static double get() { double max = 0; for (FoliageMetrics.RegionEntry e : FoliageMetrics.compute().regions()) if (e.report() != null) max = Math.max(max, e.report().timePerTickData().segmentAll().average() / 1e6); return max; } }
