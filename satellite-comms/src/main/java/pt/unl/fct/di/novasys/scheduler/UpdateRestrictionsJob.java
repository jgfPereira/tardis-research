package pt.unl.fct.di.novasys.scheduler;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.quartz.*;
import pt.unl.fct.di.novasys.links.manager.SatelliteLinksManager;
import pt.unl.fct.di.novasys.network.data.Host;
import pt.unl.fct.di.novasys.orbit_propagation.RungeKuttaOrbitPropagation;
import pt.unl.fct.di.novasys.utils.PropertiesLoader;

import java.util.List;
import java.util.Properties;

@PersistJobDataAfterExecution
@DisallowConcurrentExecution
public class UpdateRestrictionsJob implements Job {
    private static final Logger LOGGER = LogManager.getLogger(UpdateRestrictionsJob.class);

    @Override
    public void execute(JobExecutionContext jobExecutionContext) throws JobExecutionException {
        final JobDataMap jobDataMap = jobExecutionContext.getJobDetail().getJobDataMap();
        List<Vector3D> orbitData = (List<Vector3D>) jobDataMap.get(UpdateRestrictionsScheduler.ORBIT_DATA_KEY);
        int currentIndex = jobDataMap.getInt(UpdateRestrictionsScheduler.CURRENT_INDEX_KEY);
        final SatelliteLinksManager satelliteLinksManager = (SatelliteLinksManager) jobDataMap.get(UpdateRestrictionsScheduler.SATELLITE_LINKS_MANAGER_KEY);
        final Host host = (Host) jobDataMap.get(UpdateRestrictionsScheduler.HOST_KEY);
        final Properties orbitProperties = (Properties) jobDataMap.get(UpdateRestrictionsScheduler.ORBIT_PROPERTIES_KEY);

        satelliteLinksManager.newTimeslot(host);
        if (currentIndex >= orbitData.size()) {
            final Vector3D lastOrbitData = orbitData.get(orbitData.size() - 1);
            orbitData = repropagateOrbit(orbitProperties, lastOrbitData);
            currentIndex = 0;

            jobDataMap.put(UpdateRestrictionsScheduler.ORBIT_DATA_KEY, orbitData);
        }

        final Vector3D currentOrbitData = orbitData.get(currentIndex);
        satelliteLinksManager.updatePosition(host, currentOrbitData);
        jobDataMap.put(UpdateRestrictionsScheduler.CURRENT_INDEX_KEY, currentIndex + 1);
        LOGGER.debug("Executed update restrictions job on thread  {}", Thread.currentThread().getName());
    }

    private void stopJob(JobExecutionContext jobExecutionContext) {
        try {
            final Scheduler scheduler = jobExecutionContext.getScheduler();
            scheduler.deleteJob(jobExecutionContext.getJobDetail().getKey());
        } catch (SchedulerException e) {
            e.printStackTrace();
        }
    }

    private List<Vector3D> repropagateOrbit(Properties orbitProperties, Vector3D lastOrbitData) {
        final Properties props = PropertiesLoader.overwritePosition(orbitProperties,
                lastOrbitData.getX(), lastOrbitData.getY(), lastOrbitData.getZ());
        return new RungeKuttaOrbitPropagation(props).propagateOrbit();
    }
}