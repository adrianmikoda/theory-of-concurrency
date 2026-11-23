import numpy as np
import matplotlib.pyplot as plt

data = np.loadtxt("list_results.txt", delimiter=",")

plt.plot(data[:, 0], data[:, 1], marker="o", label="Blokowanie drobnoziarniste")
plt.plot(data[:, 0], data[:, 2], marker="o", label="Jeden zamek na całą listę")
plt.xlabel("Koszt operacji na elemencie [µs]")
plt.ylabel("Czas [ms]")
plt.title("Czas wykonania operacji na liście w zależności od kosztu operacji")
plt.legend()
plt.grid(True)
plt.savefig("list_results.png", dpi=150, bbox_inches="tight")

files = ["rw_semaphores.txt", "rw_conditions.txt"]
titles = ["Semafory", "Zmienne warunkowe"]

fig = plt.figure(figsize=(14, 6))
for i, (name, title) in enumerate(zip(files, titles)):
    data = np.loadtxt(name, delimiter=",")
    readers = np.unique(data[:, 0])
    writers = np.unique(data[:, 1])
    R, W = np.meshgrid(readers, writers, indexing="ij")
    T = data[:, 2].reshape(len(readers), len(writers))

    ax = fig.add_subplot(1, 2, i + 1, projection="3d")
    ax.plot_surface(R, W, T, cmap="viridis")
    ax.set_xlabel("Liczba czytelników")
    ax.set_ylabel("Liczba pisarzy")
    ax.set_zlabel("Czas [ms]")
    ax.set_title(title)

plt.savefig("rw_results.png", dpi=150, bbox_inches="tight")