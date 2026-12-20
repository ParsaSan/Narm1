package ir.pgu.erp.client;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class ErpModeTest {
    private ErpClient select(String mode) {
        try (var ctx = new AnnotationConfigApplicationContext()) {
            var props = ctx.getEnvironment().getPropertySources();
            props.remove("systemEnvironment");
            props.remove("systemProperties");
            if (mode != null) props.addFirst(new MapPropertySource("test", Map.of("erp.mode", mode)));
            ctx.register(HttpErpClient.class, MockErpClient.class);
            ctx.refresh();
            return ctx.getBean(ErpClient.class);
        }
    }

    @Test void defaultIsHttp() { assertInstanceOf(HttpErpClient.class, select(null)); }
    @Test void explicitHttp() { assertInstanceOf(HttpErpClient.class, select("http")); }
    @Test void offlineWorkbook() {
        var client = select("mock");
        assertInstanceOf(MockErpClient.class, client);
        var wb = client.fetchWorkbook("demo", "demo");
        assertTrue(wb.lectureHtml().contains("990001001"));
        assertTrue(wb.vahedHtml().contains("**"));
        assertTrue(wb.stdTermHtml().contains("جمع"));
        assertThrows(ErpAuthException.class, () -> client.fetchWorkbook("demo", ""));
    }
}