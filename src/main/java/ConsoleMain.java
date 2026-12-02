import java.util.Scanner;

public class ConsoleMain {
    public static void main(String[] args) {
        try {
            if (args.length == 0) {
                runInteractive(Simulation.Scenario.BALANCED);
            } else if (args.length == 2 && args[0].equals("--scenario")) {
                runInteractive(Simulation.Scenario.fromKey(args[1]));
            } else if ((args.length == 2 || args.length == 3) && args[0].equals("--batch")) {
                Simulation.Scenario scenario = args.length == 3
                        ? Simulation.Scenario.fromKey(args[2]) : Simulation.Scenario.BALANCED;
                runBatch(parseTurns(args[1]), scenario);
            } else {
                System.err.println("Запуск — ConsoleMain [--scenario сценарий] или ConsoleMain --batch ходы [сценарий]");
            }
        } catch (NumberFormatException ex) {
            System.err.println("Ошибка ввода. Укажите целое число ходов.");
        } catch (IllegalArgumentException ex) {
            System.err.println(ex.getMessage());
        }
    }

    private static void runInteractive(Simulation.Scenario scenario) {
        try (Scanner scanner = new Scanner(System.in)) {
            Environment environment = Simulation.create(scenario);
            System.out.println("Искусственная жизнь · " + scenario);
            System.out.println("Р — растение, Т — травоядное, Х — хищник, . — пустая клетка");
            printField(environment);
            System.out.print("Количество ходов: ");
            if (!scanner.hasNextLine()) {
                return;
            }

            int turns = parseTurns(scanner.nextLine());
            while (environment.getTurn() < turns && !environment.population().isEmpty()) {
                System.out.print("Enter — следующий ход, q — выход: ");
                if (!scanner.hasNextLine() || scanner.nextLine().strip().equalsIgnoreCase("q")) {
                    break;
                }
                boolean allPresentBefore = environment.population().allPresent();
                environment.nextTurn();
                printField(environment);
                Environment.Population population = environment.population();
                if (allPresentBefore && !population.allPresent()) {
                    printExtinction(environment, population);
                }
            }
        }
    }

    private static void runBatch(int turns, Simulation.Scenario scenario) {
        Environment environment = Simulation.create(scenario);
        System.out.println("Сценарий · " + scenario);
        boolean extinctionReported = false;
        while (environment.getTurn() < turns && !environment.population().isEmpty()) {
            environment.nextTurn();
            Environment.Population population = environment.population();
            if (!extinctionReported && !population.allPresent()) {
                printExtinction(environment, population);
                extinctionReported = true;
            }
        }
        printStats(environment);
        if (!extinctionReported) {
            System.out.println("Все три вида присутствовали на каждом ходу.");
        }
    }

    private static int parseTurns(String text) {
        int turns = Integer.parseInt(text.strip());
        if (turns <= 0) {
            throw new IllegalArgumentException("Число ходов должно быть положительным.");
        }
        return turns;
    }

    private static void printField(Environment environment) {
        System.out.println();
        for (int y = 0; y < environment.getHeight(); y++) {
            StringBuilder row = new StringBuilder(environment.getWidth());
            for (int x = 0; x < environment.getWidth(); x++) {
                Agent agent = environment.getAgent(x, y);
                row.append(agent == null ? '.' : agent.getSymbol());
            }
            System.out.println(row);
        }
        printStats(environment);
    }

    private static void printExtinction(Environment environment, Environment.Population population) {
        System.out.printf("Ход %d · Исчезли %s.%n", environment.getTurn(),
                String.join(", ", population.extinctSpecies()));
    }

    private static void printStats(Environment environment) {
        System.out.printf("Ход %d · %s%n", environment.getTurn(), environment.population());
    }
}
