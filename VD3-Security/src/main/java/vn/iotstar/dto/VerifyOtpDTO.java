package vn.iotstar.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class VerifyOtpDTO {
    @NotBlank @Email
    @Size(max = 120)
    private String email;

    @NotBlank
    @Pattern(regexp = "[0-9]{6}")
    @lombok.ToString.Exclude
    private String otp;
}
