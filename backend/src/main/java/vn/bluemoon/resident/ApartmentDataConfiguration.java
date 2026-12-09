package vn.bluemoon.resident;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.repository.ApartmentRepository;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "bluemoon.apartments.data-enabled", havingValue = "true")
@EntityScan(basePackageClasses = Apartment.class)
@EnableJpaRepositories(basePackageClasses = ApartmentRepository.class)
public class ApartmentDataConfiguration {
    @Bean @Profile("apartments")
    static BeanFactoryPostProcessor requireSprintOneMigrations() {
        return factory -> {
            if (!new ClassPathResource("db/migration/V2__account_registration.sql").exists()
                    || !new ClassPathResource("db/migration/V3__account_security.sql").exists())
                throw new IllegalStateException("Integrate reviewed Sprint 1 V2/V3 before enabling apartments. No migration was started.");
        };
    }
}
