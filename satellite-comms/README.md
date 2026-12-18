# Satellite Comms

One JVM represents one satellite. The [entry point](src/main/java/pt/unl/fct/di/novasys/Main.java) loads the configuration, initializes Orekit, registers a restricted TCP channel and starts three Babel protocols.

| Component | Responsibility |
| --- | --- |
| [Membership](src/main/java/pt/unl/fct/di/novasys/protocols/membership/) | Track active and pending peers, sample neighbours and emit changes |
| [Dissemination](src/main/java/pt/unl/fct/di/novasys/protocols/dissemination/) | Forward the first copy of each UUID over the current local view |
| [Application](src/main/java/pt/unl/fct/di/novasys/protocols/app/) | Generate updates, maintain per-slot state and control the experiment lifecycle |
| [Link management](src/main/java/pt/unl/fct/di/novasys/links/) | Apply visibility constraints to the transport and update simulated positions |

## Run a local swarm

From the repository root, include the [tools module](../satellite-tools/README.md) in the Maven reactor with `-am`.

```sh
mvn -pl satellite-comms -am clean verify
python scripts/demo.py --nodes 5 --visibility synthetic
```

The [launcher](../scripts/demo.py) prepares [protocol settings](config.properties), [orbital settings](config-orbit.properties) and a [host list](hosts.json) in a new run directory. To debug a single instance after building, change to `satellite-comms` and run the following command.

```sh
java -jar target/satcomms.jar address=127.0.0.1 port=12345
```

A second process can join from another terminal in the same directory with `java -jar target/satcomms.jar address=127.0.0.1 port=12346 contact=127.0.0.1:12345`. Start it during the first process's active window. Direct runs reuse `target/metrics` and can replace earlier files for the same endpoint.

[Protocol tests](src/test/java/pt/unl/fct/di/novasys/ProtocolTest.java) · [Timing and settings](../docs/reproduction.md) · [Repository](../README.md)
