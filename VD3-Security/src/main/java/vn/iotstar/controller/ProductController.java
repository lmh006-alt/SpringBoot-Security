package vn.iotstar.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import vn.iotstar.dto.ProductDTO;
import vn.iotstar.security.CustomUserDetails;
import vn.iotstar.service.ProductService;
import vn.iotstar.service.impl.ProductServiceImpl.ImageCleanupException;

@Controller
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {
    private final ProductService products;

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String keyword,
                       @RequestParam(defaultValue = "0") int page,
                       @RequestParam(defaultValue = "10") int size,
                       @AuthenticationPrincipal CustomUserDetails actor, Model model) {
        model.addAttribute("products", products.findAll(keyword, page, size));
        model.addAttribute("keyword", keyword);
        model.addAttribute("actorId", actor.getId());
        return "products/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("product", products.findById(id));
        return "products/detail";
    }

    @GetMapping("/create")
    public String create(Model model) {
        model.addAttribute("productDTO", new ProductDTO());
        return form(model, null);
    }

    @PostMapping("/create")
    public String create(@Valid @ModelAttribute ProductDTO dto, BindingResult result,
                         @AuthenticationPrincipal CustomUserDetails actor,
                         Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                products.create(dto, dto.getImage(), actor.getId());
                redirect.addFlashAttribute("success", "Tạo sản phẩm thành công.");
                return "redirect:/products";
            } catch (IllegalArgumentException | IllegalStateException e) {
                result.reject("product.error", e.getMessage());
            }
        }
        dto.setImageUrl(null);
        return form(model, null);
    }

    @GetMapping("/edit/{id}")
    public String edit(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails actor, Model model) {
        model.addAttribute("productDTO", editable(id, actor));
        return form(model, id);
    }

    @PostMapping("/edit/{id}")
    public String edit(@PathVariable Long id, @Valid @ModelAttribute ProductDTO dto, BindingResult result,
                       @AuthenticationPrincipal CustomUserDetails actor,
                       Model model, RedirectAttributes redirect) {
        var current = editable(id, actor);
        if (!result.hasErrors()) {
            try {
                products.update(id, dto, dto.getImage(), actor.getId(), actor.isAdmin());
                redirect.addFlashAttribute("success", "Cập nhật sản phẩm thành công.");
                return "redirect:/products";
            } catch (ImageCleanupException e) {
                redirect.addFlashAttribute("error", e.getMessage());
                return "redirect:/products";
            } catch (IllegalArgumentException | IllegalStateException e) {
                result.reject("product.error", e.getMessage());
            }
        }
        dto.setImageUrl(current.getImageUrl());
        return form(model, id);
    }

    @PostMapping("/delete/{id}")
    public String delete(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails actor,
                         RedirectAttributes redirect) {
        try {
            products.delete(id, actor.getId(), actor.isAdmin());
            redirect.addFlashAttribute("success", "Xóa sản phẩm thành công.");
        } catch (ImageCleanupException | IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/products";
    }

    private ProductDTO editable(Long id, CustomUserDetails actor) {
        ProductDTO product = products.findById(id);
        if (!actor.isAdmin() && !actor.getId().equals(product.getUserId())) {
            throw new AccessDeniedException("Bạn không có quyền sửa sản phẩm này.");
        }
        return product;
    }

    private String form(Model model, Long id) {
        model.addAttribute("editId", id);
        model.addAttribute("mode", id == null ? "create" : "edit");
        return "products/form";
    }
}
