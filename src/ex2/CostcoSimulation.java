package ex2;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class CostcoSimulation {
    private static final double CASHIER_COST_PER_HOUR = 18.0;
    private static final double SIMULATED_MINUTE_MS = 1000.0;

    private static final int DEFAULT_MIN_SHOPPING_MS = 250;
    private static final int DEFAULT_MAX_SHOPPING_MS = 850;
    private static final int DEFAULT_MIN_SERVICE_MS = 900;
    private static final int DEFAULT_MAX_SERVICE_MS = 1400;

    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            System.out.println("Costco Producer-Consumer Checkout Simulation");
            System.out.println("1) Run custom simulation");
            System.out.println("2) Run required five experiments");
            System.out.println("3) Run both");

            int selection = readIntInRange(scanner, "Select option (1-3): ", 1, 3);

            if (selection == 1 || selection == 3) {
                SimulationConfig customConfig = promptForCustomConfig(scanner);
                SimulationResult customResult = runSimulation(customConfig);
                printResult(customResult);
            }

            if (selection == 2 || selection == 3) {
                runRequiredExperimentsAndRecommendation();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            System.err.println("Simulation interrupted.");
        }
    }

    private static SimulationConfig promptForCustomConfig(Scanner scanner) {
        System.out.println();
        System.out.println("Custom Simulation Parameters");
        int customers = readPositiveInt(scanner, "Total customers: ");
        int cashiers = readPositiveInt(scanner, "Total cashiers: ");
        int queueCapacity = readPositiveInt(scanner, "Checkout queue capacity: ");
        int minShoppingMs = readPositiveInt(scanner, "Min shopping time (ms): ");
        int maxShoppingMs = readMinMax(scanner, "Max shopping time (ms): ", minShoppingMs);
        int minServiceMs = readPositiveInt(scanner, "Min service time (ms): ");
        int maxServiceMs = readMinMax(scanner, "Max service time (ms): ", minServiceMs);
        boolean verbose = readYesNo(scanner, "Verbose customer/cashier logs? (y/n): ");

        return new SimulationConfig(
                "Custom",
                customers,
                cashiers,
                queueCapacity,
                minShoppingMs,
                maxShoppingMs,
                minServiceMs,
                maxServiceMs,
                verbose
        );
    }

    private static void runRequiredExperimentsAndRecommendation() throws InterruptedException {
        System.out.println();
        System.out.println("Running required experiments...");

        List<SimulationConfig> experiments = List.of(
                new SimulationConfig("Understaffed (1 cashier, 20 customers)", 20, 1, 5,
                        DEFAULT_MIN_SHOPPING_MS, DEFAULT_MAX_SHOPPING_MS,
                        DEFAULT_MIN_SERVICE_MS, DEFAULT_MAX_SERVICE_MS, false),
                new SimulationConfig("Candidate Optimal (3 cashiers, 20 customers)", 20, 3, 5,
                        DEFAULT_MIN_SHOPPING_MS, DEFAULT_MAX_SHOPPING_MS,
                        DEFAULT_MIN_SERVICE_MS, DEFAULT_MAX_SERVICE_MS, false),
                new SimulationConfig("Overstaffed (10 cashiers, 20 customers)", 20, 10, 5,
                        DEFAULT_MIN_SHOPPING_MS, DEFAULT_MAX_SHOPPING_MS,
                        DEFAULT_MIN_SERVICE_MS, DEFAULT_MAX_SERVICE_MS, false),
                new SimulationConfig("Queue Stress (3 cashiers, queue size 2)", 20, 3, 2,
                        DEFAULT_MIN_SHOPPING_MS, DEFAULT_MAX_SHOPPING_MS,
                        DEFAULT_MIN_SERVICE_MS, DEFAULT_MAX_SERVICE_MS, false),
                new SimulationConfig("Queue Relief (3 cashiers, queue size 20)", 20, 3, 20,
                        DEFAULT_MIN_SHOPPING_MS, DEFAULT_MAX_SHOPPING_MS,
                        DEFAULT_MIN_SERVICE_MS, DEFAULT_MAX_SERVICE_MS, false)
        );

        List<SimulationResult> results = new ArrayList<>();
        for (SimulationConfig experiment : experiments) {
            SimulationResult result = runSimulation(experiment);
            results.add(result);
            printResult(result);
        }

        printObservations(results);
        printRecommendationFor60CustomersPerHour();
    }

    private static SimulationResult runSimulation(SimulationConfig config) throws InterruptedException {
        CheckoutQueue checkoutQueue = new CheckoutQueue(config.queueCapacity);
        SimulationStats stats = new SimulationStats();
        ConcurrentHashMap<Integer, Long> queueArrivalTimes = new ConcurrentHashMap<>();
        CountDownLatch customerCompletionLatch = new CountDownLatch(config.customers);

        ExecutorService cashierExecutor = Executors.newFixedThreadPool(config.cashiers);
        int customerPoolSize = Math.max(1, Math.min(config.customers, Runtime.getRuntime().availableProcessors() * 2));
        ExecutorService customerExecutor = Executors.newFixedThreadPool(customerPoolSize);

        long startNanoTime = System.nanoTime();

        for (int cashierId = 1; cashierId <= config.cashiers; cashierId++) {
            cashierExecutor.execute(new Cashier(
                    cashierId,
                    checkoutQueue,
                    config.minServiceMs,
                    config.maxServiceMs,
                    queueArrivalTimes,
                    stats,
                    config.verbose
            ));
        }

        for (int customerId = 1; customerId <= config.customers; customerId++) {
            customerExecutor.execute(new Customer(
                    customerId,
                    checkoutQueue,
                    config.minShoppingMs,
                    config.maxShoppingMs,
                    queueArrivalTimes,
                    customerCompletionLatch,
                    config.verbose
            ));
        }

        customerCompletionLatch.await();

        for (int i = 0; i < config.cashiers; i++) {
            checkoutQueue.joinQueue(CheckoutQueue.POISON_PILL);
        }

        customerExecutor.shutdown();
        cashierExecutor.shutdown();
        customerExecutor.awaitTermination(5, TimeUnit.MINUTES);
        cashierExecutor.awaitTermination(5, TimeUnit.MINUTES);

        long endNanoTime = System.nanoTime();
        double elapsedMs = (endNanoTime - startNanoTime) / 1_000_000.0;

        return new SimulationResult(config, stats, elapsedMs);
    }

    private static void printResult(SimulationResult result) {
        double throughputPerHour = result.getThroughputPerSimulatedHour();
        double costPerHour = result.getHourlyStaffingCost();
        double costPerCustomer = throughputPerHour == 0.0 ? Double.POSITIVE_INFINITY : costPerHour / throughputPerHour;

        System.out.println();
        System.out.println("Experiment: " + result.config.name);
        System.out.printf("Customers served: %d%n", result.stats.getCustomersServed());
        System.out.printf("Average wait: %.2f ms%n", result.stats.getAverageWaitMs());
        System.out.printf("Maximum wait: %.2f ms%n", result.stats.getMaxWaitMs());
        System.out.printf("Average service time: %.2f ms%n", result.stats.getAverageServiceMs());
        System.out.printf("Simulation elapsed: %.2f ms%n", result.elapsedMs);
        System.out.printf("Estimated throughput: %.2f customers/hour%n", throughputPerHour);
        System.out.printf("Hourly staffing cost: $%.2f%n", costPerHour);
        System.out.printf("Estimated staffing cost/customer: $%.2f%n", costPerCustomer);

        System.out.print("Served by cashier: ");
        boolean first = true;
        for (Map.Entry<Integer, Integer> entry : result.stats.getServedByCashier().entrySet()) {
            if (!first) {
                System.out.print(", ");
            }
            System.out.printf("C%d=%d", entry.getKey(), entry.getValue());
            first = false;
        }
        System.out.println();
    }

    private static void printObservations(List<SimulationResult> results) {
        System.out.println();
        System.out.println("Observations");

        SimulationResult understaffed = results.get(0);
        SimulationResult candidateOptimal = results.get(1);
        SimulationResult overstaffed = results.get(2);
        SimulationResult smallQueue = results.get(3);
        SimulationResult largeQueue = results.get(4);

        System.out.printf(
                "1) Understaffed vs 3 cashiers: avg wait drops from %.2f ms to %.2f ms, while cost rises from $%.2f/hr to $%.2f/hr.%n",
                understaffed.stats.getAverageWaitMs(),
                candidateOptimal.stats.getAverageWaitMs(),
                understaffed.getHourlyStaffingCost(),
                candidateOptimal.getHourlyStaffingCost()
        );
        System.out.printf(
                "2) 10 cashiers cut waits to %.2f ms but increase cost to $%.2f/hr; throughput gain over 3 cashiers is %.2f customers/hr.%n",
                overstaffed.stats.getAverageWaitMs(),
                overstaffed.getHourlyStaffingCost(),
                overstaffed.getThroughputPerSimulatedHour() - candidateOptimal.getThroughputPerSimulatedHour()
        );
        System.out.printf(
                "3) Queue size 2 vs 20 (both with 3 cashiers): avg wait %.2f ms vs %.2f ms. Small queues block arrivals faster when lanes back up.%n",
                smallQueue.stats.getAverageWaitMs(),
                largeQueue.stats.getAverageWaitMs()
        );
        System.out.println("4) Trade-off: more cashiers generally reduce wait time but cost scales linearly at $18/hour per cashier.");
    }

    private static void printRecommendationFor60CustomersPerHour() throws InterruptedException {
        System.out.println();
        System.out.println("Staffing Recommendation for 60 customers/hour");

        int targetThroughput = 60;
        int customersPerTrial = 60;
        int queueCapacity = 20;
        SimulationResult best = null;

        for (int cashiers = 1; cashiers <= 10; cashiers++) {
            SimulationConfig config = new SimulationConfig(
                    "Capacity Search (" + cashiers + " cashiers)",
                    customersPerTrial,
                    cashiers,
                    queueCapacity,
                    DEFAULT_MIN_SHOPPING_MS,
                    DEFAULT_MAX_SHOPPING_MS,
                    DEFAULT_MIN_SERVICE_MS,
                    DEFAULT_MAX_SERVICE_MS,
                    false
            );

            SimulationResult result = runSimulation(config);
            System.out.printf(
                    "%d cashier(s): throughput %.2f customers/hour, avg wait %.2f ms, cost $%.2f/hr%n",
                    cashiers,
                    result.getThroughputPerSimulatedHour(),
                    result.stats.getAverageWaitMs(),
                    result.getHourlyStaffingCost()
            );

            if (result.getThroughputPerSimulatedHour() >= targetThroughput) {
                best = result;
                break;
            }
        }

        if (best == null) {
            System.out.println("No tested staffing level reached 60 customers/hour; expand beyond 10 cashiers.");
            return;
        }

        System.out.printf(
                "Recommended staffing: %d cashier(s). Meets %.0f customers/hour at the lowest tested hourly cost ($%.2f/hour).%n",
                best.config.cashiers,
                best.getThroughputPerSimulatedHour(),
                best.getHourlyStaffingCost()
        );
    }

    private static int readPositiveInt(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            if (scanner.hasNextInt()) {
                int value = scanner.nextInt();
                if (value > 0) {
                    return value;
                }
            } else {
                scanner.next();
            }
            System.out.println("Enter a positive integer.");
        }
    }

    private static int readIntInRange(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            if (scanner.hasNextInt()) {
                int value = scanner.nextInt();
                if (value >= min && value <= max) {
                    return value;
                }
            } else {
                scanner.next();
            }
            System.out.printf("Enter an integer in [%d, %d].%n", min, max);
        }
    }

    private static int readMinMax(Scanner scanner, String prompt, int minValue) {
        while (true) {
            int value = readPositiveInt(scanner, prompt);
            if (value >= minValue) {
                return value;
            }
            System.out.printf("Value must be at least %d.%n", minValue);
        }
    }

    private static boolean readYesNo(Scanner scanner, String prompt) {
        while (true) {
            System.out.print(prompt);
            String value = scanner.next().trim().toLowerCase();
            if ("y".equals(value) || "yes".equals(value)) {
                return true;
            }
            if ("n".equals(value) || "no".equals(value)) {
                return false;
            }
            System.out.println("Enter y or n.");
        }
    }

    private static class SimulationConfig {
        private final String name;
        private final int customers;
        private final int cashiers;
        private final int queueCapacity;
        private final int minShoppingMs;
        private final int maxShoppingMs;
        private final int minServiceMs;
        private final int maxServiceMs;
        private final boolean verbose;

        private SimulationConfig(
                String name,
                int customers,
                int cashiers,
                int queueCapacity,
                int minShoppingMs,
                int maxShoppingMs,
                int minServiceMs,
                int maxServiceMs,
                boolean verbose
        ) {
            this.name = name;
            this.customers = customers;
            this.cashiers = cashiers;
            this.queueCapacity = queueCapacity;
            this.minShoppingMs = minShoppingMs;
            this.maxShoppingMs = maxShoppingMs;
            this.minServiceMs = minServiceMs;
            this.maxServiceMs = maxServiceMs;
            this.verbose = verbose;
        }
    }

    private static class SimulationResult {
        private final SimulationConfig config;
        private final SimulationStats stats;
        private final double elapsedMs;

        private SimulationResult(SimulationConfig config, SimulationStats stats, double elapsedMs) {
            this.config = config;
            this.stats = stats;
            this.elapsedMs = elapsedMs;
        }

        private double getThroughputPerSimulatedHour() {
            if (elapsedMs <= 0.0) {
                return 0.0;
            }
            double simulatedMinutes = elapsedMs / SIMULATED_MINUTE_MS;
            double simulatedHours = simulatedMinutes / 60.0;
            return stats.getCustomersServed() / simulatedHours;
        }

        private double getHourlyStaffingCost() {
            return config.cashiers * CASHIER_COST_PER_HOUR;
        }
    }
}
