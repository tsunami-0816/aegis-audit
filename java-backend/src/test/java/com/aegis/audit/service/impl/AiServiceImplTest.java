package com.aegis.audit.service.impl;

import com.aegis.audit.dto.AiAuditResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AiServiceImplTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void sendsMdcRequestIdAsOutboundHeaderWhenArgumentMissing() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        AiServiceImpl service = new AiServiceImpl(restTemplate, new ObjectMapper());
        ReflectionTestUtils.setField(service, "aiServiceUrl", "http://localhost:8000");

        server.expect(requestTo("http://localhost:8000/api/ai/text-audit"))
                .andExpect(header("X-Request-Id", "req-mdc-1"))
                .andRespond(withSuccess(
                        "{\"code\":200,\"message\":\"ok\",\"data\":{\"risk_level\":\"LOW\",\"violation_type\":\"NONE\",\"suggestion\":\"规则兜底\"}}",
                        MediaType.APPLICATION_JSON
                ));

        MDC.put("requestId", "req-mdc-1");
        AiAuditResponse response = service.auditText(null, "test text");

        server.verify();
        assertNotNull(response);
        assertEquals(200, response.getCode());
        assertEquals("LOW", response.getData().getRiskLevel());
    }

    @Test
    void explicitRequestIdTakesPrecedenceOverMdc() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        AiServiceImpl service = new AiServiceImpl(restTemplate, new ObjectMapper());
        ReflectionTestUtils.setField(service, "aiServiceUrl", "http://localhost:8000");

        server.expect(requestTo("http://localhost:8000/api/ai/text-audit"))
                .andExpect(header("X-Request-Id", "req-explicit"))
                .andRespond(withSuccess(
                        "{\"code\":200,\"message\":\"ok\",\"data\":{\"risk_level\":\"LOW\",\"violation_type\":\"NONE\",\"suggestion\":\"ok\"}}",
                        MediaType.APPLICATION_JSON
                ));

        MDC.put("requestId", "req-mdc-should-not-win");
        AiAuditResponse response = service.auditText("req-explicit", "test text");

        server.verify();
        assertNotNull(response);
        assertEquals(200, response.getCode());
    }
}