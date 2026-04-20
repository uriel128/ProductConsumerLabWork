package ex2;

import java.util.concurrent.ArrayBlockingQueue;

public class CheckoutQueue {
    public static final int POISON_PILL = -1;

    private final ArrayBlockingQueue<Integer> customerQueue;

    public CheckoutQueue(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("Queue capacity must be at least 1.");
        }
        customerQueue = new ArrayBlockingQueue<>(capacity);
    }

    public void joinQueue(int customerId) throws InterruptedException {
        customerQueue.put(customerId);
    }

    public int nextCustomer() throws InterruptedException {
        return customerQueue.take();
    }

    public int size() {
        return customerQueue.size();
    }
}
