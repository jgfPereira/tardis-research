# Source revisions, changes and credits

[Overview](../README.md) · [Research contributions](../research/README.md) · [Implementation diff](implementation.patch)

## Source revisions

The two modules are source snapshots from the NOVA FCT GitLab projects. Each link points to the exact imported revision. The original Git history stays on GitLab. Both projects continued to evolve after the dissertation, so these revisions should not be treated as the precise binaries used in 2025.

| Module | GitLab revision | Main Java files |
| --- | --- | ---: |
| [satellite-comms](https://codelab.fct.unl.pt/di/research/tardis/wp6/babel-swarm/satellites-use-case/satellite-comms) | [d2690ceb90de6bb73fccea9c9ce5735cafd8fd5e](https://codelab.fct.unl.pt/di/research/tardis/wp6/babel-swarm/satellites-use-case/satellite-comms/-/tree/d2690ceb90de6bb73fccea9c9ce5735cafd8fd5e) | 57 |
| [satellite-tools](https://codelab.fct.unl.pt/di/research/tardis/wp6/babel-swarm/satellites-use-case/satellite-tools) | [63c2d7a23db0ac8677ee461dce60f79f9d2378e2](https://codelab.fct.unl.pt/di/research/tardis/wp6/babel-swarm/satellites-use-case/satellite-tools/-/tree/63c2d7a23db0ac8677ee461dce60f79f9d2378e2) | 44 |

SHA-256 of the GitLab ZIP downloads, in table order. Regenerated archives can differ at the container level. Use the commit IDs for source identity.

```text
d544eb6d058271dd278ca5d99c8d031eab999984b60abbc06b9a1e4ea4c25227  satellite-comms-main.zip
be4ef0273b35f31c017bff40b18eac734543a90f655b9baa9e56e9a3ccb5fcad  satellite-tools-main.zip
```

## Adaptations for this repository

- A parent POM builds both original module coordinates in dependency order. The build pins the Babel stack, omits the unused Cassandra driver, packages runnable JARs and selects the Keplerian example for the tools entry point. Local configuration uses one shared copy of the two identical geophysical data trees.
- The [implementation diff](implementation.patch) records all edits to imported Java and Python logic. The application accepts an omitted start time and uses its existing preparation timer. Membership passes the scheduler epoch and step to the channel. The state analyser uses a deterministic tie-break and reports the peak and last observed convergence separately. The Java protocol algorithms are otherwise unchanged.
- JUnit tests replace sample tests. The loopback launcher, trace checker, root documentation and manual workflow are additions. The [original experiment configuration](../evaluation/original-config/) is preserved separately from the local defaults.
- The [trace archives](../evaluation/data/trace-170/) preserve the original CSV bytes. The [reference reports](../evaluation/reference/) are unchanged. Generated plots, the prebuilt historical JAR, site-specific Maven settings and GitLab pipelines are omitted. The original cluster shell scripts are isolated under [legacy](../evaluation/legacy/).
- The [thesis](../research/thesis.pdf) and [defence slides](../research/defence-slides.pdf) are the supplied PDFs. Documentation figures reproduce thesis Figures 3.1, 3.2 and 4.1–4.6. The original project architecture artwork is also retained in [assets](../satellite-comms/assets/).

## Rights and credits

The original MIT software notices are preserved at the [root](../LICENSE) and in [Satellite Comms](../satellite-comms/LICENSE) and [Satellite Tools](../satellite-tools/LICENSE). They credit the Computer Systems Group, NOVA LINCS, NOVA FCT and João Gonçalo Freitas Pereira.

**Funding clarification.** The dissertation acknowledgements and [European Commission project record](https://cordis.europa.eu/project/id/101093006) identify TaRDIS as Horizon Europe grant **101093006**. The original software notices contain a different programme and grant number. They have been retained verbatim for attribution.

The dissertation carries its own copyright notice for João Gonçalo Freitas Pereira, NOVA School of Science and Technology and NOVA University Lisbon. See its copyright page for the conditions on copying and attribution. The academic PDFs, reproduced figures, scientific input data and third-party material retain their respective terms. The software licence does not relicense those materials.

The shared [Orekit data](../data/orekit/) contains ephemerides, Earth orientation, gravity, time and space-weather inputs from the source projects. The included update script carries a CS GROUP copyright notice and [Apache 2.0 terms](../data/Apache-2.0.txt). It is never invoked by the build. Retain the supplied dataset when comparing runs.

For scholarly use, cite the dissertation via [CITATION.cff](../CITATION.cff) and identify the software revision, configuration and dataset used.
