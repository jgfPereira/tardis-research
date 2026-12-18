# TaRDIS · Decentralized membership for satellite swarms

**How can a satellite keep track of its neighbours when orbital motion keeps changing which links are possible?**

A satellite can disappear behind the Earth and come back into view minutes later. Treating every lost connection as a permanent departure discards useful information. Treating every known satellite as reachable wastes connection attempts. This project explores the distinction between *knowing a peer* and *being able to reach it now*.

I built a Java prototype that combines orbital propagation, visibility-aware TCP connections and gossip-based peer discovery. I then measured how well updates spread through emulated swarms of **135, 150 and 170 nodes**.

[Research contributions](research/README.md) · [Architecture](docs/architecture.md) · [Results](docs/evaluation.md) · [Run locally](docs/reproduction.md) · [Thesis](research/thesis.pdf) · [Defence slides](research/defence-slides.pdf)

## How it works

![Two satellites running the same stack. The links manager uses orbital propagation and visibility to restrict TCP below membership and dissemination.](docs/figures/architecture.png)

*Figure 3.1 from the [dissertation](research/thesis.pdf). Each satellite runs an independent protocol stack.*

1. **Model the links.** [Satellite Tools](satellite-tools/README.md) generates the constellation and propagates orbital states with Orekit. A visibility calculation determines which pairs can communicate.
2. **Discover peers.** [Satellite Comms](satellite-comms/README.md) applies those restrictions to TCP connections. Each node exchanges samples of its local view with neighbours and tracks which connections succeed.
3. **Measure the consequences.** Nodes disseminate state updates through the resulting graph. Each process logs deliveries, state snapshots and position errors for [offline analysis](evaluation/README.md).

## What changed as the swarm grew?

![Node coverage versus time in milliseconds. The 135-node case rises fastest, followed by 150. The 170-node curve levels off below full coverage.](docs/figures/coverage.png)

*Thesis, Figure 4.2. Three runs per configuration. The horizontal axis is in milliseconds.*

The 135-node swarm reached almost every node quickly. At 170 nodes, coverage levelled off around 93% even after several minutes. Yet the 150-node configuration had the **highest average hop count**. A shorter path among successful deliveries can coexist with poor reachability. [See the six metrics and their limits](docs/evaluation.md).

## Try it

From the repository root, inspect one archived 170-node trace with Python 3.10+ and no extra packages.

```sh
python scripts/trace.py
```

```text
Verified 3 archives, 170 files each.
170 nodes | 6,793 messages | 848,533 distinct remote deliveries
Mean delivery ratio: 73.91% | No remote receivers: 665
```

To start five Java processes on loopback, use JDK 21, Maven 3.9+ and Python 3.10+.

```sh
mvn clean verify
python scripts/demo.py
```

The first build downloads dependencies. The demo uses full visibility so that you can check peer discovery and message exchange in a small swarm. Try `python scripts/demo.py --visibility synthetic` for a restricted graph. Each run writes its own configuration, logs and CSVs under `runs/`. [Orbital mode, Windows instructions and troubleshooting](docs/reproduction.md)

## Research context

**João Gonçalo Freitas Pereira** · MSc in Computer Science and Engineering, NOVA School of Science and Technology · 2025  
Adviser · João Carlos Antunes Leitão

I conducted this research at NOVA FCT as part of the [TaRDIS satellite swarm use case](https://project-tardis.eu/), in collaboration with GMV and other project partners. The repository brings together two public GitLab projects. It includes the Java implementation and one archived trace. The separate Go experiment orchestrator and the full set of nine runs are described in the dissertation.

[Source revisions and changes](docs/provenance.md) · [Citation](CITATION.cff) · [Software licence](LICENSE) · [Research and data credits](docs/provenance.md#rights-and-credits)
