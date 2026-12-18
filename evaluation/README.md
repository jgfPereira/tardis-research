# Analysing the archived 170-node trace

[Thesis results](../docs/evaluation.md) · [Local swarm](../docs/reproduction.md) · [Original reports](reference/)

The public communication project contains **one** dataset with 170 nodes and three CSVs per node. The dissertation compares nine runs. The trace is useful for inspecting individual deliveries and checking the analysis pipeline. Its provenance does not establish that it was among the nine runs.

## Verify the trace

From the repository root, use Python 3.10+.

```sh
python scripts/trace.py
```

The script checks [SHA-256 digests](data/trace-170/SHA256SUMS) and file lists for three archives, then reads message rows directly. It counts each pair of message UUID and receiving node once and excludes the origin. A duplicate path through the swarm cannot increase the ratio.

| Quantity | Observed value |
| --- | ---: |
| Originated messages | 6,793 |
| Potential destinations per message | 169 |
| Distinct remote deliveries | 848,533 |
| Mean delivery ratio | 73.91% |
| Messages without a remote receiver | 665 |

The ratio is `848533 / (6793 × 169)`. The [historical message report](reference/message_metrics_report.txt) lists zero undelivered messages because the origin also processes its own update at hop zero. The two counts answer different questions. Every UUID has a reception somewhere, but 665 have no reception elsewhere.

## Generate the reports and plots

Create a fresh Python 3.12 virtual environment with `python -m venv .venv`. Activate it with `.venv\Scripts\Activate.ps1` in PowerShell or `source .venv/bin/activate` in Bash. Run the following commands at the repository root.

```sh
python scripts/trace.py --extract
python -m pip install -r evaluation/requirements.txt
python evaluation/scripts/analyze_message_metrics.py -d runs/trace-170 -m single
python evaluation/scripts/analyze_state_metrics.py -d runs/trace-170 -m single
python evaluation/scripts/analyze_error_metrics.py -d runs/trace-170 -m single
```

Extraction writes 510 CSVs under `runs/trace-170` and refuses to overwrite an existing folder. Reuse an existing extraction by skipping the first command. Allow several hundred MB for extracted data and plots. The analysis scripts place results alongside the CSVs. For a local run, supply its `metrics` directory instead. Use `--load-cache` only with pickle files you created and trust.

| Input | Meaning |
| --- | --- |
| [Message](data/trace-170/message.zip) | Local node, direction, UUID, origin, timestamp and hop count |
| [State](data/trace-170/state.zip) | Local node, timeslot and semicolon-separated mappings from known peer to state hash |
| [Error](data/trace-170/error.zip) | Local node, origin, timestamp, positional error and propagation delay |

## Why the state report differs

The original analysis chooses the most frequent hash in each nonempty snapshot and then measures the share of those representatives that agree on the most common one. Distinct snapshots can share a representative. This score measures one form of agreement, with less information than a comparison of complete state maps.

The [upstream report](reference/state_metrics_report.txt) labels 25.9% as final convergence. The original implementation selected the maximum across slots, and ties between hash strings depended on set iteration order. The [revised script](scripts/analyze_state_metrics.py) selects the lexicographically smallest tied hash and distinguishes the peak from the last nonempty observation. Re-analysis of the included trace gives **36.5% peak** and **16.7% final**. Neither figure replaces the published dissertation curves. The message and error reports reproduced the archived text exactly in local testing.

## Historical files

- [Original configuration](original-config/) contains a five-host example, synthetic visibility, disabled TTL, a dated start and 120 active seconds. It is not a manifest for the 170-node trace or the thesis scenarios.
- [Analysis scripts](scripts/) support individual directories and comparison mode. The wrapper scripts assume their own directory as the working directory.
- [Legacy cluster scripts](legacy/) reference specific machines and can change SSH authorization. They are preserved for historical context. The build, workflow and demo never execute them.
