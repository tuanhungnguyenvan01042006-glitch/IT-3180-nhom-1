package vn.bluemoon.resident.service;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ResidentTimeConfiguration {
    @Bean public Clock residentClock() { return Clock.system(ZoneId.of("Asia/Ho_Chi_Minh")); }
}
