package pt.unl.fct.di.novasys.scheduler;

import org.hipparchus.geometry.euclidean.threed.Vector3D;
import org.quartz.*;
import pt.unl.fct.di.novasys.links.manager.SatelliteLinksManager;
import pt.unl.fct.di.novasys.network.data.Host;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Properties;

public class UpdateRestrictionsScheduler {
    public static final String JOB_NAME_PREFIX = "update_restrictions_job_";
    public static final String ORBIT_DATA_KEY = "orbit_data";
    public static final String CURRENT_INDEX_KEY = "current_index";
    public static final String SATELLITE_LINKS_MANAGER_KEY = "satellite_links_manager";
    public static final String HOST_KEY = "host";
    public static final String ORBIT_PROPERTIES_KEY = "orbit_properties";
    private static final int INITIAL_INDEX = 0;
    private final Scheduler scheduler;
    private final JobDetail job;
    private final Trigger trigger;

    public UpdateRestrictionsScheduler(Scheduler scheduler, String initialDate, int timeStep, List<Vector3D> orbitData,
                                       SatelliteLinksManager satelliteLinksManager, Host host, Properties orbitProperties) {
        this.scheduler = scheduler;
        final Instant initialInstant = Instant.parse(initialDate);
        final Date startDate = Date.from(initialInstant);
        final JobDataMap jobDataMap = new JobDataMap();
        jobDataMap.put(ORBIT_DATA_KEY, orbitData);
        jobDataMap.put(CURRENT_INDEX_KEY, INITIAL_INDEX);
        jobDataMap.put(SATELLITE_LINKS_MANAGER_KEY, satelliteLinksManager);
        jobDataMap.put(HOST_KEY, host);
        jobDataMap.put(ORBIT_PROPERTIES_KEY, orbitProperties);

        job = JobBuilder.newJob(UpdateRestrictionsJob.class)
                .withIdentity(getFullJobName(host.toString()))
                .usingJobData(jobDataMap)
                .build();

        trigger = TriggerBuilder.newTrigger()
                .startAt(startDate)
                .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                        .withIntervalInSeconds(timeStep)
                        .repeatForever())
                .build();
    }

    public static String getFullJobName(String suffix) {
        return JOB_NAME_PREFIX + suffix;
    }

    public void schedule() {
        try {
            scheduler.scheduleJob(job, trigger);
        } catch (SchedulerException e) {
            throw new RuntimeException(e);
        }
    }
}