# What happens as the swarm grows?

[Overview](../README.md) · [Archived trace](../evaluation/README.md) · [Dissertation, chapter 4](../research/thesis.pdf) · [Defence, PDF pp. 74–79](../research/defence-slides.pdf)

The largest swarm took longer to reach fewer destinations. Yet its average hop count fell relative to the intermediate swarm. This makes coverage an essential companion to path length. A message that never reaches a distant peer contributes no observed path to that peer.

## Study design

The prototype ran in containers on one Google Compute Engine `n2-highmem-128` VM with Debian 12. The study compared three emulated populations, held the protocol settings constant and averaged **three independent runs per population**. Each run lasted 15 minutes. Processes logged raw events for offline analysis.

| Setting | Thesis ``4.2–4.4 |
| --- | --- |
| Population | 135, 150 or 170 nodes |
| Membership sampling | Randomized, sample size 10, sample fanout 10 |
| Expiry | 60 s TTL, checked every 30 s |
| Dissemination | Fanout 10, one update every 3 s per node |
| Orbital progression | Dynamic, 10 s step |

The figures below are taken directly from the dissertation. Read numerical estimates from the plots as approximate. The repository contains one separate 170-node trace whose exact relationship to the nine runs is undocumented.

## 1 · State convergence

![State convergence by timeslot, with a higher but fluctuating 135-node curve.](figures/convergence.png)

*Figure 4.1.* The 135-node curve often sits around 85% with several sharp dips. The two larger swarms spend long periods at lower agreement. A late spike toward 100% says little about how consistently peers agreed throughout a run. The available analysis uses a per-node representative hash, so its score alone cannot prove identical full views.

## 2 · Node coverage

![Coverage of the three configurations against elapsed milliseconds.](figures/coverage.png)

*Figure 4.2.* The 135-node curve rises almost vertically. The 150-node curve approaches full reach over roughly 200 seconds. The 170-node curve flattens in the low 90s and remains below full reach after 400 seconds. The comparison captures both how fast messages travel and where progress stops.

## 3 · Hop count

![Approximate mean hop counts of 9, 12 and 10 at 135, 150 and 170 nodes.](figures/hops.png)

*Figure 4.3.* The intermediate configuration has the highest value. The archived comparative script averages the maximum observed remote hop count per message. Its single-run text report instead summarizes individual receptions, including the origin. Those two summaries answer different questions.

## 4 · Propagation delay

![Cumulative delay distribution with the longest tail at 170 nodes.](figures/delay.png)

*Figure 4.4.* At 100 seconds a substantially smaller share of the 170-node messages has finished propagating than in the other configurations. A delay curve can reach 100% even with incomplete coverage. It describes the time to the last observed recipient for messages that reached another node.

## 5 · Delivery ratio

![Cumulative distribution of per-message delivery ratios.](figures/delivery.png)

*Figure 4.5.* At a given horizontal threshold the vertical axis shows the fraction of messages at or below that delivery ratio. For example, the green curve near 50% indicates a group of messages that reached at most half the targets. The jump on the right reflects messages that reached nearly every peer. These are cumulative distributions, so taking the curve height as a mean delivery percentage would reverse the interpretation.

## 6 · Position error

![Three error time series with large initial peaks and smaller subsequent variation.](figures/error.png)

*Figure 4.6.* Large startup errors dominate the vertical scale. Later samples are much smaller on that scale. The application compares a received position with its estimate at reception time. Independent trajectory measurements would be necessary to validate orbital accuracy.

## Scope of the evidence

These measurements describe one system under the studied workloads. The three populations cannot establish a universal capacity limit. Changes in connectivity, scheduling and resource contention can affect the measurements together. The original figures do not show per-run dispersion. A useful follow-up would retain individual run manifests, visibility settings, resource use and per-run curves alongside the averages.

[Inspect the archived trace](../evaluation/README.md) · [Run a small swarm](reproduction.md)
