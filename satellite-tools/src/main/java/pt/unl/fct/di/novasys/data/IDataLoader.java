package pt.unl.fct.di.novasys.data;

/**
 * Strategy interface for loading geophysical and auxiliary data required by the Orekit
 * propagation engine before any orbit computation can take place.
 *
 * <p>Implementations register data providers (e.g. Earth gravity field coefficients,
 * leap-second tables, IERS conventions) with the Orekit
 * {@link org.orekit.data.DataProvidersManager}.  At least one implementation must be
 * invoked once per JVM session before any propagator is constructed.
 *
 * @see DirectoryDataLoader
 */
public interface IDataLoader {

    /**
     * Loads all required auxiliary data and registers the corresponding data provider
     * with the default Orekit {@link org.orekit.data.DataContext}.
     *
     * <p>Calling this method multiple times is safe but redundant once registration has
     * succeeded.
     *
     * @throws RuntimeException if the data source is unavailable or the provider
     *                          registration fails
     */
    void loadData();
}