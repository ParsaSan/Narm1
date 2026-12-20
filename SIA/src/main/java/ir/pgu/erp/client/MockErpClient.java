package ir.pgu.erp.client;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Component
@ConditionalOnProperty(name = "erp.mode", havingValue = "mock")
public class MockErpClient implements ErpClient {
    private final ErpWorkbook sample = new ErpWorkbook(
            load("term_courses.html"), load("tab-Vahed.html"), load("tab-StdTerm.html"));

    @Override
    public ErpWorkbook fetchWorkbook(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new ErpAuthException("Demo credentials must be nonempty");
        }
        return sample;
    }

    private static String load(String name) {
        try {
            String html = new ClassPathResource("erp-mock/" + name)
                    .getContentAsString(StandardCharsets.UTF_8);
            if (html.isBlank()) throw new IllegalStateException("Empty demo file: " + name);
            return html;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read ERP demo file: " + name, e);
        }
    }
}