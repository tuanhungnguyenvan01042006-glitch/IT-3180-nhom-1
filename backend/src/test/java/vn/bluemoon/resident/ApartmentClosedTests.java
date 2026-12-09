package vn.bluemoon.resident;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import vn.bluemoon.resident.controller.HouseholdController;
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

    @Test void runtimeProfileRequiresActualSprintOneMigrationsBeforeDatabaseWork() {
        new ApplicationContextRunner().withUserConfiguration(ApartmentDataConfiguration.class)
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("apartments"))
                .withPropertyValues("bluemoon.apartments.data-enabled=true")
                .run(context -> {
                    assertNotNull(context.getStartupFailure());
                    Throwable cause = context.getStartupFailure();
                    while (cause.getCause() != null) cause = cause.getCause();
                    assertTrue(cause.getMessage().contains("Integrate reviewed Sprint 1 V2/V3"));
                });
    }
}
