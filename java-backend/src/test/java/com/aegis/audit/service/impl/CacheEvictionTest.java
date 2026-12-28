package com.aegis.audit.service.impl;

import com.aegis.audit.dto.ReviewDTO;
import com.aegis.audit.entity.AuditWorkorder;
import com.aegis.audit.entity.ContentRecord;
import com.aegis.audit.service.AiService;
import com.aegis.audit.service.AuditWorkorderService;
import com.aegis.audit.service.ContentRecordService;
import com.aegis.audit.service.SysUserService;
import com.aegis.audit.vo.ContentDetailVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CacheEvictionTest {

    @Mock
    private SysUserService sysUserService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private AiService aiService;

    @Mock
    private AuditWorkorderService auditWorkorderService;

    @Mock
    private ContentRecordService contentRecordService;

    @Test
    void evictContentDetailDeletesDetailCacheKey() {
        ContentRecordServiceImpl service = new ContentRecordServiceImpl(
                sysUserService, redisTemplate, aiService, auditWorkorderService
        );

        service.evictContentDetail(42L);

        verify(redisTemplate).delete("audit:content:detail:42");
    }

    @Test
    void evictContentDetailIgnoresNullId() {
        ContentRecordServiceImpl service = new ContentRecordServiceImpl(
                sysUserService, redisTemplate, aiService, auditWorkorderService
        );

        service.evictContentDetail(null);

        verify(redisTemplate, org.mockito.Mockito.never()).delete(any(String.class));
    }

    @Test
    void getContentDetailReturnsCachedValueWithoutDatabaseLookup() {
        ContentDetailVO cached = ContentDetailVO.builder()
                .id(42L)
                .auditStatus("PASSED")
                .riskLevel("LOW")
                .build();
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("audit:content:detail:42")).thenReturn(cached);

        ContentRecordServiceImpl service = new ContentRecordServiceImpl(
                sysUserService, redisTemplate, aiService, auditWorkorderService
        );
        ContentDetailVO result = service.getContentDetail(42L);

        assertEquals(cached, result);
        verify(redisTemplate).opsForValue();
    }

    @Test
    void reviewEvictsContentDetailCacheAfterUpdatingContent() {
        AuditWorkorderServiceImpl service = spy(new AuditWorkorderServiceImpl(
                contentRecordService, sysUserService
        ));
        AuditWorkorder workorder = new AuditWorkorder();
        workorder.setId(1L);
        workorder.setContentId(42L);
        workorder.setStatus("ASSIGNED");

        ContentRecord content = new ContentRecord();
        content.setId(42L);
        content.setAuditStatus("PROCESSING");

        ReviewDTO dto = new ReviewDTO();
        dto.setAuditStatus("PASSED");
        dto.setAuditResult("人工复核通过");
        dto.setRiskLevel("LOW");
        dto.setSummary("复核确认合规");

        doReturn(workorder).when(service).getById(1L);
        doReturn(true).when(service).updateById(any(AuditWorkorder.class));
        when(contentRecordService.getById(42L)).thenReturn(content);
        when(contentRecordService.updateById(content)).thenReturn(true);

        service.review(1L, 9L, dto);

        verify(contentRecordService).updateById(content);
        verify(contentRecordService).evictContentDetail(42L);
        assertEquals("COMPLETED", workorder.getStatus());
        assertEquals("PASSED", content.getAuditStatus());
        assertEquals("LOW", content.getRiskLevel());
    }

    @Test
    void reviewDoesNotEvictCacheWhenContentUpdateFails() {
        AuditWorkorderServiceImpl service = spy(new AuditWorkorderServiceImpl(
                contentRecordService, sysUserService
        ));
        AuditWorkorder workorder = new AuditWorkorder();
        workorder.setId(1L);
        workorder.setContentId(42L);
        workorder.setStatus("ASSIGNED");

        ContentRecord content = new ContentRecord();
        content.setId(42L);
        content.setAuditStatus("PROCESSING");

        ReviewDTO dto = new ReviewDTO();
        dto.setAuditStatus("PASSED");

        doReturn(workorder).when(service).getById(1L);
        doReturn(true).when(service).updateById(any(AuditWorkorder.class));
        when(contentRecordService.getById(42L)).thenReturn(content);
        when(contentRecordService.updateById(content)).thenReturn(false);

        service.review(1L, 9L, dto);

        verify(contentRecordService, org.mockito.Mockito.never()).evictContentDetail(any());
    }

    @Test
    void reviewDoesNotEvictCacheWhenContentMissing() {
        AuditWorkorderServiceImpl service = spy(new AuditWorkorderServiceImpl(
                contentRecordService, sysUserService
        ));
        AuditWorkorder workorder = new AuditWorkorder();
        workorder.setId(1L);
        workorder.setContentId(42L);
        workorder.setStatus("ASSIGNED");

        ReviewDTO dto = new ReviewDTO();
        dto.setAuditStatus("PASSED");

        doReturn(workorder).when(service).getById(1L);
        doReturn(true).when(service).updateById(any(AuditWorkorder.class));
        when(contentRecordService.getById(42L)).thenReturn(null);

        service.review(1L, 9L, dto);

        verify(contentRecordService, org.mockito.Mockito.never()).evictContentDetail(any());
    }
}