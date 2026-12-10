package vn.iotstar.controller;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class ErrorController implements org.springframework.boot.webmvc.error.ErrorController {
    @RequestMapping("/error")
    public String error(HttpServletRequest request, Model model) {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        String message = switch (status) {
            case Integer code when code == 403 -> "Bạn không có quyền truy cập chức năng này.";
            case Integer code when code == 404 -> "Không tìm thấy trang hoặc dữ liệu.";
            case Integer code when code == 413 -> "Ảnh tải lên vượt quá giới hạn cho phép.";
            case null, default -> "Không thể xử lý yêu cầu.";
        };
        model.addAttribute("message", message);
        return "error";
    }
}
