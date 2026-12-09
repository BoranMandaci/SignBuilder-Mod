package com.boran.signbuilder.client.render;

import com.boran.signbuilder.block.entity.FloorPlanDesign.Feature;
import com.boran.signbuilder.block.entity.FloorPlanDesign.Kind;
import com.boran.signbuilder.block.entity.FloorPlanDesign.Point;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

final class FloorPlanRouteLanes {
    record Stroke(int x1, int y1, int x2, int y2, int color) {}
    private record Edge(int x, int y, boolean vertical) {
        Point start() { return new Point(x, y); }
        Point end() { return new Point(x + (vertical ? 0 : 1), y + (vertical ? 1 : 0)); }

        int rayFrom(Point point) {
            return (vertical ? y < point.y() : x < point.x()) ? -1 : 1;
        }
    }
    private record Node(int x, int y, int color) {}
    private record Lane(Edge edge, int color, int offset) {}
    private record Run(int fixed, int color, boolean vertical) {}
    private record Interval(int start, int end) {}

    private static final class Junction {
        int x, y, vertical, horizontal;

        void add(boolean isVertical, int offset) {
            if (isVertical) {
                x += offset;
                vertical++;
            } else {
                y += offset;
                horizontal++;
            }
        }

        int dx() { return vertical == 0 ? 0 : Math.round(x / (float) vertical); }
        int dy() { return horizontal == 0 ? 0 : Math.round(y / (float) horizontal); }
    }

    private FloorPlanRouteLanes() {}

    static List<Stroke> build(List<Feature> features, int cell) {
        var edges = new LinkedHashMap<Edge, TreeSet<Integer>>();
        for (Feature feature : features) {
            if (feature.kind() != Kind.ROUTE) continue;
            Point a = feature.start(), b = feature.end();
            for (int x = Math.min(a.x(), b.x()); x < Math.max(a.x(), b.x()); x++) {
                add(edges, new Edge(x, a.y(), false), feature.rgb());
            }
            for (int y = Math.min(a.y(), b.y()); y < Math.max(a.y(), b.y()); y++) {
                add(edges, new Edge(b.x(), y, true), feature.rgb());
            }
        }
        var orders = laneOrders(edges);
        var lanes = new ArrayList<Lane>();
        var junctions = new LinkedHashMap<Node, Junction>();
        edges.forEach((edge, colors) -> {
            int order = orders.get(edge);
            int offset = (1 - colors.size()) * order;
            for (int color : colors) {
                lanes.add(new Lane(edge, color, offset));
                node(junctions, edge.x, edge.y, color).add(edge.vertical, offset);
                node(junctions, edge.x + (edge.vertical ? 0 : 1), edge.y + (edge.vertical ? 1 : 0), color)
                        .add(edge.vertical, offset);
                offset += 2 * order;
            }
        });
        var strokes = new ArrayList<Stroke>();
        for (Lane lane : lanes) {
            Edge edge = lane.edge;
            int endX = edge.x + (edge.vertical ? 0 : 1), endY = edge.y + (edge.vertical ? 1 : 0);
            Junction a = junctions.get(new Node(edge.x, edge.y, lane.color));
            Junction b = junctions.get(new Node(endX, endY, lane.color));
            int x1 = edge.x * cell + cell / 2, y1 = edge.y * cell + cell / 2;
            int x2 = endX * cell + cell / 2, y2 = endY * cell + cell / 2;
            if (edge.vertical) {
                int x = x1 + lane.offset;
                stroke(strokes, x, y1 + a.dy(), x, y2 + b.dy(), lane.color);
                stroke(strokes, x1 + a.dx(), y1 + a.dy(), x, y1 + a.dy(), lane.color);
                stroke(strokes, x, y2 + b.dy(), x2 + b.dx(), y2 + b.dy(), lane.color);
            } else {
                int y = y1 + lane.offset;
                stroke(strokes, x1 + a.dx(), y, x2 + b.dx(), y, lane.color);
                stroke(strokes, x1 + a.dx(), y1 + a.dy(), x1 + a.dx(), y, lane.color);
                stroke(strokes, x2 + b.dx(), y, x2 + b.dx(), y2 + b.dy(), lane.color);
            }
        }
        return merge(strokes);
    }

