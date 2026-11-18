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
 * 启动时的数据初始化器（实现 {@link CommandLineRunner}，在应用就绪后执行一次）。
 *
 * <p>作用：把种子数据中的占位密码加密为 BCrypt 哈希（占位值为 PENDING，统一加密为明文 123456 对应的哈希）。
 * 之所以不在 SQL 里直接写哈希，是因为 BCrypt 每次哈希结果都不同、手写不便维护；
 * 而 Spring Security 的 DaoAuthenticationProvider 要求库里存的是 BCrypt 哈希才能校验登录，
 * 故用占位符 + 启动时程序化加密的方式衔接。通过判断 PENDING 保证重复启动不会二次加密（幂等）。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    /** 遍历用户，仅对仍为 PENDING 的密码做 BCrypt 加密并回写 */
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
