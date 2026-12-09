package vn.bluemoon.resident;

import jakarta.servlet.http.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.*;
import org.springframework.web.servlet.config.annotation.*;
import vn.bluemoon.resident.api.ApartmentAccess;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ApartmentWebConfiguration implements WebMvcConfigurer {
    private final ApartmentAccess access;
    public ApartmentWebConfiguration(ApartmentAccess access) { this.access = access; }
    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) {
                if (request.getMethod().equals("GET") || request.getMethod().equals("HEAD")) access.requireRead(); else access.requireWrite();
                return true;
            }
        }).addPathPatterns("/api/apartments", "/api/apartments/**",
                "/api/households", "/api/households/**",
                "/api/residents", "/api/residents/**",
                "/api/residence-records", "/api/residence-records/**",
                "/api/resident-changes", "/api/resident-changes/**");
    }
}