    private static Map<Edge, Integer> laneOrders(Map<Edge, TreeSet<Integer>> edges) {
        var incident = new LinkedHashMap<Point, List<Edge>>();
        for (var edge : edges.keySet()) {
            incident.computeIfAbsent(edge.start(), ignored -> new ArrayList<>()).add(edge);
            incident.computeIfAbsent(edge.end(), ignored -> new ArrayList<>()).add(edge);
        }

        var orders = new LinkedHashMap<Edge, Integer>();
        var pending = new ArrayDeque<Edge>();
        for (var start : edges.keySet()) {
            if (orders.putIfAbsent(start, 1) != null || edges.get(start).size() < 2) continue;
            pending.add(start);
            while (!pending.isEmpty()) {
                Edge edge = pending.removeFirst();
                for (Point point : List.of(edge.start(), edge.end())) {
                    for (var next : incident.get(point)) {
                        if (next.equals(edge) || orders.containsKey(next) || !shareTwoColors(edges.get(edge), edges.get(next))) continue;
                        // Outside lanes must stay outside around a shared corner. Edge offsets are in
                        // world X/Y, so some right angles reverse the numeric order of the offsets.
                        int sign = edge.vertical == next.vertical ? 1 : edge.rayFrom(point) * next.rayFrom(point);
                        orders.put(next, orders.get(edge) * sign);
                        if (edge.vertical == next.vertical) pending.addFirst(next);
                        else pending.addLast(next);
                    }
                }
            }
        }
        return orders;
    }

    private static boolean shareTwoColors(TreeSet<Integer> a, TreeSet<Integer> b) {
        int matches = 0;
        for (int color : a) {
            if (b.contains(color) && ++matches == 2) return true;
        }
        return false;
    }

    private static List<Stroke> merge(List<Stroke> raw) {
        var groups = new LinkedHashMap<Run, List<Interval>>();
        for (Stroke stroke : raw) {
            boolean vertical = stroke.x1 == stroke.x2;
            int a = vertical ? stroke.y1 : stroke.x1;
            int b = vertical ? stroke.y2 : stroke.x2;
            var key = new Run(vertical ? stroke.x1 : stroke.y1, stroke.color, vertical);
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(new Interval(Math.min(a, b), Math.max(a, b)));
        }
        var merged = new ArrayList<Stroke>();
        groups.forEach((run, intervals) -> {
            intervals.sort(Comparator.comparingInt(Interval::start));
            int start = intervals.getFirst().start, end = intervals.getFirst().end;
            for (Interval interval : intervals) {
                if (interval.start > end + 1) {
                    merged.add(line(run, start, end));
                    start = interval.start;
                }
                end = Math.max(end, interval.end);
            }
            merged.add(line(run, start, end));
        });
        return List.copyOf(merged);
    }

    private static Stroke line(Run run, int start, int end) {
        return run.vertical ? new Stroke(run.fixed, start, run.fixed, end, run.color)
                : new Stroke(start, run.fixed, end, run.fixed, run.color);
    }

    private static void add(Map<Edge, TreeSet<Integer>> edges, Edge edge, int color) {
        edges.computeIfAbsent(edge, ignored -> new TreeSet<>()).add(color);
    }

    private static Junction node(Map<Node, Junction> junctions, int x, int y, int color) {
        return junctions.computeIfAbsent(new Node(x, y, color), ignored -> new Junction());
    }

    private static void stroke(List<Stroke> result, int x1, int y1, int x2, int y2, int color) {
        if (x1 != x2 || y1 != y2) result.add(new Stroke(x1, y1, x2, y2, color));
    }
}
