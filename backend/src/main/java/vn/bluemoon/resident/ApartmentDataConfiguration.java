package vn.bluemoon.resident;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.repository.ApartmentRepository;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "bluemoon.apartments.data-enabled", havingValue = "true")
@EntityScan(basePackageClasses = Apartment.class)
@EnableJpaRepositories(basePackageClasses = ApartmentRepository.class)
public class ApartmentDataConfiguration {
}
