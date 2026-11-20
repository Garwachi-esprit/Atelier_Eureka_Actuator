package com.awd.job.health;

import com.awd.job.repository.JobRepository;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Custom health indicator (atelier Observabilite).
 * Appears in /actuator/health as the component "jobCatalog" (class name without "HealthIndicator").
 * UP   : the job catalog can be read, with the number of offers in the details.
 * DOWN : the catalog cannot be read (e.g. MySQL is stopped), with the error in the details.
 * With eureka.client.healthcheck.enabled=true, a DOWN here makes the JOB instance DOWN in Eureka.
 */
@Component
public class JobCatalogHealthIndicator implements HealthIndicator {

    private final JobRepository jobRepository;

    public JobCatalogHealthIndicator(JobRepository jobRepository) {
        this.jobRepository = jobRepository;
    }

    @Override
    public Health health() {
        try {
            long count = jobRepository.count();
            return Health.up()
                    .withDetail("offers", count)
                    .build();
        } catch (Exception e) {
            return Health.down()
                    .withDetail("error", e.getClass().getSimpleName() + ": " + e.getMessage())
                    .build();
        }
    }
}
