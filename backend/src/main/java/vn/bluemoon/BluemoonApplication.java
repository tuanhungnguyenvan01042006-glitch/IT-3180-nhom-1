package vn.bluemoon;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EntityScan(basePackages = {"vn.bluemoon.account", "vn.bluemoon.fee", "vn.bluemoon.payment", "vn.bluemoon.reporting"})
@EnableJpaRepositories(basePackages = {"vn.bluemoon.account", "vn.bluemoon.fee", "vn.bluemoon.payment", "vn.bluemoon.reporting"})
public class BluemoonApplication {

	public static void main(String[] args) {
		SpringApplication.run(BluemoonApplication.class, args);
	}

}
