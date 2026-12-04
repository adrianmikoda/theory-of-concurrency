import matplotlib.pyplot as plt

with open("results.txt") as f:
    rows = [l.strip().split(",") for l in f if l.strip()]

executors = list(dict.fromkeys(r[0] for r in rows))
tasks = list(dict.fromkeys(r[1] for r in rows))
times = {(r[0], r[1]): float(r[2]) for r in rows}

plt.figure(figsize=(12, 6))
n = len(tasks)
for i, t in enumerate(tasks):
    plt.bar([g * (n + 1) + i for g in range(len(executors))], [times[(e, t)] for e in executors], label=f"Liczba zadań: {t}")

plt.xticks([g * (n + 1) + (n - 1) / 2 for g in range(len(executors))], executors)
plt.xlabel("Executor")
plt.ylabel("Czas [ms]")
plt.title("Czas obliczania zbioru Mandelbrota w zależności od Executora i liczby zadań")
plt.legend()
plt.savefig("results.png", dpi=150, bbox_inches="tight")
