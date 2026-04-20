package ex2;

import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ThreadLocalRandom;

public class Cashier implements Runnable {
    private final int cashierId;
    private final CheckoutQueue checkoutQueue;
    private final int minServiceMs;
    private final int maxServiceMs;
    private final ConcurrentMap<Integer, Long> queueArrivalTimes;
    private final SimulationStats stats;
    private final boolean verbose;

    public Cashier(
            int cashierId,
            CheckoutQueue checkoutQueue,
            int minServiceMs,
            int maxServiceMs,
            ConcurrentMap<Integer, Long> queueArrivalTimes,
            SimulationStats stats,
            boolean verbose
    ) {
        this.cashierId = cashierId;
        this.checkoutQueue = checkoutQueue;
        this.minServiceMs = minServiceMs;
        this.maxServiceMs = maxServiceMs;
        this.queueArrivalTimes = queueArrivalTimes;
        this.stats = stats;
        this.verbose = verbose;
    }

    @Override
    public void run() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                int customerId = checkoutQueue.nextCustomer();
                if (customerId == CheckoutQueue.POISON_PILL) {
                    if (verbose) {
                        System.out.printf("Cashier %d closing lane.%n", cashierId);
                    }
                    return;
                }

                long serviceStart = System.nanoTime();
                Long queueStart = queueArrivalTimes.remove(customerId);
                double waitMs = queueStart == null ? 0.0 : (serviceStart - queueStart) / 1_000_000.0;

                int serviceMs = randomDuration(minServiceMs, maxServiceMs);
                Thread.sleep(serviceMs);

                stats.recordService(cashierId, waitMs, serviceMs);

                if (verbose) {
                    System.out.printf(
                            "Cashier %d served customer %d | wait: %.2f ms | service: %d ms%n",
                            cashierId, customerId, waitMs, serviceMs
                    );
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static int randomDuration(int minMs, int maxMs) {
        if (minMs == maxMs) {
            return minMs;
        }
        return ThreadLocalRandom.current().nextInt(minMs, maxMs + 1);
    }
}
