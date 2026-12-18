# Research contributions

**A Decentralized Membership Service for Environments with Dynamic Links**  
João Gonçalo Freitas Pereira · NOVA University Lisbon · MSc in Computer Science and Engineering  
Adviser · João Carlos Antunes Leitão

[Dissertation (PDF)](thesis.pdf) · [Defence slides (PDF)](defence-slides.pdf) · [Citation metadata](../CITATION.cff)

The research ran from September 2024 to December 2025. The dissertation cover dates the manuscript to September 2025. The defence took place in December. I worked with GMV and other TaRDIS partners through regular requirements and technical reviews as a NOVA FCT master's researcher.

## What I contributed

The four contributions below follow `1.5 of the dissertation, pp. 3–4. The distinction between the prototype and the experiment infrastructure matters when interpreting the results.

| Contribution | Design decision | Where to inspect it |
| --- | --- | --- |
| Decentralized membership | Maintain a local view from connection events and neighbour samples. Keep attempted connections separate from established peers. | [Membership protocol](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/protocols/membership/GossipOpportunisticMembership.java) |
| Visibility model | Couple propagated orbital state to line of sight, radio and antenna constraints. Apply the result below the peer discovery protocol. | [Visibility calculator](../satellite-tools/src/main/java/pt/unl/fct/di/novasys/visibility/VisibilityCalculator.java) and [restricted TCP channel](../satellite-comms/src/main/java/pt/unl/fct/di/novasys/links/channels/RestrictedTCPChannel.java) |
| Experimental evaluation | Hold communication settings constant, change the swarm size and compute six metrics from offline logs. | [Evaluation guide](../docs/evaluation.md) and [analysis scripts](../evaluation/scripts/) |
| Experiment orchestration | Describe deployments in YAML and automate container placement, execution, network conditions, collection and teardown in Go. | Thesis ``3.6 and 4.2. The separate orchestrator source is outside the two GitLab projects. |

## Where the prototype fits in TaRDIS

![Partner integration showing PTB-FLA above Nimbus, membership and the visibility model.](../docs/figures/integration.png)

*Figure 3.2, thesis p. 57. The diagram shows the wider use case.*

The membership and visibility layers supply connectivity information to the larger system. Nimbus provides the distributed data layer. PTB-FLA coordinates the application workload and can drive simulation steps through the integration interface. The local example exercises a Java dissemination workload. Running it requires neither partner component.

The deployment tool supported multiple machines, round-robin container placement, Docker Swarm and Linux traffic control. Its capabilities included rate limiting with TBF and network impairments with netem. The reported experiments ran on a single cloud VM. Tool capabilities alone do not establish which impairments were enabled for an individual run.

## Reading guide

| Question | Dissertation | Defence PDF pages |
| --- | --- | --- |
| What problem motivated the work? | Chapter 1 | 17–20 |
| How do orbit changes affect TCP and membership? | ``3.3–3.4 | 35–59 |
| What did partner applications consume? | `3.5 | 60 |
| How were the experiments designed? | ``4.2–4.4 | 64–72 |
| What changed at the largest scale? | ``4.5–4.6 and chapter 5 | 74–84 |

The slides retain the original presentation overlays. The page numbers above refer to PDF pages.

[Back to the repository](../README.md)
