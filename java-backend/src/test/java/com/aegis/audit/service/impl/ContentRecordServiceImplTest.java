package com.aegis.audit.service.impl;

import com.aegis.audit.dto.AiAuditResponse;
import com.aegis.audit.dto.SubmitContentDTO;
import com.aegis.audit.entity.ContentRecord;
import com.aegis.audit.entity.SysUser;
import com.aegis.audit.service.AiService;
import com.aegis.audit.service.AuditWorkorderService;
import com.aegis.audit.service.SysUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.data.redis.core.RedisTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContentRecordServiceImplTest {

    @Mock
    private SysUserService sysUserService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private AiService aiService;

    @Mock
    private AuditWorkorderService auditWorkorderService;

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void submitContentPassesMdcRequestIdToAiService() {
        SysUser user = new SysUser();
        user.setId(1L);
        when(sysUserService.getById(1L)).thenReturn(user);

        AiAuditResponse response = new AiAuditResponse();
        response.setCode(200);
        AiAuditResponse.AuditData data = new AiAuditResponse.AuditData();
        data.setRiskLevel("LOW");
        data.setViolationType("NONE");
        data.setSuggestion("规则兜底：未命中关键词");
        response.setData(data);

        when(aiService.auditText("req-mdc-1", "hello")).thenReturn(response);

        ContentRecordServiceImpl service = spy(new ContentRecordServiceImpl(
                sysUserService, redisTemplate, aiService, auditWorkorderService
        ));
        doReturn(true).when(service).save(any(ContentRecord.class));
        doReturn(true).when(service).updateById(any(ContentRecord.class));

        SubmitContentDTO dto = new SubmitContentDTO();
        dto.setContent("hello");
        dto.setContentType("TEXT");

        MDC.put("requestId", "req-mdc-1");
        ContentRecord result = service.submitContent(1L, dto);

        verify(aiService).auditText("req-mdc-1", "hello");
        assertEquals("PASSED", result.getAuditStatus());
        assertEquals("LOW", result.getRiskLevel());
    }
}