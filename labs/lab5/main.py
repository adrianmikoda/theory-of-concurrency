import matplotlib.pyplot as plt

with open("results.txt") as f:
    lines = [l.strip() for l in f if l.strip()]

labels = ["Filozofowie\nsymetryczni", "Filozofowie\npodnoszący\noba widelce naraz", "Filozofowie\nasymetryczni", "Filozofowie\nz lokajem"]
data = [[float(x) for x in l.split(",")] for l in lines[1::2]]

n = len(data[0])
for g, row in enumerate(data):
    plt.bar([g * (n + 1) + i for i in range(n)], row)

plt.xticks([g * (n + 1) + (n - 1) / 2 for g in range(len(data))], labels)
plt.ylabel("Liczba wykorzystanych \"posiłków\"")
plt.title('Statystyki \"posiłków\" wykorzystanych przez każdego z filozofów')
plt.savefig("results.png", dpi=150, bbox_inches="tight")