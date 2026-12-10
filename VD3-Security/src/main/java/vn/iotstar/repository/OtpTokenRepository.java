package vn.iotstar.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import vn.iotstar.entity.OtpToken;
import java.util.Optional;

public interface OtpTokenRepository extends JpaRepository<OtpToken, Long> {
    void deleteByEmail(String email);

    Optional<OtpToken> findTopByEmailAndTypeOrderByIdDesc(
        String email, String type);
}
