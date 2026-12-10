package vn.iotstar.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class RegisterDTO {
    @NotBlank(message = "Username không được để trống")
    @Size(max = 50)
    private String username;

    @NotBlank(message = "Email không được để trống")
    @Email(message = "Email không hợp lệ")
    @Size(max = 120)
    private String email;

    @NotBlank(message = "Mật khẩu không được để trống")
    @Size(min = 6, message = "Mật khẩu tối thiểu 6 ký tự")
    @lombok.ToString.Exclude
    private String password;

    @NotBlank(message = "Xác nhận mật khẩu")
    @lombok.ToString.Exclude
    private String confirmPassword;

    @NotBlank(message = "Họ tên không được để trống")
    @Size(max = 120)
    private String fullName;
}
