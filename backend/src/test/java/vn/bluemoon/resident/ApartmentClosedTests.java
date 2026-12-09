package vn.bluemoon.resident;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import vn.bluemoon.resident.controller.HouseholdController;
import vn.bluemoon.resident.controller.ResidenceController;
import vn.bluemoon.resident.controller.ResidentChangeController;
import static org.junit.jupiter.api.Assertions.*;

class ApartmentClosedTests {
    @Test void householdControllerIsNotRegisteredByDefault() {
        new ApplicationContextRunner().withUserConfiguration(HouseholdController.class)
                .run(context -> assertThrows(NoSuchBeanDefinitionException.class,
                        () -> context.getBean(HouseholdController.class)));
    }

    @Test void enablingWebWithoutRealAdapterFailsClosed() {
        new ApplicationContextRunner().withUserConfiguration(ApartmentWebConfiguration.class)
                .withPropertyValues("bluemoon.apartments.api-enabled=true")
                .run(context -> assertNotNull(context.getStartupFailure()));
    }

    @Test void residenceAndChangesAreNotRegisteredByDefault() {
        new ApplicationContextRunner().withUserConfiguration(ResidenceController.class, ResidentChangeController.class)
                .run(context -> {
                    assertFalse(context.containsBean("residenceController"));
                    assertFalse(context.containsBean("residentChangeController"));
                });
    }

}
