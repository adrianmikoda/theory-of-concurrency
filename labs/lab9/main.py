import matplotlib.pyplot as plt

times = {}
with open("results.txt") as f:
    for l in f:
        if l.strip():
            name, t = l.strip().split(",")
            times.setdefault(name, []).append(float(t))

labels = {"sync": "Przetwarzanie\nsynchroniczne", "async": "Przetwarzanie\nasynchroniczne"}
names = ["sync", "async"]

plt.bar([labels[n] for n in names], [sum(times[n]) / len(times[n]) for n in names])
plt.ylabel("Średni czas [ms]")
plt.title("Czas zliczania linii we wszystkich plikach")
plt.savefig("results.png", dpi=150, bbox_inches="tight")
