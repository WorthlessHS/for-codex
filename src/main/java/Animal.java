import java.util.List;

public abstract class Animal extends Agent {
    protected static final int VISION_RADIUS = 2;

    protected Animal(int x, int y, int energy) {
        super(x, y, energy);
    }

    protected final <T extends Agent> T see(Environment environment, Class<T> type) {
        return environment.nearest(this, type, VISION_RADIUS);
    }

    protected final void lookForFood(Environment environment, Agent food, int mealEnergy) {
        if (food != null && distanceTo(food.getX(), food.getY()) == 1) {
            if (environment.consume(this, food)) {
                energy += mealEnergy;
            }
        } else if (food == null) {
            wander(environment);
        } else {
            stepRelativeTo(environment, food, false);
        }
    }

    protected final boolean stepRelativeTo(Environment environment, Agent other, boolean away) {
        int targetX = other.getX();
        int targetY = other.getY();
        int direction = away ? -1 : 1;
        int bestScore = away ? -distanceTo(targetX, targetY) : Integer.MAX_VALUE;
        Environment.Cell best = null;
        for (Environment.Cell cell : environment.emptyNeighbors(getX(), getY())) {
            int score = direction * (Math.abs(cell.x() - targetX) + Math.abs(cell.y() - targetY));
            if (score < bestScore) {
                best = cell;
                bestScore = score;
            }
        }
        return best != null && environment.moveAgent(this, best.x(), best.y());
    }

    protected final void wander(Environment environment) {
        List<Environment.Cell> empty = environment.emptyNeighbors(getX(), getY());
        if (!empty.isEmpty()) {
            Environment.Cell cell = empty.get(environment.randomIndex(empty.size()));
            environment.moveAgent(this, cell.x(), cell.y());
        }
    }
}
