package ru.aqueduct;

record Rewards(int cheese, int water, int shock) {
    static final Rewards DEFAULT = new Rewards(80, 14, 18);
    static final int MOVE = -1;
    static final int BLOCKED = -2;

    Rewards {
        if (water < 1 || cheese <= water || shock < 1) {
            throw new IllegalArgumentException("Задайте награды так, чтобы Z > x > 0 и y > 0.");
        }
    }
}
