# From orbital motion to a neighbour event

[Overview](../README.md) · [Local experiments](reproduction.md) · [Evaluation](evaluation.md)

Each process runs one satellite. Java and Babel handle protocol events, Netty carries the TCP traffic, and the orbital model decides which connections the channel can admit. Every process has the same host catalogue. Each learns its own active membership.

![Local protocol stacks from the application down to the orbital tools.](figures/architecture.png)

*Dissertation, Figure 3.1. The repeated stack is the unit of deployment.*

## Three different views of a peer

| View | Question | Owner |
| --- | --- | --- |
| Constellation | Which simulated satellite corresponds to this endpoint? | [HostsConfigParser](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/links/manager/parser/HostsConfigParser.java) and [SatelliteLinksManager](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/links/manager/SatelliteLinksManager.java) |
| Possible link | Can the two endpoints communicate at this step? | [VisibilityCalculator](../satellite-tools/src/main/java/pt/unl/fct/di/novasys/visibility/VisibilityCalculator.java) and [RestrictedTCPChannel](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/links/channels/RestrictedTCPChannel.java) |
| Local membership | Which peers have usable connections here? | [GossipOpportunisticMembership](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/protocols/membership/GossipOpportunisticMembership.java) |

Hosts are sorted lexicographically after deduplication and inclusion of the local endpoint. The index determines the satellite assignment. Supply the same complete list everywhere. A missing endpoint can shift indices and give two processes different orbital identities for the same peer.

## What happens when A learns about C?

```mermaid
sequenceDiagram
    participant B as Neighbour B
    participant A as Membership A
    participant L as Channel A
    participant C as Peer C
    participant D as Dissemination A
    B->>A: Sample containing C
    A->>L: Request connection if C is new
    alt Link allowed and connection succeeds
        L->>C: Open TCP connection
        C-->>L: Accept
        L-->>A: Outbound connection up
        A-->>D: NeighborUp(C)
        D->>L: Forward eligible updates
    else No usable link
        Note over A,L: C stays outside the active view
    end
    opt Established link later becomes unavailable
        L-->>A: Link or connection down
        A-->>D: NeighborDown(C)
    end
```

A contact node helps new peers enter the swarm. It has no special role in forwarding subsequent updates. A pending set prevents duplicate attempts. An inbound connection can trigger a reciprocal attempt. The membership protocol also reacts to changes in the set of possible links. When enabled, a periodic TTL check removes stale entries.

## Link model and time

The links manager constructs a constellation from the host list and orbit configuration. In orbital mode it tests Earth occlusion, the elevation mask, relative Doppler shift, antenna coverage in both directions and the signal-to-noise threshold. This implements an admission decision. Detailed RF waveforms and packet-level propagation delays are outside that calculation.

| Mode | Admission rule | Useful for |
| --- | --- | --- |
| Full | Bypass geometric restrictions on operational peers | Checking protocol behaviour and CSV export |
| Synthetic | One seeded, undirected graph shared by the replicas | Studying multi-hop paths with fixed links |
| Orbital | Evaluate link feasibility from propagated states | Observing contact windows and partitions |

The synthetic graph uses a fixed seed and can insert a chain to guarantee connectivity. Its edge set stays fixed during the run. In dynamic mode the [scheduler](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/scheduler/UpdateRestrictionsScheduler.java) advances the orbit samples. Manual mode exposes an external stepping interface for integrations. The demo drives dynamic mode.

Three time settings serve different purposes. `propagation_time_step` sets the spacing between orbital samples. `simulation_time_step` sets the wall-clock interval between scheduler updates. `dissemination_interval` sets the application send period in milliseconds. Changing only the second setting changes the rate at which simulated orbital time passes.

## Following one update

1. [DisseminationApp](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/protocols/app/DisseminationApp.java) serializes a position estimate and assigns a UUID.
2. [EpidemicDissemination](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/protocols/dissemination/EpidemicDissemination.java) processes the source's own update at hop zero. A node delivers only the first copy of each UUID. It increments the hop count before forwarding to eligible neighbours, excluding itself and the previous hop.
3. [SwarmData](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/protocols/app/state/SwarmData.java) associates received states with the current timeslot. The application estimates the sender's current position and logs its distance from the received position.
4. [MetricsCollector](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/protocols/metrics/MetricsCollector.java) exports three event families at shutdown. The local delivery in step 2 explains why the [remote delivery count](../evaluation/README.md) needs a distinct filter.

The application uses a simplified position model for its payload. The channel uses propagated states for reachability. Position error measures freshness under the application model. It cannot establish the accuracy of the Orekit orbit solution against real spacecraft telemetry.
