public class Herbivore extends Animal {
    private static final int INITIAL_ENERGY = 25;
    private static final int TURN_COST = 1;
    private static final int MEAL_ENERGY = 15;
    private static final int REPRODUCTION_THRESHOLD = 54;
    private static final int HUNGER_LIMIT = 12;
    private static final int FEEDING_LIMIT = 40;

    public Herbivore(int x, int y) {
        this(x, y, INITIAL_ENERGY);
    }

    Herbivore(int x, int y, int energy) {
        super(x, y, energy);
    }

    @Override
    public void act(Environment environment) {
        energy -= TURN_COST;
        if (isDead()) {
            return;
        }

        Predator predator = see(environment, Predator.class);
        boolean escaped = predator != null && energy > HUNGER_LIMIT
                && stepRelativeTo(environment, predator, true);
        if (!escaped) {
            boolean feeds = energy <= FEEDING_LIMIT
                    && environment.countNear(this, Plant.class, VISION_RADIUS) >= 2;
            Plant food = feeds ? see(environment, Plant.class) : null;
            lookForFood(environment, food, MEAL_ENERGY);
        }
        reproduce(environment, REPRODUCTION_THRESHOLD);
    }

    @Override
    protected Agent createChild(int x, int y) {
        return new Herbivore(x, y);
    }

    @Override
    public char getSymbol() {
        return 'Т';
    }
}
