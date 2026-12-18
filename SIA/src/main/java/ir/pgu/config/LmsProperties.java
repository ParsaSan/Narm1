package ir.pgu.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "lms")
public class LmsProperties {
    /**
     * آدرس پایه مودل دانشگاه (مثلاً https://lms.pgu.ac.ir)
     */
    private String baseUrl = "https://lms.pgu.ac.ir";

    /**
     * نام سرویس استاندارد وب‌سرویس مودل
     */
    private String serviceName = "moodle_mobile_app";

    /**
     * در صورت true بودن، از کلاینت ماک استفاده می‌شود
     */
    private boolean mock = false;
}