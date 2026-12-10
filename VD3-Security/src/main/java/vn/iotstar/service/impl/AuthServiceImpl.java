package vn.iotstar.service.impl;

import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.iotstar.dto.RegisterDTO;
import vn.iotstar.entity.User;
import vn.iotstar.repository.OtpTokenRepository;
import vn.iotstar.repository.RoleRepository;
import vn.iotstar.repository.UserRepository;
import vn.iotstar.service.AuthService;
import vn.iotstar.service.OtpService;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final OtpTokenRepository tokens;
    private final PasswordEncoder passwords;
    private final OtpService otpService;
    private final vn.iotstar.security.UserSessions userSessions;

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void register(RegisterDTO dto) {
        if (users.existsByUsername(dto.getUsername())) {
            throw new IllegalArgumentException("Username đã tồn tại.");
        }
        if (users.existsByEmail(dto.getEmail())) {
            throw new IllegalArgumentException("Email đã tồn tại.");
        }
        if (!dto.getPassword().equals(dto.getConfirmPassword())) {
            throw new IllegalArgumentException("Mật khẩu xác nhận không đúng.");
        }
        var role = roles.findByName("USER").orElseThrow();
        users.saveAndFlush(User.builder().username(dto.getUsername()).email(dto.getEmail())
            .fullName(dto.getFullName()).password(encode(dto.getPassword())).role(role)
            .enabled(false).build());
        otpService.sendRegisterOtp(dto.getEmail());
    }

    @Override
    @Transactional
    public boolean verifyRegister(String email, String otp) {
        User user = users.lockByEmail(email).orElse(null);
        if (user == null || user.isEnabled() || !otpService.verifyRegisterOtp(user.getEmail(), otp)) {
            return false;
        }
        user.setEnabled(true);
        return true;
    }

    @Override
    @Transactional
    public void resendRegisterOtp(String email) {
        User user = users.lockByEmail(email).orElse(null);
        if (user != null && !user.isEnabled() && tokens
                .findTopByEmailAndTypeOrderByIdDesc(user.getEmail(), "REGISTER")
                .filter(token -> !token.isUsed()).isPresent()) {
            otpService.sendRegisterOtp(user.getEmail());
        }
    }

    @Override
    @Transactional
    public void forgotPassword(String email) {
        User user = users.lockByEmail(email).orElse(null);
        if (user != null && user.isEnabled()) {
            otpService.sendResetPasswordOtp(user.getEmail());
        }
    }

    @Override
    @Transactional
    public boolean resetPassword(String email, String otp, String password) {
        String hash = encode(password);
        User user = users.lockByEmail(email).orElse(null);
        if (user == null || !user.isEnabled() || !otpService.verifyResetPasswordOtp(user.getEmail(), otp)) {
            return false;
        }
        user.setPassword(hash);
        userSessions.expireAfterCommit(user.getId());
        return true;
    }

    private String encode(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Mật khẩu vượt quá 72 byte UTF-8.");
        }
        return passwords.encode(password);
    }
}
