package vn.iotstar.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import vn.iotstar.repository.UserRepository;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {
    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String login) {
        var matches = userRepository.findTop2ByUsernameOrEmail(login, login);
        if (matches.size() != 1) {
            throw new UsernameNotFoundException("Username hoặc email không tồn tại hoặc không duy nhất.");
        }
        return new CustomUserDetails(matches.getFirst());
    }
}
