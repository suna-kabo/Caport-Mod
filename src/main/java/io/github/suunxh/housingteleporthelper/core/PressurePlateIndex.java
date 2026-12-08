package io.github.suunxh.housingteleporthelper.core;

import java.util.*;

/** Bounded, client-local section cache. Publish immutable lists only after a full section scan. */
public final class PressurePlateIndex {
    public static final class Position {
        public final int x, y, z;
        public Position(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }
    }
    private static final class Section {
        int cursor; boolean dirty = true;
        List<Position> building = new ArrayList<Position>(), plates = Collections.emptyList();
    }
    private final Map<Long, Section> sections = new HashMap<Long, Section>();
    private final Deque<Long> pending = new ArrayDeque<Long>();
    private int anchorX = Integer.MIN_VALUE, anchorY, anchorZ, reach;

    private static long pack(int x, int y, int z) { return ((x & 0x3FFFFFFL) << 38) | ((z & 0x3FFFFFFL) << 12) | (y & 0xFFFL); }
    private static int sx(long k) { return (int) (k >> 38); }
    private static int sy(long k) { return (int) ((k << 52) >> 52); }
    private static int sz(long k) { return (int) ((k << 26) >> 38); }

    public void clear() { sections.clear(); pending.clear(); anchorX = Integer.MIN_VALUE; }

    public void prepare(WorldView world, Vec3d origin, double radius) {
        int cx = Vec3d.floor(origin.x) >> 4, cy = Vec3d.floor(origin.y) >> 4, cz = Vec3d.floor(origin.z) >> 4;
        int r = (int) Math.ceil(radius / 16);
        if (cx == anchorX && cy == anchorY && cz == anchorZ && r == reach) return;
        anchorX = cx; anchorY = cy; anchorZ = cz; reach = r;
        Set<Long> wanted = new HashSet<Long>();
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++)
            for (int y = Math.max(world.minY() >> 4, cy - r); y <= Math.min((world.maxY() - 1) >> 4, cy + r); y++) {
                long key = pack(x, y, z); wanted.add(key);
                if (!sections.containsKey(key)) sections.put(key, new Section());
            }
        sections.keySet().retainAll(wanted);
        pending.clear();
        for (Map.Entry<Long, Section> e : sections.entrySet()) if (e.getValue().dirty) pending.add(e.getKey());
    }

    public void invalidate(int x, int y, int z) {
        long key = pack(x >> 4, y >> 4, z >> 4);
        Section s = sections.get(key);
        if (s == null) return;
        if (!s.dirty) pending.add(key);
        s.dirty = true; s.cursor = 0; s.building = new ArrayList<Position>();
    }

    public void invalidateChunk(int cx, int cz) {
        for (long key : new ArrayList<Long>(sections.keySet()))
            if (sx(key) == cx && sz(key) == cz) invalidate(cx << 4, sy(key) << 4, cz << 4);
    }

    public void advance(WorldView world, int budget, long nanos) {
        long start = System.nanoTime();
        for (int work = 0; !pending.isEmpty() && work < budget; work++) {
            if ((work & 31) == 0 && System.nanoTime() - start >= nanos) return;
            long key = pending.peek(); Section s = sections.get(key);
            int bx = sx(key) << 4, by = sy(key) << 4, bz = sz(key) << 4;
            if (s.cursor == 0 && (!world.isLoaded(bx, Math.max(world.minY(), by), bz)
                    || world.isSectionEmpty(bx, Math.max(world.minY(), by), bz))) s.cursor = 4096;
            if (s.cursor < 4096) {
                int i = s.cursor++, x = bx + (i & 15), y = by + (i >> 8), z = bz + ((i >> 4) & 15);
                if (y >= world.minY() && y < world.maxY() && world.isPressurePlate(x, y, z)) s.building.add(new Position(x, y, z));
            }
            if (s.cursor == 4096) { s.plates = Collections.unmodifiableList(s.building); s.dirty = false; pending.remove(); }
        }
    }

    public boolean isReady() { return anchorX != Integer.MIN_VALUE && pending.isEmpty(); }
    public PlateSearch search(WorldView w, DestinationValidator v, Vec3d o, double yaw, double r, double c) { return search(w, v, o, yaw, r, c, null, null); }

    public PlateSearch search(WorldView world, DestinationValidator validator, Vec3d origin, double yaw,
                              double radius, double cone, Vec3d eye, Vec3d look) {
        prepare(world, origin, radius);
        if (!isReady()) return new PressurePlateSearchService(world, validator, origin, yaw, radius, cone, eye, look);
        List<List<Position>> snapshot = new ArrayList<List<Position>>();
        for (Section s : sections.values()) if (!s.plates.isEmpty()) snapshot.add(s.plates);
        return new CachedPressurePlateSearch(world, validator, origin, yaw, radius, cone, snapshot, eye, look);
    }
}
