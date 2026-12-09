package vn.bluemoon.resident;

import java.net.URI;
import java.net.http.*;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.web.context.request.*;
import vn.bluemoon.resident.api.*;
import vn.bluemoon.resident.service.ApartmentException;

/** Test-only authorization fixture. Never packaged as a production adapter. */
@TestConfiguration(proxyBeanMethods = false)
public class ApartmentTestSupport {
    @Bean org.springframework.web.servlet.function.RouterFunction<org.springframework.web.servlet.function.ServerResponse> csrfFixture() {
        return org.springframework.web.servlet.function.RouterFunctions.route().GET("/api/auth/csrf", request ->
                org.springframework.web.servlet.function.ServerResponse.ok().body(java.util.Map.of("token","fixture-csrf","headerName","X-CSRF-TOKEN"))).build();
    }
    public static final Set<Long> REFERENCED = ConcurrentHashMap.newKeySet();
    @Bean ApartmentUsageGuard testUsage() { return REFERENCED::contains; }
    @Bean ApartmentAccess testAccess() {
        return new ApartmentAccess() {
            private void require(boolean write) {
                var attrs = (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
                String mode = attrs.getRequest().getHeader("X-Test-Access");
                if (mode == null) throw new ApartmentException(HttpStatus.UNAUTHORIZED,"UNAUTHENTICATED","Cần đăng nhập.");
                if (!mode.equals("write") && (!mode.equals("read") || write))
                    throw new ApartmentException(HttpStatus.FORBIDDEN,"ACCESS_DENIED","Không có quyền.");
                if (write && !"fixture-csrf".equals(attrs.getRequest().getHeader("X-CSRF-TOKEN")))
                    throw new ApartmentException(HttpStatus.FORBIDDEN,"ACCESS_DENIED","Thiếu CSRF token kiểm thử.");
            }
            @Override public void requireRead() { require(false); }
            @Override public void requireWrite() { require(true); }
        };
    }
    static HttpResponse<String> send(int port,String method,String path,String body,String access) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (access != null) builder.header("X-Test-Access",access);
        if (!method.equals("GET")) builder.header("X-CSRF-TOKEN","fixture-csrf");
        if (body != null) builder.header("Content-Type","application/json");
        return HttpClient.newHttpClient().send(builder.method(method,body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }
}
