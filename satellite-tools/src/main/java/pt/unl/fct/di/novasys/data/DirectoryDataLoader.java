package pt.unl.fct.di.novasys.data;

import org.orekit.data.DataContext;
import org.orekit.data.DataProvidersManager;
import org.orekit.data.DirectoryCrawler;

import java.io.File;

/**
 * {@link IDataLoader} that crawls a local directory and registers all files found in it
 * as Orekit auxiliary data (Earth gravity fields, IERS tables, solar activity indices,
 * leap-second data, etc.).
 *
 * <p>The directory must exist and be readable; if it does not the application is
 * terminated with a descriptive error message.  Typical usage is to point this loader
 * at the {@code geophysical-data/} folder bundled with each orbit-propagation run, which
 * is controlled by the {@code geophysical_data_path} property.
 *
 * <p>Internally this implementation wraps Orekit's {@link org.orekit.data.DirectoryCrawler}
 * and registers it with the default {@link org.orekit.data.DataProvidersManager}.
 */
public class DirectoryDataLoader implements IDataLoader {
    private final String filePath;

    /**
     * Constructs a loader that will crawl the specified filesystem directory.
     *
     * @param filePath path to the directory containing Orekit auxiliary data files;
     *                 relative paths are resolved against the JVM working directory
     */
    public DirectoryDataLoader(String filePath) {
        this.filePath = filePath;
    }

    /**
     * Returns the directory path this loader was configured with.
     *
     * @return filesystem path to the geophysical-data directory
     */
    public String getFilePath() {
        return filePath;
    }

    /**
     * Registers the configured directory as an Orekit data provider.
     *
     * <p>The method validates that the path exists and is a directory, then wraps it in a
     * {@link org.orekit.data.DirectoryCrawler} and adds it to the default
     * {@link org.orekit.data.DataProvidersManager}.  The process exits with code&nbsp;1 if
     * the path is invalid.
     */
    @Override
    public void loadData() {
        final File data = new File(filePath);
        if (!data.exists() || !data.isDirectory()) {
            System.err.println("Error: The specified geophysical data path is invalid or does not exist: " + filePath);
            System.exit(1);
        }
        DataProvidersManager manager = DataContext.getDefault().getDataProvidersManager();
        manager.addProvider(new DirectoryCrawler(data));
    }

    @Override
    public String toString() {
        return "DirectoryDataLoader{" +
               "filePath='" + filePath + '\'' +
               '}';
    }
}