import java.util.List;

public abstract class Agent {
    private int x;
    private int y;
    protected int energy;

    protected Agent(int x, int y, int energy) {
        this.x = x;
        this.y = y;
        this.energy = energy;
    }

    public abstract void act(Environment environment);

    public abstract char getSymbol();

    protected abstract Agent createChild(int x, int y);

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getEnergy() {
        return energy;
    }

    void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public boolean isDead() {
        return energy <= 0;
    }

    protected final void reproduce(Environment environment, int threshold) {
        if (energy <= threshold) {
            return;
        }

        List<Environment.Cell> empty = environment.emptyNeighbors(x, y);
        if (!empty.isEmpty()) {
            Environment.Cell cell = empty.get(environment.randomIndex(empty.size()));
            Agent child = createChild(cell.x(), cell.y());
            if (environment.addAgent(child)) {
                energy -= child.getEnergy();
            }
        }
    }

    final int distanceTo(int targetX, int targetY) {
        return Math.abs(x - targetX) + Math.abs(y - targetY);
    }
}
