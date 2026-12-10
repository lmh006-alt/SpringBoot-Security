package vn.iotstar.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.iotstar.entity.OtpToken;
import vn.iotstar.repository.OtpTokenRepository;
import vn.iotstar.service.EmailService;
import vn.iotstar.service.OtpService;

import java.security.SecureRandom;
import java.util.Locale;
import org.springframework.transaction.annotation.Propagation;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class OtpServiceImpl implements OtpService {
    private static final int MAX_ATTEMPTS = 5;
    private static final int OTP_MINUTES = 5;
    private final OtpTokenRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final SecureRandom random = new SecureRandom();


    private String generateOtp() {
        return String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
    }

    private void send(String email, String type, String subject) {
        LocalDateTime now = LocalDateTime.now();
        repository.findTopByEmailAndTypeOrderByIdDesc(email, type).ifPresent(previous -> {
            if (previous.getCreatedAt().plusSeconds(60).isAfter(now)) {
                throw new IllegalArgumentException("Vui lòng đợi 60 giây trước khi gửi lại OTP.");
            }
            previous.setUsed(true);
        });
        String otp = generateOtp();
        OtpToken token = OtpToken.builder()
            .email(email)
            .otpHash(passwordEncoder.encode(otp))
            .type(type)
            .expiresAt(now.plusMinutes(OTP_MINUTES))
            .attempts(0)
            .used(false)
            .createdAt(now)
            .build();
        repository.save(token);
        emailService.sendOtp(email, otp, subject);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void sendRegisterOtp(String email) {
        send(email, "REGISTER", "Shop - Xác nhận đăng ký tài khoản");
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void sendResetPasswordOtp(String email) {
        send(email, "RESET_PASSWORD", "Shop - OTP đặt lại mật khẩu");
    }

    private boolean verify(String email, String otp, String type) {
        OtpToken token = repository
            .findTopByEmailAndTypeOrderByIdDesc(email, type)
            .orElse(null);
        if (token == null || token.isUsed() || !token.getExpiresAt().isAfter(LocalDateTime.now())
                || token.getAttempts() >= MAX_ATTEMPTS) return false;

        token.setAttempts(token.getAttempts() + 1);
        if (!passwordEncoder.matches(otp, token.getOtpHash())) {
            repository.save(token);
            return false;
        }
        token.setUsed(true);
        repository.save(token);
        return true;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean verifyRegisterOtp(String email, String otp) {
        return verify(email, otp, "REGISTER");
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean verifyResetPasswordOtp(String email, String otp) {
        return verify(email, otp, "RESET_PASSWORD");

    }
}
