public class Predator extends Animal {
    private static final int INITIAL_ENERGY = 120;
    static final int TURN_COST = 1;
    private static final int MEAL_ENERGY = 32;
    private static final int REPRODUCTION_THRESHOLD = 205;
    private static final int FEEDING_LIMIT = 174;
    static final int MIN_PREY = 2;
    private final int turnCost;
    private final int minimumPrey;

    public Predator(int x, int y) {
        this(x, y, INITIAL_ENERGY, TURN_COST, MIN_PREY);
    }

    Predator(int x, int y, int energy, int turnCost, int minimumPrey) {
        super(x, y, energy);
        this.turnCost = turnCost;
        this.minimumPrey = minimumPrey;
    }

    @Override
    public void act(Environment environment) {
        energy -= turnCost;
        if (isDead()) {
            return;
        }
        boolean hunts = energy <= FEEDING_LIMIT
                && environment.countNear(this, Herbivore.class, VISION_RADIUS) >= minimumPrey;
        Herbivore food = hunts ? see(environment, Herbivore.class) : null;
        lookForFood(environment, food, MEAL_ENERGY);
        reproduce(environment, REPRODUCTION_THRESHOLD);
    }

    @Override
    protected Agent createChild(int x, int y) {
        return new Predator(x, y, INITIAL_ENERGY, turnCost, minimumPrey);
    }

    @Override
    public char getSymbol() {
        return 'Х';
    }
}
