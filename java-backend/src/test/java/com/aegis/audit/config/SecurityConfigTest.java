package com.aegis.audit.config;

import com.aegis.audit.controller.HealthController;
import com.aegis.audit.filter.JwtAuthenticationFilter;
import com.aegis.audit.filter.RequestIdFilter;
import com.aegis.audit.utils.JwtUtil;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = HealthController.class)
@Import(SecurityConfig.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FilterChainProxy springSecurityFilterChain;

    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    void securityFilterChainBuildsAndOrdersRequestIdBeforeJwt() {
        List<Filter> filters = springSecurityFilterChain.getFilterChains().get(0).getFilters();
        int requestIdIndex = -1;
        int jwtIndex = -1;
        for (int i = 0; i < filters.size(); i++) {
            if (filters.get(i) instanceof RequestIdFilter) {
                requestIdIndex = i;
            } else if (filters.get(i) instanceof JwtAuthenticationFilter) {
                jwtIndex = i;
            }
        }
        assertTrue(requestIdIndex >= 0, "RequestIdFilter should be registered in security filter chain");
        assertTrue(jwtIndex >= 0, "JwtAuthenticationFilter should be registered in security filter chain");
        assertTrue(requestIdIndex < jwtIndex, "RequestIdFilter must run before JwtAuthenticationFilter");
    }

    @Test
    void permitsHealthEndpointAndEchoesInboundRequestId() throws Exception {
        mockMvc.perform(get("/api/health").header("X-Request-Id", "req-health-1"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", "req-health-1"))
                .andExpect(jsonPath("$.code").value(200));
    }

    @Test
    void generatesRequestIdWhenHeaderMissing() throws Exception {
        String requestId = mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getHeader("X-Request-Id");
        assertNotNull(requestId);
        assertEquals(requestId, java.util.UUID.fromString(requestId).toString());
    }

    @Test
    void blocksAnonymousPasswordResetEndpoint() throws Exception {
        mockMvc.perform(post("/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"newPassword\":\"NewPass#123\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void forbiddenResponseCarriesCorsHeaderForAllowedOrigin() throws Exception {
        mockMvc.perform(get("/api/dashboard/stats").header("Origin", "http://127.0.0.1:3003"))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://127.0.0.1:3003"));
    }

    @Test
    void corsHeaderAbsentForUntrustedOrigin() throws Exception {
        mockMvc.perform(get("/api/health").header("Origin", "http://evil.example"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}