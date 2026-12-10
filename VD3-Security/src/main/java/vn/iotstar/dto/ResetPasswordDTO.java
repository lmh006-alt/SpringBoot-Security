package vn.iotstar.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class ResetPasswordDTO {
    @NotBlank @Email
    @Size(max = 120)
    private String email;


    @NotBlank
    @Size(min = 6)
    @lombok.ToString.Exclude
    private String password;

    @NotBlank
    @lombok.ToString.Exclude
    private String confirmPassword;

    @NotBlank
    @Pattern(regexp = "[0-9]{6}")
    @lombok.ToString.Exclude
    private String otp;
}
