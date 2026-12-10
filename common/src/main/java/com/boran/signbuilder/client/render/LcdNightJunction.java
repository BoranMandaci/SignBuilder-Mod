package com.boran.signbuilder.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;

import java.util.Arrays;
import java.util.Comparator;

final class LcdNightJunction {
    private static final float EDGE = 7.4f;
    private static final float ROAD = 1.62f;
    private static final float CURB = 1.96f;
    private static final float CROSSING = 2.22f;
    private static final float LANE = 0.82f;
    private static final float STOP = 3.45f;
    private static final float GREEN_END = 5.3f;
    private static final Comparator<Actor> BACK_TO_FRONT = Comparator.comparingDouble(Actor::depth);
    private static final Actor HOTEL = new Actor(Kind.BUILDING, -4.52f, -4.52f, 0, 0x425974);
    private static final Actor CAFE = new Actor(Kind.BUILDING, 4.62f, -4.65f, 0, 0x56445C);
    private static final Actor OFFICE = new Actor(Kind.BUILDING, -4.65f, 4.62f, 0, 0x314F61);
    private static final Actor PLAZA = new Actor(Kind.PLAZA, 4.25f, 4.25f, 0, 0);
    private static final Actor WEST_SIGNAL = new Actor(Kind.SIGNAL, -2.73f, 1.81f, 0, 0);
    private static final Actor EAST_SIGNAL = new Actor(Kind.SIGNAL, 2.73f, -1.81f, 0, 0);
    private static final Actor NORTH_SIGNAL = new Actor(Kind.SIGNAL, -1.81f, -2.73f, 1, 0);
    private static final Actor SOUTH_SIGNAL = new Actor(Kind.SIGNAL, 1.81f, 2.73f, 1, 0);

    private enum Kind { BUILDING, PLAZA, SIGNAL, CAR }

    private record Actor(Kind kind, float x, float z, int direction, int color) {
        private double depth() { return x + z; }
    }

    private final VertexConsumer vertices;
    private final Matrix4f pose;
    private final int light;
    private final float centerX;
    private final float centerY;
    private final float scaleX;
    private final float scaleY;
    private final boolean lowDetail;
    private float layer = 0.002f;
    private float opacity = 1;

    LcdNightJunction(VertexConsumer vertices, Matrix4f pose, int light, float x, float y,
                     float width, float height, boolean lowDetail) {
        this.vertices = vertices;
        this.pose = pose;
        this.light = light;
        this.lowDetail = lowDetail;
        this.centerX = x + width * 0.5f;
        this.centerY = y + height * 0.54f;
        this.scaleX = Math.min(width / 22.0f, height / 7.0f);
        this.scaleY = Math.min(height / 15.4f, width / 12.0f);
    }

