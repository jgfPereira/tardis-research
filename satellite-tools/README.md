# Satellite Tools

Java 21 library for orbital propagation, constellation generation and inter-satellite visibility. [Satellite Comms](../satellite-comms/README.md) uses it through a normal Maven dependency. The standalone executable runs a Keplerian example.

## Run one trajectory

From the repository root, build this module and enter its working directory.

```sh
mvn -pl satellite-tools clean verify
cd satellite-tools
java -jar target/sattools.jar config.properties
```

The [configuration](config.properties) starts on 1 January 2025 with a semi-major axis of 7,000 km, eccentricity 0.01 and inclination 45°. It produces `target/orbit_data.csv` with 401 Cartesian samples at 10-second intervals from 0 to 4,000 seconds inclusive. Coordinates are in metres. The checked-in [sample CSV](orbit_data.csv) remains available for interpolation examples.

To explore the generated orbit interactively, run these additional commands from this module with a Python virtual environment active.

```sh
python -m pip install pandas plotly
cd target
python ../visualize.py
```

## Code map

- [Entry points](src/main/java/pt/unl/fct/di/novasys/main/) load configuration and run the propagation examples.
- [Orbit propagation](src/main/java/pt/unl/fct/di/novasys/orbit_propagation/) includes Keplerian, SGP, DSST, Runge–Kutta, Adams and other implementations with distinct input requirements.
- [Constellation](src/main/java/pt/unl/fct/di/novasys/constellation/) maps satellites to initial orbital states.
- [Visibility](src/main/java/pt/unl/fct/di/novasys/visibility/) contains the physical checks and a deterministic synthetic alternative.
- [Shared Orekit data](../data/orekit/) supplies geophysical reference files. Preserve the directory structure.

[Visibility tests](src/test/java/pt/unl/fct/di/novasys/VisibilityTest.java) · [Architecture](../docs/architecture.md) · [Repository](../README.md)
