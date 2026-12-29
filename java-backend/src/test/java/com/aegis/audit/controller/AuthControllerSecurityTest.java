package com.aegis.audit.controller;

import com.aegis.audit.config.UserDetailsServiceImpl;
import com.aegis.audit.dto.RegisterDTO;
import com.aegis.audit.dto.ResetPasswordDTO;
import com.aegis.audit.entity.SysUser;
import com.aegis.audit.service.SysUserService;
import com.aegis.audit.utils.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthControllerSecurityTest {

    private AuthenticationManager authenticationManager;
    private UserDetailsServiceImpl userDetailsService;
    private PasswordEncoder passwordEncoder;
    private JwtUtil jwtUtil;
    private SysUserService sysUserService;
    private AuthController controller;

    @BeforeEach
    void setUp() {
        authenticationManager = mock(AuthenticationManager.class);
        userDetailsService = mock(UserDetailsServiceImpl.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtUtil = mock(JwtUtil.class);
        sysUserService = mock(SysUserService.class);
        controller = new AuthController(authenticationManager, userDetailsService, passwordEncoder, jwtUtil, sysUserService);
    }

    @Test
    void registerAlwaysForcesUserRoleEvenWhenClientRequestsAdmin() {
        when(userDetailsService.getSysUserByUsername("attacker")).thenReturn(null);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded-secret");
        when(sysUserService.save(any(SysUser.class))).thenReturn(true);

        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("attacker");
        dto.setPassword("secret123");
        dto.setRole("ADMIN");

        controller.register(dto);

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(sysUserService).save(captor.capture());
        assertEquals("USER", captor.getValue().getRole());
    }

    @Test
    void resetPasswordRejectsCrossUserReset() {
        ResetPasswordDTO dto = new ResetPasswordDTO();
        dto.setUsername("admin");
        dto.setNewPassword("NewPass#123");
        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(
                "alice", "n/a", List.of(new SimpleGrantedAuthority("ROLE_USER")));

        assertThrows(AccessDeniedException.class, () -> controller.resetPassword(dto, auth));
        verify(userDetailsService, never()).getSysUserByUsername(anyString());
        verify(sysUserService, never()).updateById(any(SysUser.class));
    }

    @Test
    void resetPasswordRejectsAnonymousCaller() {
        ResetPasswordDTO dto = new ResetPasswordDTO();
        dto.setUsername("admin");
        dto.setNewPassword("NewPass#123");

        assertThrows(AccessDeniedException.class, () -> controller.resetPassword(dto, null));
        verify(sysUserService, never()).updateById(any(SysUser.class));
    }

    @Test
    void resetPasswordAllowsCurrentUserOnly() {
        SysUser alice = new SysUser();
        alice.setUsername("alice");
        alice.setPassword("old-hash");
        when(userDetailsService.getSysUserByUsername("alice")).thenReturn(alice);
        when(passwordEncoder.encode("NewPass#123")).thenReturn("new-hash");
        ResetPasswordDTO dto = new ResetPasswordDTO();
        dto.setUsername("alice");
        dto.setNewPassword("NewPass#123");
        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(
                "alice", "n/a", List.of(new SimpleGrantedAuthority("ROLE_USER")));

        controller.resetPassword(dto, auth);

        assertEquals("new-hash", alice.getPassword());
        verify(sysUserService).updateById(alice);
    }
}