    void render(int color, double time) {
        float eastWest = (float) (time % 16);
        float northSouth = (eastWest + 8) % 16;
        float east = travel(eastWest);
        float south = travel(northSouth);
        Actor[] actors = {
                HOTEL, CAFE, OFFICE, PLAZA, WEST_SIGNAL, EAST_SIGNAL, NORTH_SIGNAL, SOUTH_SIGNAL,
                new Actor(Kind.CAR, east, LANE, 0, mix(0x50B3CF, color, 0.36f)),
                new Actor(Kind.CAR, -east, -LANE, 2, 0xBC526E),
                new Actor(Kind.CAR, -LANE, south, 1, 0xE3AA5B),
                new Actor(Kind.CAR, LANE, -south, 3, 0x76C8A6)
        };

        box(-EDGE, -EDGE, EDGE, EDGE, -0.27f, 0, 0x26384D);
        ground(-EDGE, -ROAD, EDGE, ROAD, 0.01f, 0x222B37);
        ground(-ROAD, -EDGE, ROAD, EDGE, 0.01f, 0x222B37);
        for (int sideX = -1; sideX <= 1; sideX += 2) {
            for (int sideZ = -1; sideZ <= 1; sideZ += 2) {
                float x = sideX * ROAD;
                float z = sideZ * ROAD;
                box(Math.min(x, sideX * EDGE), Math.min(z, sideZ * EDGE), Math.max(x, sideX * EDGE),
                        Math.max(z, sideZ * EDGE), 0, 0.12f, 0x4C5B6D);
                float innerX = sideX * CURB;
                float innerZ = sideZ * CURB;
                ground(Math.min(innerX, sideX * EDGE), Math.min(innerZ, sideZ * EDGE), Math.max(innerX, sideX * EDGE),
                        Math.max(innerZ, sideZ * EDGE), 0.12f, 0x36485B);
            }
        }

        for (int i = -2; i <= 2; i++) {
            float offset = i * 0.57f;
            for (int side = -1; side <= 1; side += 2) {
                float crossing = side * CROSSING;
                ground(crossing - 0.21f, offset - 0.12f, crossing + 0.21f, offset + 0.12f, 0.02f,
                        northSouth < GREEN_END ? 0xC5E5DC : 0x93A3AB);
                ground(offset - 0.12f, crossing - 0.21f, offset + 0.12f, crossing + 0.21f, 0.02f,
                        eastWest < GREEN_END ? 0xC5E5DC : 0x93A3AB);
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            float stopLine = side * 2.60f;
            ground(stopLine - 0.055f, Math.min(0, -side * ROAD), stopLine + 0.055f, Math.max(0, -side * ROAD),
                    0.02f, 0xB7C0CA);
            ground(Math.min(0, side * ROAD), stopLine - 0.055f, Math.max(0, side * ROAD), stopLine + 0.055f,
                    0.02f, 0xB7C0CA);
            for (int i = 0; i < 4; i++) {
                float dash = (3.0f + i * 1.07f) * side;
                ground(dash - 0.27f, -0.047f, dash + 0.27f, 0.047f, 0.02f, 0xC8A66C);
                ground(-0.047f, dash - 0.27f, 0.047f, dash + 0.27f, 0.02f, 0xC8A66C);
            }
        }

        for (int i = actors.length - 4; i < actors.length; i++) carLighting(actors[i]);
        Arrays.sort(actors, BACK_TO_FRONT);
        for (Actor actor : actors) {
            switch (actor.kind) {
                case BUILDING -> building(actor);
                case PLAZA -> plaza(actor.x, actor.z);
                case SIGNAL -> signal(actor.x, actor.z, actor.direction == 0 ? eastWest : northSouth);
                case CAR -> car(actor);
            }
        }
    }

    private void building(Actor actor) {
        float x1 = actor.x - 1.85f, x2 = actor.x + 1.85f;
        float z1 = actor.z - 1.72f, z2 = actor.z + 1.72f;
        float top = actor == HOTEL ? 2.42f : actor == OFFICE ? 1.72f : 1.24f;
        int wall = actor.color;
        box(x1, z1, x2, z2, 0.12f, top, wall);
        box(x1 - 0.08f, z1 - 0.08f, x2 + 0.08f, z2 + 0.08f, top, top + 0.14f, mix(wall, 0x8996AF, 0.27f));
        box(x1 + 0.48f, z1 + 0.48f, x1 + 1.30f, z1 + 1.45f, top + 0.14f, top + 0.36f, 0x47546B);
        int rows = actor == HOTEL ? 3 : actor == OFFICE ? 2 : 1;
        for (int row = 0; row < rows; row++) {
            float sill = top - 0.49f - row * 0.59f;
            for (int window = 0; window < 4; window++) {
                float start = 0.31f + window * 0.78f;
                int glass = (row + window) % 3 == 2 ? 0x3F6482 : actor == OFFICE ? 0x84C9E3 : 0xF8C781;
                south(x1 + start, x1 + start + 0.48f, z2, sill, sill + 0.28f, glass);
                if (!lowDetail || window % 2 == 0) {
                    east(x2, z1 + start, z1 + start + 0.44f, sill, sill + 0.28f, mix(glass, 0x8C97AC, 0.30f));
                }
            }
        }
        if (actor == CAFE) {
            box(x1 + 0.22f, z2, x2 - 0.22f, z2 + 0.32f, 0.53f, 0.68f, 0xB6698A);
            south(x2 - 1.04f, x2 - 0.49f, z2, 0.12f, 0.52f, 0xEDB57C);
        }
    }

    private void plaza(float x, float z) {
        box(x - 1.42f, z - 1.31f, x + 1.52f, z + 1.54f, 0.12f, 0.23f, 0x415F66);
        tree(x - 0.40f, z + 0.93f);
        tree(x + 1.02f, z + 0.62f);
        box(x - 0.42f, z - 0.72f, x + 0.94f, z - 0.43f, 0.23f, 0.44f, 0xBA805C);
        box(x - 0.42f, z - 0.72f, x + 0.94f, z - 0.63f, 0.44f, 0.62f, 0x946D60);
    }

    private void tree(float x, float z) {
        box(x - 0.09f, z - 0.09f, x + 0.09f, z + 0.09f, 0.23f, 0.87f, 0x7A665D);
        box(x - 0.42f, z - 0.38f, x + 0.42f, z + 0.38f, 0.84f, 1.21f, 0x326758);
        box(x - 0.31f, z - 0.28f, x + 0.28f, z + 0.26f, 1.21f, 1.48f, 0x3D7B66);
    }

    private void signal(float x, float z, float phase) {
        box(x - 0.055f, z - 0.055f, x + 0.055f, z + 0.055f, 0.12f, 1.04f, 0x8090A5);
        box(x - 0.19f, z - 0.18f, x + 0.19f, z + 0.18f, 0.87f, 1.60f, 0x182338);
        int active = phase < GREEN_END ? 2 : phase < 6.4f ? 1 : 0;
        for (int bulb = 0; bulb < 3; bulb++) {
            float top = 1.54f - bulb * 0.22f;
            int color = switch (bulb) {
                case 0 -> 0xFF5D6A;
                case 1 -> 0xFFCF6D;
                default -> 0x4FF4AD;
            };
            if (bulb != active) color = mix(0x233140, color, 0.21f);
            south(x - 0.125f, x + 0.125f, z + 0.18f, top - 0.145f, top, color);
            east(x + 0.19f, z - 0.102f, z + 0.102f, top - 0.145f, top, color);
        }
    }

    private void carLighting(Actor car) {
        float position = (car.direction & 1) == 0 ? car.x : car.z;
        if (Math.abs(position) >= EDGE - 1.2f) return;
        float x = car.x, z = car.z;
        boolean horizontal = (car.direction & 1) == 0;
        float sign = car.direction < 2 ? 1 : -1;
        float dx = horizontal ? sign : 0, dz = horizontal ? 0 : sign;
        opacity = 0.28f;
        ground(x - (horizontal ? 0.9f : 0.47f), z - (horizontal ? 0.47f : 0.9f),
                x + (horizontal ? 0.9f : 0.47f), z + (horizontal ? 0.47f : 0.9f), 0.024f, 0x0B1425);
        opacity = 0.22f;
        float nx = dz * 0.24f, nz = dx * -0.24f;
        float a = 0.79f, b = 1.42f;
        groundQuad(x + dx * a + nx, z + dz * a + nz, x + dx * a - nx, z + dz * a - nz,
                x + dx * b - nx * 1.8f, z + dz * b - nz * 1.8f, x + dx * b + nx * 1.8f, z + dz * b + nz * 1.8f,
                0.025f, 0xF6D9A0);
        opacity = 1;
    }

    private void car(Actor car) {
        boolean horizontal = (car.direction & 1) == 0;
        float edge = Math.abs(horizontal ? car.x : car.z);
        if (edge >= EDGE - 0.79f) return;
        opacity = net.minecraft.util.Mth.clamp((EDGE - 0.79f - edge) / 0.85f, 0, 1);
        float x = car.x, z = car.z;
        float halfX = horizontal ? 0.79f : 0.36f;
        float halfZ = horizontal ? 0.36f : 0.79f;
        float x1 = x - halfX, x2 = x + halfX;
        float z1 = z - halfZ, z2 = z + halfZ;
        box(x1, z1, x2, z2, 0.12f, 0.43f, car.color);
        box(x - halfX * (horizontal ? 0.54f : 0.87f), z - halfZ * (horizontal ? 0.87f : 0.54f),
                x + halfX * (horizontal ? 0.54f : 0.87f), z + halfZ * (horizontal ? 0.87f : 0.54f),
                0.43f, 0.69f, 0x3C6681);
        ground(x - halfX * 0.43f, z - halfZ * 0.43f, x + halfX * 0.43f, z + halfZ * 0.43f,
                0.69f, mix(car.color, 0xC6D4E0, 0.26f));
        int lamps = car.direction < 2 ? 0xFFF1BA : 0xFF5263;
        for (int side = -1; side <= 1; side += 2) {
            if (horizontal) {
                float wheel = x + side * 0.48f;
                south(wheel - 0.15f, wheel + 0.15f, z2, 0.045f, 0.21f, 0x101824);
                float lamp = z + side * 0.235f;
                east(x2, lamp - 0.08f, lamp + 0.08f, 0.24f, 0.38f, lamps);
            } else {
                float wheel = z + side * 0.48f;
                east(x2, wheel - 0.15f, wheel + 0.15f, 0.045f, 0.21f, 0x101824);
                float lamp = x + side * 0.235f;
                south(lamp - 0.08f, lamp + 0.08f, z2, 0.24f, 0.38f, lamps);
            }
        }
        opacity = 1;
    }

    private static float travel(float phase) {
        if (phase < GREEN_END) return ease(phase, 0.18f, GREEN_END, -STOP, EDGE);
        return ease(phase, 8.1f, 13.2f, -EDGE, -STOP);
    }

    private static float ease(float value, float start, float end, float from, float to) {
        float progress = net.minecraft.util.Mth.clamp((value - start) / (end - start), 0, 1);
        return from + (to - from) * progress * progress * (3 - 2 * progress);
    }

    private void box(float x1, float z1, float x2, float z2, float bottom, float top, int color) {
        east(x2, z1, z2, bottom, top, mix(color, 0x111927, 0.30f));
        south(x1, x2, z2, bottom, top, mix(color, 0x111927, 0.49f));
        ground(x1, z1, x2, z2, top, color);
    }

    private void ground(float x1, float z1, float x2, float z2, float y, int color) {
        groundQuad(x1, z1, x1, z2, x2, z2, x2, z1, y, color);
    }

    private void groundQuad(float x1, float z1, float x2, float z2, float x3, float z3, float x4, float z4,
                            float y, int color) {
        int argb = colorWithOpacity(color);
        vertex(x1, y, z1, argb);
        vertex(x2, y, z2, argb);
        vertex(x3, y, z3, argb);
        vertex(x4, y, z4, argb);
        layer += 0.0002f;
    }

    private void east(float x, float z1, float z2, float bottom, float top, int color) {
        int argb = colorWithOpacity(color);
        vertex(x, bottom, z2, argb);
        vertex(x, bottom, z1, argb);
        vertex(x, top, z1, argb);
        vertex(x, top, z2, argb);
        layer += 0.0002f;
    }

    private void south(float x1, float x2, float z, float bottom, float top, int color) {
        int argb = colorWithOpacity(color);
        vertex(x1, bottom, z, argb);
        vertex(x2, bottom, z, argb);
        vertex(x2, top, z, argb);
        vertex(x1, top, z, argb);
        layer += 0.0002f;
    }

    private int colorWithOpacity(int rgb) {
        return Math.round(255 * opacity) << 24 | rgb;
    }

    private void vertex(float x, float y, float z, int argb) {
        float px = centerX + (x - z) * 0.68f * scaleX;
        float py = centerY + ((x + z) * 0.435f - y * 0.91f) * scaleY;
        VertexConsumer vertex = vertices.vertex(pose, px, py, layer).color(argb);
        if (light >= 0) vertex.uv2(light);
        vertex.endVertex();
    }

    private static int mix(int from, int to, float amount) {
        int r = (int) ((from >> 16 & 255) * (1 - amount) + (to >> 16 & 255) * amount);
        int g = (int) ((from >> 8 & 255) * (1 - amount) + (to >> 8 & 255) * amount);
        int b = (int) ((from & 255) * (1 - amount) + (to & 255) * amount);
        return r << 16 | g << 8 | b;
    }
}
