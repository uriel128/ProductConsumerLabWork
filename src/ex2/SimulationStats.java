package ex2;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.DoubleAccumulator;
import java.util.concurrent.atomic.DoubleAdder;

public class SimulationStats {
    private final AtomicInteger customersServed = new AtomicInteger(0);
    private final DoubleAdder totalWaitMs = new DoubleAdder();
    private final DoubleAdder totalServiceMs = new DoubleAdder();
    private final DoubleAccumulator maxWaitMs = new DoubleAccumulator(Double::max, 0.0);
    private final ConcurrentHashMap<Integer, AtomicInteger> servedByCashier = new ConcurrentHashMap<>();

    public void recordService(int cashierId, double waitMs, double serviceMs) {
        customersServed.incrementAndGet();
        totalWaitMs.add(waitMs);
        totalServiceMs.add(serviceMs);
        maxWaitMs.accumulate(waitMs);
        servedByCashier.computeIfAbsent(cashierId, ignored -> new AtomicInteger(0)).incrementAndGet();
    }

    public int getCustomersServed() {
        return customersServed.get();
    }

    public double getAverageWaitMs() {
        int served = customersServed.get();
        return served == 0 ? 0.0 : totalWaitMs.sum() / served;
    }

    public double getAverageServiceMs() {
        int served = customersServed.get();
        return served == 0 ? 0.0 : totalServiceMs.sum() / served;
    }

    public double getMaxWaitMs() {
        return maxWaitMs.get();
    }

    public Map<Integer, Integer> getServedByCashier() {
        Map<Integer, Integer> snapshot = new TreeMap<>();
        for (Map.Entry<Integer, AtomicInteger> entry : servedByCashier.entrySet()) {
            snapshot.put(entry.getKey(), entry.getValue().get());
        }
        return snapshot;
    }
}
