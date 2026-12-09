package com.boran.signbuilder.client.render;

import com.boran.signbuilder.block.entity.FloorPlanDesign;
import com.boran.signbuilder.block.entity.FloorPlanDesign.Feature;
import com.boran.signbuilder.block.entity.FloorPlanDesign.Kind;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

final class FloorPlanLayout {
    private static final int GRID = FloorPlanDesign.GRID;
    static final int CORRIDOR_RADIUS = 1;
    record Wall(int x, int y, boolean vertical) {}
    record Door(Wall wall, boolean towardNegative) {}
    record Surface(int from, int to, int row, int color, boolean corridor) {}
    record WallRun(int fixed, int from, int to, boolean vertical) {}

    private final int[] areas = new int[GRID * GRID];
    private final int[] colors;
    private final Map<Feature, Door> doors = new LinkedHashMap<>();
    private final Set<Wall> openings = new HashSet<>();
    private final List<Surface> surfaces = new ArrayList<>();
    private final List<WallRun> walls = new ArrayList<>();

    FloorPlanLayout(List<Feature> features) {
        colors = new int[features.size() + 1];
        for (int i = 0; i < features.size(); i++) {
            var f = features.get(i);
            if (f.kind() != Kind.CORRIDOR) continue;
            int area = -i - 1;
            colors[-area] = f.rgb();
            corridor(f, area);
        }
        for (int i = 0; i < features.size(); i++) {
            var f = features.get(i);
            if (f.kind() != Kind.ROOM) continue;
            int area = i + 1;
            colors[area] = f.rgb();
            fill(f.start().x(), f.start().y(), f.end().x(), f.end().y(), area);
        }
        closeGaps();
        for (Feature feature : features) {
            if (feature.kind() != Kind.DOOR) continue;
            Door door = findDoor(feature);
            if (door == null) continue;
            doors.put(feature, door);
            Wall wall = door.wall;
            for (int i = -1; i <= 1; i++) {
                Wall edge = new Wall(wall.x + (wall.vertical ? 0 : i), wall.y + (wall.vertical ? i : 0), wall.vertical);
                if (before(edge) == before(wall) && after(edge) == after(wall)) openings.add(edge);
            }
        }
        buildRuns();
    }

    private void buildRuns() {
        for (int row = 0; row < GRID; row++) {
            int column = 0;
            while (column < GRID) {
                int area = area(column, row);
                int end = column + 1;
                while (end < GRID && area(end, row) == area) end++;
                if (area != 0) surfaces.add(new Surface(column, end, row, colors[Math.abs(area)], area < 0));
                column = end;
            }
        }
        for (int i = 0; i <= GRID; i++) {
            buildWallRun(i, true);
            buildWallRun(i, false);
        }
    }

    private void buildWallRun(int fixed, boolean vertical) {
        int start = -1;
        for (int i = 0; i <= GRID; i++) {
            boolean wall = i < GRID && hasWall(new Wall(vertical ? fixed : i, vertical ? i : fixed, vertical));
            if (wall && start < 0) start = i;
            if (!wall && start >= 0) {
                walls.add(new WallRun(fixed, start, i, vertical));
                start = -1;
            }
        }
    }

    List<Surface> surfaces() { return surfaces; }

    List<WallRun> walls() { return walls; }

    int area(int x, int y) { return x < 0 || x >= GRID || y < 0 || y >= GRID ? 0 : areas[y * GRID + x]; }

    Door door(Feature feature) { return doors.get(feature); }

    boolean hasWall(Wall wall) { return betweenAreas(wall) && !openings.contains(wall); }

    private void corridor(Feature f, int area) {
        int r = CORRIDOR_RADIUS;
        int ax = f.start().x(), ay = f.start().y(), bx = f.end().x(), by = f.end().y();
        fill(Math.min(ax, bx) - r, ay - r, Math.max(ax, bx) + r, ay + r, area);
        fill(bx - r, Math.min(ay, by) - r, bx + r, Math.max(ay, by) + r, area);
    }

    private void fill(int x1, int y1, int x2, int y2, int area) {
        for (int y = Math.max(0, Math.min(y1, y2)); y <= Math.min(GRID - 1, Math.max(y1, y2)); y++) {
            for (int x = Math.max(0, Math.min(x1, x2)); x <= Math.min(GRID - 1, Math.max(x1, x2)); x++) {
                areas[y * GRID + x] = area;
            }
        }
    }

    private void closeGaps() {
        int[] joined = areas.clone();
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                if (area(x, y) != 0) continue;
                int left = area(x - 1, y), right = area(x + 1, y);
                int above = area(x, y - 1), below = area(x, y + 1);
                int bridge = facingAreas(left, right) ? Math.min(left, right)
                        : facingAreas(above, below) ? Math.min(above, below) : 0;
                joined[y * GRID + x] = bridge;
            }
        }
        System.arraycopy(joined, 0, areas, 0, areas.length);
    }

    private static boolean facingAreas(int a, int b) { return (a < 0 && b > 0) || (a > 0 && b < 0); }

    private int before(Wall wall) { return area(wall.x - (wall.vertical ? 1 : 0), wall.y - (wall.vertical ? 0 : 1)); }

    private int after(Wall wall) { return area(wall.x, wall.y); }

    private boolean betweenAreas(Wall wall) {
        int a = before(wall), b = after(wall);
        return a != b && (a >= 0 || b >= 0);
    }

    private Door findDoor(Feature feature) {
        int bestScore = Integer.MAX_VALUE;
        Door best = null;
        for (boolean vertical : new boolean[]{feature.vertical(), !feature.vertical()}) {
            for (int y = feature.start().y() - 2; y <= feature.start().y() + 3; y++) {
                for (int x = feature.start().x() - 2; x <= feature.start().x() + 3; x++) {
                    if (x < 0 || x > GRID || y < 0 || y > GRID) continue;
                    Wall wall = new Wall(x, y, vertical);
                    int a = before(wall), b = after(wall);
                    if (!betweenAreas(wall) || (a <= 0 && b <= 0)) continue;
                    int perpendicular = vertical ? x - feature.start().x() : y - feature.start().y();
                    int tangent = vertical ? y - feature.start().y() : x - feature.start().x();
                    int score = Math.abs(perpendicular * 2 - 1) + Math.abs(tangent) * 3
                            + (vertical == feature.vertical() ? 0 : 1) + (a == 0 || b == 0 ? 2 : 0);
                    if (score >= bestScore) continue;
                    bestScore = score;
                    best = new Door(wall, a > 0);
                }
            }
        }
        return best;
    }
}
