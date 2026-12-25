package com.jjkfruits.world.campus;

/** Smooth random numbers from 0 to 1 that depend on nothing but the position. */
public final class Noise {
    private Noise() {
    }

    /** "size" is the width of the bumps in blocks; "salt" selects another pattern. */
    public static double at(int x, int z, int size, int salt) {
        int gx = Math.floorDiv(x, size);
        int gz = Math.floorDiv(z, size);
        double fx = smooth((double) Math.floorMod(x, size) / size);
        double fz = smooth((double) Math.floorMod(z, size) / size);
        double north = hash(gx, gz, salt) * (1 - fx) + hash(gx + 1, gz, salt) * fx;
        double south = hash(gx, gz + 1, salt) * (1 - fx) + hash(gx + 1, gz + 1, salt) * fx;
        return north * (1 - fz) + south * fz;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private static double hash(int x, int z, int salt) {
        int h = x * 374761393 + z * 668265263 + salt * 1274126177;
        h = (h ^ h >>> 13) * 1103515245;
        return ((h ^ h >>> 16) & 0xFFFFFF) / (double) 0x1000000;
    }
}
