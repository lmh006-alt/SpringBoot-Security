package vn.iotstar.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.iotstar.dto.UserDTO;

import vn.iotstar.entity.Role;
import vn.iotstar.entity.User;
import vn.iotstar.mapper.UserMapper;
import vn.iotstar.repository.RoleRepository;
import vn.iotstar.repository.UserRepository;
import vn.iotstar.service.UserService;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final vn.iotstar.repository.OtpTokenRepository otpTokens;
    private final vn.iotstar.security.UserSessions userSessions;

    @Override @Transactional(readOnly = true)
    public Page<UserDTO> findAll(String keyword, int page, int size) {
        Pageable pageable = PageRequest.of(
            Math.max(page, 0), Math.clamp(size, 1, 100),
            Sort.by(Sort.Direction.DESC, "id")
        );
        return userRepository.search(keyword == null ? "" : keyword, pageable)
            .map(user -> {
                UserDTO dto = mapper.toDTO(user);
                dto.setProductCount(
                    userRepository.countProductsByUserId(user.getId())
                );
                return dto;
            });
    }

    @Override @Transactional(readOnly = true)
    public UserDTO findById(Long id) {
        User user = userRepository.findById(id)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        UserDTO dto = mapper.toDTO(user);
        dto.setProductCount(userRepository.countProductsByUserId(id));
        return dto;
    }

    @Override @Transactional(isolation = org.springframework.transaction.annotation.Isolation.SERIALIZABLE)
    public UserDTO create(UserDTO dto) {
        if (userRepository.existsByUsername(dto.getUsername()))
            throw new IllegalArgumentException("Username đã tồn tại");
        if (userRepository.existsByEmail(dto.getEmail()))
            throw new IllegalArgumentException("Email đã tồn tại");

        User user = mapper.toEntity(dto);
        Role role = findRole(dto.getRoleName());

        user.setRole(role);

        String initial = dto.getInitialPassword();
        if (initial == null || initial.isBlank() || initial.length() < 6
                || initial.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Mật khẩu ban đầu cần ít nhất 6 ký tự và tối đa 72 byte UTF-8.");
        }
        user.setPassword(passwordEncoder.encode(initial));
        user.setEnabled(dto.isEnabled());
        return mapper.toDTO(userRepository.save(user));
    }

    @Override @Transactional(isolation = org.springframework.transaction.annotation.Isolation.SERIALIZABLE)
    public UserDTO update(Long id, UserDTO dto) {
        User user = userRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("User không tồn tại"));

        if (!user.getEmail().equals(dto.getEmail())
                && userRepository.existsByEmail(dto.getEmail()))
            throw new IllegalArgumentException("Email đã tồn tại");

        if (!java.util.Objects.equals(user.getUsername(), dto.getUsername())
                && userRepository.existsByUsername(dto.getUsername())) {
            throw new IllegalArgumentException("Username đã tồn tại");
        }
        if (!user.getEmail().equals(dto.getEmail()) || user.isEnabled() != dto.isEnabled()) {
            otpTokens.deleteByEmail(user.getEmail());
        }
        if (!java.util.Objects.equals(user.getUsername(), dto.getUsername())
                || user.isEnabled() != dto.isEnabled()
                || !java.util.Objects.equals(user.getRole().getName(), dto.getRoleName())) {
            userSessions.expireAfterCommit(id);
        }
        user.setUsername(dto.getUsername());
        user.setEmail(dto.getEmail());
        user.setFullName(dto.getFullName());
        user.setEnabled(dto.isEnabled());

        if (dto.getRoleName() != null && !dto.getRoleName().isBlank()) {
            Role role = findRole(dto.getRoleName());
            user.setRole(role);
        }
        return mapper.toDTO(userRepository.save(user));
    }

    @Override @Transactional
    public void delete(Long id) {
        User user = userRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("User không tồn tại"));
        if (countProducts(id) != 0) {
            throw new IllegalArgumentException("Hãy xóa các sản phẩm thuộc user trước khi xóa user.");
        }
        otpTokens.deleteByEmail(user.getEmail());
        userRepository.delete(user);
        userRepository.flush();
        userSessions.expireAfterCommit(id);
    }

    private Role findRole(String role) {
        if (!"USER".equals(role) && !"ADMIN".equals(role)) {
            throw new IllegalArgumentException("Role phải là USER hoặc ADMIN.");
        }
        return roleRepository.findByName(role)
            .orElseThrow(() -> new IllegalArgumentException("Role không tồn tại."));
    }

    @Override @Transactional(readOnly = true)
    public long countUsers() { return userRepository.count(); }

    @Override @Transactional(readOnly = true)
    public long countProducts(Long userId) {
        return userRepository.countProductsByUserId(userId);
    }
}
