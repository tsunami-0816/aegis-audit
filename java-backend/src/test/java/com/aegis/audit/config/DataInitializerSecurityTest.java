package com.aegis.audit.config;

import com.aegis.audit.entity.SysUser;
import com.aegis.audit.service.SysUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DataInitializerSecurityTest {

    private SysUserService sysUserService;
    private UserDetailsServiceImpl userDetailsService;
    private PasswordEncoder passwordEncoder;
    private DataInitializer initializer;

    @BeforeEach
    void setUp() {
        sysUserService = mock(SysUserService.class);
        userDetailsService = mock(UserDetailsServiceImpl.class);
        passwordEncoder = mock(PasswordEncoder.class);
        initializer = new DataInitializer(sysUserService, userDetailsService, passwordEncoder);
    }

    @Test
    void rotatesLegacyDefaultPasswordUsingConfiguredStrongPassword() {
        SysUser admin = new SysUser();
        admin.setUsername("admin");
        admin.setPassword("legacy-default-hash");
        when(userDetailsService.getSysUserByUsername("admin")).thenReturn(admin);
        when(passwordEncoder.matches("admin", "legacy-default-hash")).thenReturn(true);
        when(passwordEncoder.encode("StrongAdmin#2026!")).thenReturn("new-strong-hash");
        ReflectionTestUtils.setField(initializer, "initialPassword", "StrongAdmin#2026!");

        initializer.run();

        assertEquals("new-strong-hash", admin.getPassword());
        assertEquals("ADMIN", admin.getRole());
        verify(sysUserService).updateById(admin);
    }

    @Test
    void keepsExistingStrongAdminPasswordUntouched() {
        SysUser admin = new SysUser();
        admin.setUsername("admin");
        admin.setPassword("existing-strong-hash");
        when(userDetailsService.getSysUserByUsername("admin")).thenReturn(admin);
        when(passwordEncoder.matches("admin", "existing-strong-hash")).thenReturn(false);

        initializer.run();

        assertEquals("existing-strong-hash", admin.getPassword());
        verify(passwordEncoder, never()).encode(any());
        verify(sysUserService, never()).updateById(any(SysUser.class));
    }

    @Test
    void refusesToCreateAdminWithoutStrongConfiguredPassword() {
        when(userDetailsService.getSysUserByUsername("admin")).thenReturn(null);
        ReflectionTestUtils.setField(initializer, "initialPassword", "");

        assertThrows(IllegalStateException.class, initializer::run);
        verify(sysUserService, never()).save(any(SysUser.class));
    }

    @Test
    void refusesWeakPlaceholderAdminPassword() {
        when(userDetailsService.getSysUserByUsername("admin")).thenReturn(null);
        ReflectionTestUtils.setField(initializer, "initialPassword", "change-me-admin-password");

        assertThrows(IllegalStateException.class, initializer::run);
        verify(sysUserService, never()).save(any(SysUser.class));
    }
}