# CSC311 Example Threads 2 - Costco Producer/Consumer Simulation

This project refactors the original Producer/Consumer example (`ex2`) into a Costco checkout simulation using Java threads and `ArrayBlockingQueue`.

## What Was Built

- `CheckoutQueue` - shared blocking queue of customer IDs (`ArrayBlockingQueue`)
- `Customer` - producer thread that shops, then joins the checkout queue
- `Cashier` - consumer thread that serves customers from the queue
- `SimulationStats` - thread-safe metrics collector
- `CostcoSimulation` - main driver that prompts for input and runs experiments

## Project Structure

- `src/ex2/CheckoutQueue.java`
- `src/ex2/Customer.java`
- `src/ex2/Cashier.java`
- `src/ex2/SimulationStats.java`
- `src/ex2/CostcoSimulation.java`
- `EXPERIMENT_RESULTS.md` (recorded run output + observations)

## Compile

From project root:

```bash
javac src/ex2/*.java
```

Or compile to a separate output folder:

```bash
mkdir -p /tmp/costco-build
javac -d /tmp/costco-build src/ex2/*.java
```

## Run

From project root:

```bash
java -cp src ex2.CostcoSimulation
```

You will be prompted to choose:

1. Custom simulation
2. Required five experiments
3. Both

## Required Experiments Included

`CostcoSimulation` includes and runs these scenarios:

1. Understaffed: `1 cashier, 20 customers`
2. Candidate optimal: `3 cashiers, 20 customers`
3. Overstaffed: `10 cashiers, 20 customers`
4. Queue-size variation: `3 cashiers, queue size 2`
5. Queue-size variation: `3 cashiers, queue size 20`

The program then performs a staffing search for a target of `60 customers/hour` at `$18/hour` per cashier.

## Current Recommendation (from recorded run)

Based on the captured run in `EXPERIMENT_RESULTS.md`, the lowest tested staffing level that met/exceeded `60 customers/hour` was:

- **2 cashiers** at **$36/hour** total labor cost.

Note: Results vary slightly run-to-run due to randomized shopping and service times.
