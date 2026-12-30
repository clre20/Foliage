package s;
import io.papermc.paper.threadedregions.ThreadedRegionizer; import java.util.*; import java.util.logging.Logger;
/** Random walk of "players" over a regioniser of its own: loads, unloads, ticks, splits; every rule is checked after every step. */
class Fuzz {
    static final class D implements ThreadedRegionizer.ThreadedRegionData<D, S> { public void split(ThreadedRegionizer<D, S> r, it.unimi.dsi.fastutil.longs.Long2ReferenceOpenHashMap<ThreadedRegionizer.ThreadedRegion<D, S>> into, it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet<ThreadedRegionizer.ThreadedRegion<D, S>> set) { } public void mergeInto(ThreadedRegionizer.ThreadedRegion<D, S> into) { } }
    static final class S implements ThreadedRegionizer.ThreadedRegionSectionData { }
    static class CB implements ThreadedRegionizer.RegionCallbacks<D, S> {
        final Set<ThreadedRegionizer.ThreadedRegion<D, S>> alive = new HashSet<>(), active = new HashSet<>(); String bad;
        public S createNewSectionData(int x, int z, int s) { return new S(); } public D createNewData(ThreadedRegionizer.ThreadedRegion<D, S> r) { return new D(); }
        public void onRegionCreate(ThreadedRegionizer.ThreadedRegion<D, S> r) { if (!alive.add(r)) bad = "created twice"; } public void onRegionDestroy(ThreadedRegionizer.ThreadedRegion<D, S> r) { if (!alive.remove(r)) bad = "destroyed twice"; if (active.contains(r)) bad = "destroyed active"; }
        public void onRegionActive(ThreadedRegionizer.ThreadedRegion<D, S> r) { if (!active.add(r)) bad = "active twice"; } public void onRegionInactive(ThreadedRegionizer.ThreadedRegion<D, S> r) { if (!active.remove(r)) bad = "inactive twice"; }
        public void preMerge(ThreadedRegionizer.ThreadedRegion<D, S> a, ThreadedRegionizer.ThreadedRegion<D, S> b) { } public void preSplit(ThreadedRegionizer.ThreadedRegion<D, S> a, List<ThreadedRegionizer.ThreadedRegion<D, S>> b) { }
    }
    static void run(Logger log, long seed, int steps, int shift, int create) {
        Random rnd = new Random(seed); CB cb = new CB(); var rz = new ThreadedRegionizer<D, S>(io.github.clre20.foliage.compat.LightCone.recalcSections(shift), 1.0 / 6.0, create, 1, shift, null, cb);
        int players = 2 + rnd.nextInt(5); int[] px = new int[players], pz = new int[players]; boolean[] on = new boolean[players]; int area = 30 + rnd.nextInt(60), core = 2 + rnd.nextInt(4), shell = core + 3 + rnd.nextInt(8);
        Map<Long, Integer> have = new HashMap<>(); List<ThreadedRegionizer.ThreadedRegion<D, S>> ticking = new ArrayList<>(); int maxRegions = 0; Map<Long, Integer> reach = new HashMap<>();
        for (int st = 0; st < steps; st++) {
            int op = rnd.nextInt(10); String what = "op" + op;
            if (op < 6) { int p = rnd.nextInt(players); if (!on[p]) { on[p] = true; px[p] = rnd.nextInt(area); pz[p] = rnd.nextInt(area); } else if (rnd.nextInt(25) == 0) on[p] = false; else if (rnd.nextInt(30) == 0) { px[p] = rnd.nextInt(area); pz[p] = rnd.nextInt(area); } else { px[p] += rnd.nextInt(3) - 1; pz[p] += rnd.nextInt(3) - 1; }
                Map<Long, Integer> want = new HashMap<>(); for (int i = 0; i < players; i++) if (on[i]) for (int x = -shell; x <= shell; x++) for (int z = -shell; z <= shell; z++) want.merge((((long) (pz[i] + z)) << 32) | ((px[i] + x) & 0xFFFFFFFFL), Math.max(Math.abs(x), Math.abs(z)) <= core ? 2 : 1, Math::max);
                List<Long> keys = new ArrayList<>(want.keySet()); for (Long k : have.keySet()) if (!want.containsKey(k)) keys.add(k); Collections.shuffle(keys, rnd);
                for (long k : keys) { int x = (int) k, z = (int) (k >> 32), o = have.getOrDefault(k, 0), n = want.getOrDefault(k, 0); if (o == n) continue; if (rnd.nextInt(8) == 0) continue; /* left for a later step */
                    if (o == 0) rz.addChunk(x, z); if (o < 2 && n == 2) rz.addCoreChunk(x, z); if (o == 2 && n < 2) rz.removeCoreChunk(x, z); if (n == 0) { rz.removeChunk(x, z); have.remove(k); } else have.put(k, n); } }
            else if (op < 8) { for (var r : new ArrayList<>(cb.active)) if (!ticking.contains(r) && rnd.nextBoolean() && r.tryMarkTicking(() -> false)) ticking.add(r); }
            else if (op == 9 && rnd.nextInt(2) == 0) { what = "use inactive"; for (var r : new ArrayList<>(cb.alive)) if (!ticking.contains(r) && !cb.active.contains(r) && rnd.nextBoolean() && r.foliage$tryMarkInactive()) { ticking.add(r); used++; } }
            else if (op == 8 && !ticking.isEmpty()) { Collections.shuffle(ticking, rnd); int n = 1 + rnd.nextInt(ticking.size()); for (int i = 0; i < n; i++) { var r = ticking.remove(ticking.size() - 1); if (rnd.nextBoolean()) rz.checkSplit(r); r.markNotTicking(); } }
            else if (op == 9 && !have.isEmpty() && rnd.nextInt(3) == 0) { int s1 = px[0] >> shift, s2 = pz[0] >> shift; rz.setSectionReach(s1, s2, 1 + rnd.nextInt(3)); reach.put((((long) s2) << 32) | (s1 & 0xFFFFFFFFL), 1); }
            else if (op == 9) { for (long k : reach.keySet()) rz.setSectionReach((int) k, (int) (k >> 32), 0); reach.clear(); }
            String bad = cb.bad != null ? cb.bad : rz.validate(); if (bad != null) { log.severe("FUZZ seed=" + seed + " step=" + st + " " + what + ": " + bad); return; }
            maxRegions = Math.max(maxRegions, cb.alive.size());
        }
        for (long k : reach.keySet()) rz.setSectionReach((int) k, (int) (k >> 32), 0);
        for (var r : ticking) r.markNotTicking(); ticking.clear();
        for (int i = 0; i < 6; i++) for (var r : new ArrayList<>(cb.active)) if (cb.active.contains(r) && r.tryMarkTicking(() -> false)) { rz.checkSplit(r); r.markNotTicking(); }
        // expected number of regions: groups of core sections whose gaps touch, plus nothing else when every shell touches a core group
        Set<Long> solid = new HashSet<>(); for (var e : have.entrySet()) if (e.getValue() == 2) { int x = ((int) (long) e.getKey()) >> shift, z = ((int) (e.getKey() >> 32)) >> shift; for (int a = -create; a <= create; a++) for (int b = -create; b <= create; b++) solid.add((((long) (z + b)) << 32) | ((x + a) & 0xFFFFFFFFL)); }
        int groups = 0; Set<Long> left = new HashSet<>(solid); int mr = Math.max(1, create); while (!left.isEmpty()) { groups++; ArrayDeque<Long> q = new ArrayDeque<>(); long f = left.iterator().next(); left.remove(f); q.add(f); while (!q.isEmpty()) { long k = q.poll(); int x = (int) k, z = (int) (k >> 32); for (int a = -mr; a <= mr; a++) for (int b = -mr; b <= mr; b++) { long n = (((long) (z + b)) << 32) | ((x + a) & 0xFFFFFFFFL); if (left.remove(n)) q.add(n); } } }
        // shells that touch no core group, not even through other shells, stay regions of their own
        Set<Long> shells = new HashSet<>(); for (long k : have.keySet()) { long q = (((long) (((int) (k >> 32)) >> shift)) << 32) | ((((int) k) >> shift) & 0xFFFFFFFFL); if (!solid.contains(q)) shells.add(q); }
        ArrayDeque<Long> todo = new ArrayDeque<>(solid); while (true) { while (!todo.isEmpty()) { long k = todo.poll(); int x = (int) k, z = (int) (k >> 32); for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) { long n = (((long) (z + b)) << 32) | ((x + a) & 0xFFFFFFFFL); if (shells.remove(n)) todo.add(n); } } if (shells.isEmpty()) break; groups++; long f = shells.iterator().next(); shells.remove(f); todo.add(f); }
        String bad = cb.bad != null ? cb.bad : rz.validate(); if (bad != null) log.severe("FUZZ seed=" + seed + " end: " + bad); else if (cb.alive.size() != groups && !have.isEmpty()) { int sh = 0; log.warning("FUZZ seed=" + seed + " end: regions " + cb.alive.size() + " groups " + groups); }
        max = Math.max(max, maxRegions); done++;
    }
    static int max, done, used;
}
