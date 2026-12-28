package com.auth.config;

import com.auth.entity.User;
import com.auth.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Khởi tạo các tài khoản mẫu đồng bộ giữa TH2, TH3, TH4 và TH5.
 */
@Component
public class AuthDataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;

    public AuthDataInitializer(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public void run(String... args) {
        List<User> defaults = List.of(
                User.builder().username("admin").password("admin123").email("admin@soa.local").role("ROLE_ADMIN,ROLE_USER").build(),
                User.builder().username("john_doe").password("password123").email("john@soa.local").role("ROLE_USER").build(),
                User.builder().username("customer1").password("customer123").email("customer1@soa.local").role("ROLE_USER").build(),
                User.builder().username("hoang").password("123456").email("hoang@soa.local").role("ROLE_ADMIN,ROLE_USER").build()
        );

        for (User u : defaults) {
            if (!userRepository.existsByUsername(u.getUsername())) {
                userRepository.save(u);
            }
        }
    }
}
