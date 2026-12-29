package com.aegis.audit.config;

import com.aegis.audit.entity.SysUser;
import com.aegis.audit.service.SysUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Set;

@Slf4j
@Component
public class DataInitializer implements CommandLineRunner {

    private static final int MIN_ADMIN_PASSWORD_LENGTH = 12;
    private static final Set<String> WEAK_PASSWORDS = Set.of("admin", "123456", "12345678", "password", "qwerty");

    private final SysUserService sysUserService;
    private final UserDetailsServiceImpl userDetailsService;
    private final PasswordEncoder passwordEncoder;

    @Value("${admin.initial-password:}")
    private String initialPassword;

    public DataInitializer(SysUserService sysUserService, 
                           UserDetailsServiceImpl userDetailsService, 
                           PasswordEncoder passwordEncoder) {
        this.sysUserService = sysUserService;
        this.userDetailsService = userDetailsService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        SysUser existingAdmin = userDetailsService.getSysUserByUsername("admin");
        if (existingAdmin == null) {
            String password = requireStrongInitialPassword();
            SysUser admin = new SysUser();
            admin.setUsername("admin");
            admin.setPassword(passwordEncoder.encode(password));
            admin.setRole("ADMIN");
            admin.setCreateTime(LocalDateTime.now());
            admin.setUpdateTime(LocalDateTime.now());
            sysUserService.save(admin);
            log.info("Admin user created from ADMIN_INITIAL_PASSWORD");
        } else if (passwordEncoder.matches("admin", existingAdmin.getPassword())) {
            // 兼容旧数据：仅当检测到历史默认弱口令时，才用环境变量强制轮换；已有强口令绝不被启动覆盖。
            String password = requireStrongInitialPassword();
            existingAdmin.setPassword(passwordEncoder.encode(password));
            existingAdmin.setRole("ADMIN");
            existingAdmin.setUpdateTime(LocalDateTime.now());
            sysUserService.updateById(existingAdmin);
            log.info("Admin default password rotated from ADMIN_INITIAL_PASSWORD");
        } else {
            log.info("Existing admin account kept unchanged");
        }
    }

    private String requireStrongInitialPassword() {
        String value = initialPassword == null ? "" : initialPassword;
        if (value.length() < MIN_ADMIN_PASSWORD_LENGTH
                || WEAK_PASSWORDS.contains(value.toLowerCase())
                || value.toLowerCase().startsWith("change-me")
                || value.toLowerCase().startsWith("your-")) {
            throw new IllegalStateException(
                    "ADMIN_INITIAL_PASSWORD must be set to a strong password (length >= "
                            + MIN_ADMIN_PASSWORD_LENGTH + ", not a placeholder or common weak password)");
        }
        return value;
    }
}
