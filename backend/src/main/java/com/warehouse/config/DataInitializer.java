package com.warehouse.config;

import com.warehouse.system.entity.SysUser;
import com.warehouse.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 启动时把种子数据中的占位密码加密为 BCrypt 哈希
 * 种子数据中密码占位为 PENDING，此处统一加密为 123456
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        List<SysUser> users = userMapper.selectList(null);
        for (SysUser user : users) {
            if ("PENDING".equals(user.getPasswordHash())) {
                user.setPasswordHash(passwordEncoder.encode("123456"));
                userMapper.updateById(user);
            }
        }
        log.info("种子用户密码已初始化，默认账号密码均为 123456");
    }
}
