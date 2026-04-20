package ex2;

import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadLocalRandom;

public class Customer implements Runnable {
    private final int customerId;
    private final CheckoutQueue checkoutQueue;
    private final int minShoppingMs;
    private final int maxShoppingMs;
    private final ConcurrentMap<Integer, Long> queueArrivalTimes;
    private final CountDownLatch customerCompletionLatch;
    private final boolean verbose;

    public Customer(
            int customerId,
            CheckoutQueue checkoutQueue,
            int minShoppingMs,
            int maxShoppingMs,
            ConcurrentMap<Integer, Long> queueArrivalTimes,
            CountDownLatch customerCompletionLatch,
            boolean verbose
    ) {
        this.customerId = customerId;
        this.checkoutQueue = checkoutQueue;
        this.minShoppingMs = minShoppingMs;
        this.maxShoppingMs = maxShoppingMs;
        this.queueArrivalTimes = queueArrivalTimes;
        this.customerCompletionLatch = customerCompletionLatch;
        this.verbose = verbose;
    }

    @Override
    public void run() {
        try {
            Thread.sleep(randomDuration(minShoppingMs, maxShoppingMs));

            long queueStartTime = System.nanoTime();
            checkoutQueue.joinQueue(customerId);
            queueArrivalTimes.put(customerId, queueStartTime);

            if (verbose) {
                System.out.printf(
                        "Customer %d joined checkout queue (size now: %d)%n",
                        customerId, checkoutQueue.size()
                );
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        } finally {
            customerCompletionLatch.countDown();
        }
    }

    private static int randomDuration(int minMs, int maxMs) {
        if (minMs == maxMs) {
            return minMs;
        }
        return ThreadLocalRandom.current().nextInt(minMs, maxMs + 1);
    }
}
