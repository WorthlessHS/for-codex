package ru.aqueduct;

enum Direction {
    NORTH(-1, 0), EAST(0, 1), SOUTH(1, 0), WEST(0, -1);

    final int row;
    final int column;

    Direction(int row, int column) {
        this.row = row;
        this.column = column;
    }
}
