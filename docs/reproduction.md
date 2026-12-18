# Running the prototype

[Repository](../README.md) · [Metrics](../evaluation/README.md) · [Architecture](architecture.md)

Use the repository root as the working directory unless a command explicitly changes it. Windows PowerShell, macOS and Linux can use the same commands. Substitute `py -3` or `python3` for `python` if that is how Python is installed. On Windows, a short extraction path such as `C:\src` leaves room for the Java package hierarchy.

## Choose a starting point

| Task | Requirements | Command |
| --- | --- | --- |
| Inspect one trace | Python 3.10+ standard library | `python scripts/trace.py` |
| Build and test | JDK 21, Maven 3.9+ | `mvn clean verify` |
| Run a local swarm | Both of the above | `python scripts/demo.py` |
| Generate a trajectory | Tools build | [Orbit example](../satellite-tools/README.md) |
| Plot the archived data | Python 3.12 and scientific packages | [Analysis instructions](../evaluation/README.md) |

The parent POM builds the tools library before the communication module. Maven resolves public dependencies from Maven Central and the [NOVA SYS repository](https://novasys.di.fct.unl.pt/packages/mvn/). The first build requires internet access. Check `mvn -version` to confirm that Maven itself is using JDK 21.

```sh
mvn clean verify
python scripts/demo.py
```

Maven creates `satellite-tools/target/sattools.jar` and `satellite-comms/target/satcomms.jar` alongside the library JARs. The launcher starts a seed process and waits for its port before launching the other peers. It uses 127.0.0.1, five consecutive ports starting at 12345, a 256 MiB heap limit per JVM and a separate output directory per invocation.

The default active window is 15 seconds per process, plus preparation, cooldown and JVM startup. Expect 15 CSV files, five node logs and a summary with nonzero remote deliveries. Counts vary with timing. The script waits for normal shutdown because metrics are exported on exit. On interruption it terminates the child processes it started.

## Compare link models

```sh
python scripts/demo.py --nodes 5 --seconds 30 --visibility synthetic --base-port 15300
python scripts/demo.py --nodes 5 --seconds 60 --visibility orbital --base-port 16300
```

The launcher accepts 3–10 nodes. Full visibility checks message exchange. The synthetic model uses a fixed graph with a connected backbone. Orbital mode can leave all peers isolated in a small constellation or short window. Check the full baseline before interpreting zero remote deliveries. The local demo runs JVMs directly on loopback. It does not recreate the cloud deployment or the network conditions in chapter 4.

## Change a setting

Edit the [protocol template](../satellite-comms/config.properties) or [orbit template](../satellite-comms/config-orbit.properties) before launching. The script copies them under `runs/`, generates the endpoints and sets paths, visibility, run time and a common UTC scheduler epoch for that invocation. Preserve this folder to record the effective settings.

| Setting | Interpretation |
| --- | --- |
| `sample_size` / `sample_fanout` | Peers advertised per sample / peers contacted per round |
| `sample_timeout` | Time between membership rounds in ms |
| `ttl` / `ttl_timeout` | Staleness threshold / check interval in ms. A nonpositive TTL disables expiry. |
| `fanout` / `dissemination_interval` | Forwarding limit / update period in ms. A fanout of −1 floods eligible neighbours. |
| `prepare_time` / `run_time` / `cooldown_time` | Startup, active and drain intervals in seconds |
| `simulation_time_step` / `propagation_time_step` | Scheduler and orbital sample intervals in seconds |
| `synthetic_visibility_connectivity_percentage` | Edge density as a fraction from 0 to 1. Connected mode preserves a chain even at low densities. |

The demo removes `start_time` to use relative preparation. For coordinated direct runs, the application also accepts an explicit ISO-8601 offset time, which invokes its clock synchronization path. `simulation_start_date` independently controls the orbital scheduler.

## Troubleshooting

- **Compilation fails with target 21.** Check `JAVA_HOME` and `mvn -version`. In IntelliJ, open the root POM and select JDK 21 for both project and Maven runner.
- **Babel dependencies fail to resolve.** Check access to the university repository and Maven mirror settings. After connectivity is restored, use `mvn -U clean verify`.
- **Port unavailable.** Choose another consecutive range with `--base-port 23000`.
- **No CSVs.** Inspect `node-PORT.log` inside the run folder. Wait for cooldown and confirm the process can write to the directory.
- **Orekit data missing.** Keep [data/orekit](../data/orekit/) in place. Direct Java commands resolve relative paths from their working directory.

[GitHub Actions](../.github/workflows/verify.yml) runs only via **Actions → Verify research prototype → Run workflow** on Ubuntu and Windows. It verifies the trace, builds both modules, runs the orbit example and starts the local swarm.
