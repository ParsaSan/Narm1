package ir.pgu.report;

import ir.pgu.common.exception.GlobalExceptionHandler;
import ir.pgu.report.controller.ReportController;
import ir.pgu.report.service.ReportService;
import ir.pgu.user.model.Role;
import ir.pgu.user.model.User;
import org.junit.jupiter.api.*;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReportAuthorizationTest {
    @Configuration
    @EnableMethodSecurity
    static class MethodConfig {}

    private final AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    private final ReportService service = mock(ReportService.class);
    private MockMvc mvc;

    @BeforeEach void setup() {
        context.register(MethodConfig.class, ReportController.class);
        context.registerBean(ReportService.class, () -> service);
        context.refresh();
        mvc = MockMvcBuilders.standaloneSetup(context.getBean(ReportController.class))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    private User login(Role role) {
        User user = new User();
        user.setId(1L);
        user.setRole(role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
        return user;
    }

    @AfterEach void cleanup() {
        SecurityContextHolder.clearContext();
        context.close();
    }

    @Test void studentCannotReadReports() throws Exception {
        login(Role.STUDENT);
        mvc.perform(get("/api/admin/reports")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        verifyNoInteractions(service);
    }

    @Test void studentCannotResolveReports() throws Exception {
        login(Role.STUDENT);
        mvc.perform(patch("/api/admin/reports/3").contentType("application/json")
                .content("{\"action\":\"REJECT\"}")).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test void adminCanListReports() throws Exception {
        User admin = login(Role.ADMIN);
        mvc.perform(get("/api/admin/reports")).andExpect(status().isOk());
        verify(service).getReports(null, admin);
    }
}
