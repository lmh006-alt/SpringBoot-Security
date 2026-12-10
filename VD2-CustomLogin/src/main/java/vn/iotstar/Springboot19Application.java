package vn.iotstar;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.iotstar.entity.Role;
import vn.iotstar.entity.User;
import vn.iotstar.repository.RoleRepository;
import vn.iotstar.repository.UserRepository;

@SpringBootApplication
public class Springboot19Application {

    public static void main(String[] args) {
        SpringApplication.run(Springboot19Application.class, args);
    }

    @Bean
    CommandLineRunner init(RoleRepository roleRepository, UserRepository userRepository,
            PasswordEncoder passwordEncoder, @Value("${EXAMPLE2_USER_PASSWORD:}") String password) {
        return args -> {
            String username = "hoang";
            String email = "hoang0347373783@gmail.com";
            if (password.isBlank() || userRepository.findByUsername(username).isPresent()
                    || userRepository.findByEmail(email).isPresent()) {
                return;
            }

            Role userRole = roleRepository.findByName("USER")
                    .orElseGet(() -> roleRepository.save(Role.builder().name("USER").build()));

            User user = User.builder()
                    .username(username)
                    .email(email)
                    .password(passwordEncoder.encode(password))
                    .fullName("Lê Minh Hoàng")
                    .images("/images/user.png")
                    .role(userRole)
                    .enabled(true)
                    .build();

            userRepository.save(user);
        };
    }
}
