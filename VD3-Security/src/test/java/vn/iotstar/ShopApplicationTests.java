package vn.iotstar;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.iotstar.dto.UserDTO;
import vn.iotstar.entity.User;
import vn.iotstar.repository.ProductRepository;
import vn.iotstar.repository.UserRepository;
import vn.iotstar.repository.RoleRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.iotstar.service.CloudinaryService;
import vn.iotstar.service.EmailService;
import vn.iotstar.service.ProductService;
import vn.iotstar.service.UserService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ShopApplicationTests {
    @LocalServerPort
    int port;
    @Autowired
    JdbcTemplate sql;
    @Autowired
    UserRepository users;
    @Autowired
    RoleRepository roles;
    @Autowired
    PasswordEncoder passwordEncoder;
    @Autowired
    ProductRepository products;
    @Autowired
    UserService userService;
    @Autowired
    ProductService productService;
    @Autowired
    CloudinaryService cloudinary;
    @Autowired
    com.cloudinary.Cloudinary cloudinaryClient;
    @Autowired
    JavaMailSenderImpl gmail;
    @MockitoBean
    EmailService mail;

    @Test
    void mvcAuthenticationOtpUserCrudAndProductCrud() throws Exception {
        String marker = "vd3-" + UUID.randomUUID();
        String userEmail = marker + "@example.invalid";
        String adminEmail = marker + "-admin@example.invalid";
        String password = "Test-" + UUID.randomUUID();
        String nextPassword = password + "-new";
        Browser guest = new Browser();
        Browser admin = new Browser();
        try {
            for (String route : new String[]{"/login", "/register", "/forgot-password", "/verify-otp", "/reset-password", "/css/app.css"}) {
                assertThat(guest.get(route).statusCode()).as(route).isEqualTo(200);
            }
            redirectedTo(guest.get("/products"), "/login");
            redirectedTo(guest.get("/users"), "/login");
            assertThat(guest.rawPost("/register", Map.of()).statusCode()).isEqualTo(403);

            Map<String, String> registration = Map.of("username", marker, "email", userEmail,
                "fullName", "Thử nghiệm", "password", password, "confirmPassword", password);
            assertThat(guest.post("/register", "/register", Map.of("username", marker, "email", userEmail,
                "fullName", "Thử nghiệm", "password", password, "confirmPassword", "other")).body())
                .contains("Mật khẩu xác nhận không đúng");

            doNothing().when(mail).sendOtp(eq(userEmail), anyString(), anyString());
            redirectedTo(guest.post("/register", "/register", registration), "/verify-otp");
            var otp = org.mockito.ArgumentCaptor.forClass(String.class);
            verify(mail).sendOtp(eq(userEmail), otp.capture(), anyString());
            String first = otp.getValue();
            User owner = users.findByEmail(userEmail).orElseThrow();
            assertThat(owner.isEnabled()).isFalse();
            assertThat(owner.getPassword()).startsWith("$2").isNotEqualTo(password);
            assertThat(sql.queryForObject("select otp_hash from otp_tokens where email = ?", String.class, userEmail))
                .startsWith("$2").isNotEqualTo(first);

            assertThat(guest.post("/register", "/register", registration).body()).contains("Username đã tồn tại");
            var duplicateEmail = new java.util.HashMap<>(registration);
            duplicateEmail.put("username", marker + "-new");
            assertThat(guest.post("/register", "/register", duplicateEmail).body()).contains("Email đã tồn tại");
            redirectedTo(guest.login(marker, password), "/login?error");
            String wrong = first.equals("000000") ? "000001" : "000000";
            for (int attempt = 0; attempt < 5; attempt++) {
                assertThat(guest.post("/verify-otp", "/verify-otp", Map.of("email", userEmail, "otp", wrong)).body())
                    .contains("OTP không hợp lệ");
            }
            assertThat(guest.post("/verify-otp", "/verify-otp", Map.of("email", userEmail, "otp", first)).body())
                .contains("OTP không hợp lệ");
            sql.update("update otp_tokens set created_at = ? where email = ?", LocalDateTime.now().minusMinutes(2), userEmail);
            clearInvocations(mail);
            redirectedTo(guest.post("/resend-register-otp", "/verify-otp", Map.of("email", userEmail)), "/verify-otp");
            verify(mail).sendOtp(eq(userEmail), otp.capture(), anyString());
            String second = otp.getValue();
            assertThat(sql.queryForObject("select count(*) from otp_tokens where email = ? and used = 1", Integer.class, userEmail))
                .isEqualTo(1);
            sql.update("update otp_tokens set expires_at = ? where email = ? and used = 0",
                LocalDateTime.now().minusSeconds(1), userEmail);
            assertThat(guest.post("/verify-otp", "/verify-otp", Map.of("email", userEmail, "otp", second)).body())
                .contains("OTP không hợp lệ");
            sql.update("update otp_tokens set created_at = ? where email = ?", LocalDateTime.now().minusMinutes(2), userEmail);
            clearInvocations(mail);
            redirectedTo(guest.post("/resend-register-otp", "/verify-otp", Map.of("email", userEmail)), "/verify-otp");
            verify(mail).sendOtp(eq(userEmail), otp.capture(), anyString());
            String activation = otp.getValue();
            redirectedTo(guest.post("/verify-otp", "/verify-otp", Map.of("email", userEmail, "otp", activation)), "/login");
            assertThat(guest.post("/verify-otp", "/verify-otp", Map.of("email", userEmail, "otp", activation)).body())
                .contains("OTP không hợp lệ");

            clearInvocations(mail);
            redirectedTo(guest.post("/forgot-password", "/forgot-password", Map.of("email", userEmail)), "/reset-password");
            verify(mail).sendOtp(eq(userEmail), otp.capture(), anyString());
            String reset = otp.getValue();
            assertThat(guest.post("/reset-password", "/reset-password", Map.of("email", userEmail,
                "otp", "", "password", nextPassword, "confirmPassword", nextPassword)).statusCode()).isEqualTo(200);
            String incorrectReset = reset.equals(activation) ? (reset.equals("000000") ? "000001" : "000000") : activation;
            assertThat(guest.post("/reset-password", "/reset-password", Map.of("email", userEmail,
                "otp", incorrectReset, "password", nextPassword, "confirmPassword", nextPassword)).body())
                .contains("OTP không hợp lệ");
            redirectedTo(guest.post("/reset-password", "/reset-password", Map.of("email", userEmail,
                "otp", reset, "password", nextPassword, "confirmPassword", nextPassword)), "/login");
            assertThat(guest.post("/reset-password", "/reset-password", Map.of("email", userEmail,
                "otp", reset, "password", password, "confirmPassword", password)).body()).contains("OTP không hợp lệ");
            redirectedTo(guest.login(marker, password), "/login?error");
            redirectedTo(guest.login(userEmail, password), "/login?error");
            redirectedTo(guest.login(userEmail, nextPassword), "/");
            assertThat(guest.get("/").body()).contains("Dashboard", marker);
            assertThat(guest.get("/users").statusCode()).isEqualTo(403);
            assertThat(guest.post("/users/create", "/products", Map.of()).statusCode()).isEqualTo(403);

            UserDTO fixture = new UserDTO();
            fixture.setUsername(marker + "-admin");
            fixture.setEmail(adminEmail);
            fixture.setFullName("Admin kiểm thử");
            fixture.setInitialPassword(password);
            fixture.setEnabled(true);
            fixture.setRoleName("ADMIN");
            // A new, isolated fixture represents an email-only VD1 administrator.
            users.saveAndFlush(User.builder().email(adminEmail).fullName(fixture.getFullName())
                .password(passwordEncoder.encode(password)).role(roles.findByName("ADMIN").orElseThrow())
                .enabled(true).build());
            redirectedTo(admin.login(adminEmail, password), "/");
            assertThat(admin.get("/").body()).contains(adminEmail);
            assertThat(admin.get("/users?keyword=" + marker + "&size=1").body()).contains("Quản lý Users", "1 / 2", marker);
            assertThat(admin.get("/users?keyword=" + marker + "&page=1&size=1").body()).contains("2 / 2");
            assertThat(admin.get("/users/" + owner.getId()).body()).contains("Thử nghiệm");
            assertThat(admin.get("/users/edit/" + owner.getId()).statusCode()).isEqualTo(200);
            assertThat(admin.get("/users/create").statusCode()).isEqualTo(200);
            var extra = Map.of("username", marker + "-extra", "email", marker + "-extra@example.invalid",
                "fullName", "Bổ sung", "enabled", "true", "roleName", "USER", "initialPassword", password);
            redirectedTo(admin.post("/users/create", "/users/create", extra), "/users");
            Long extraId = users.findByEmail(extra.get("email")).orElseThrow().getId();
            Browser extraBrowser = new Browser();
            redirectedTo(extraBrowser.login(extra.get("username"), password), "/");
            redirectedTo(admin.post("/users/edit/" + extraId, "/users/edit/" + extraId, Map.of(
                "username", extra.get("username"), "email", extra.get("email"), "fullName", "Đã sửa",
                "enabled", "false", "roleName", "USER")), "/users");
            assertThat(admin.get("/users/" + extraId).body()).contains("Đã sửa");
            redirectedTo(extraBrowser.get("/products"), "/login?logout");
            redirectedTo(admin.post("/users/delete/" + extraId, "/users", Map.of()), "/users");
            assertThat(users.findById(extraId)).isEmpty();

            assertThat(guest.get("/products/create").statusCode()).isEqualTo(200);
            var invalidImage = guest.multipart("/products/create", "/products/create",
                Map.of("name", marker, "price", "2.50"), new byte[]{1, 2, 3});
            assertThat(invalidImage.statusCode()).isEqualTo(200);
            assertThat(invalidImage.body()).contains("Chỉ chấp nhận ảnh");
            assertThat(guest.multipart("/products/create", "/products/create",
                Map.of("name", "", "price", "-1"), null).statusCode()).isEqualTo(200);
            byte[] image = Boolean.getBoolean("vd3.live") ? png() : null;
            redirectedTo(guest.multipart("/products/create", "/products/create",
                Map.of("name", marker, "description", "Điện thoại", "price", "20.25"), image), "/products");
            redirectedTo(guest.multipart("/products/create", "/products/create",
                Map.of("name", marker + "-2", "description", "Điện thoại", "price", "30.25"), null), "/products");
            Long productId = products.findByUserId(owner.getId(), org.springframework.data.domain.Pageable.unpaged())
                .stream().filter(p -> p.getName().equals(marker)).findFirst().orElseThrow().getId();
            assertThat(guest.get("/products?keyword=" + marker + "&size=1").body()).contains("1 / 2", marker);
            assertThat(guest.get("/products?keyword=" + marker + "&size=1&page=1").body()).contains("2 / 2", marker);
            assertThat(guest.get("/products/" + productId).body()).contains("Điện thoại");
            assertThat(userService.findById(owner.getId()).getProductCount()).isEqualTo(2);
            redirectedTo(admin.post("/users/delete/" + owner.getId(), "/users", Map.of()), "/users");
            assertThat(users.findById(owner.getId())).isPresent();

            Browser other = new Browser();
            fixture.setUsername(marker + "-other");
            fixture.setEmail(marker + "-other@example.invalid");
            fixture.setRoleName("USER");
            userService.create(fixture);
            redirectedTo(other.login(fixture.getUsername(), password), "/");
            assertThat(other.get("/products/edit/" + productId).statusCode()).isEqualTo(403);
            assertThat(other.post("/products/delete/" + productId, "/products", Map.of()).statusCode()).isEqualTo(403);

            String originalId = products.findById(productId).orElseThrow().getImagePublicId();
            redirectedTo(guest.multipart("/products/edit/" + productId, "/products/edit/" + productId,
                Map.of("name", marker, "description", "Đã sửa", "price", "25.50"), image), "/products");
            assertThat(guest.get("/products/" + productId).body()).contains("Đã sửa");
            if (image != null) {
                assertDeleted(originalId);
                String firstId = products.findById(productId).orElseThrow().getImagePublicId();
                var firstImage = productService.findById(productId).getImageUrl();
                assertThat(firstImage).startsWith("https://res.cloudinary.com/");
                assertThat(guest.get("/products").body()).contains(firstImage);
                assertThat(HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(firstImage)).GET().build(),
                    HttpResponse.BodyHandlers.discarding()).statusCode()).isEqualTo(200);
                redirectedTo(guest.multipart("/products/edit/" + productId, "/products/edit/" + productId,
                    Map.of("name", marker, "description", "Giữ ảnh", "price", "25.50"), null), "/products");
                assertThat(productService.findById(productId).getImageUrl()).isEqualTo(firstImage);
                redirectedTo(guest.multipart("/products/edit/" + productId, "/products/edit/" + productId,
                    Map.of("name", marker, "description", "Đổi ảnh", "price", "25.50"), png()), "/products");
                assertThat(productService.findById(productId).getImageUrl()).isNotEqualTo(firstImage);
                assertDeleted(firstId);
            }
            String finalImage = products.findById(productId).orElseThrow().getImagePublicId();
            redirectedTo(guest.post("/products/delete/" + productId, "/products", Map.of()), "/products");
            if (image != null) assertDeleted(finalImage);
            assertThat(guest.get("/products/" + productId).statusCode()).isEqualTo(404);
            assertThat(userService.findById(owner.getId()).getProductCount()).isEqualTo(1);
            redirectedTo(guest.post("/logout", "/", Map.of()), "/login?logout");
            redirectedTo(guest.get("/products"), "/login");
        } finally {
            for (String email : java.util.List.of(userEmail, adminEmail, marker + "-extra@example.invalid", marker + "-other@example.invalid")) {
                users.findByEmail(email).ifPresent(user -> {
                    products.findByUserId(user.getId(), org.springframework.data.domain.Pageable.unpaged())
                        .forEach(product -> productService.delete(product.getId(), user.getId(), false));
                    userService.delete(user.getId());
                });
            }
        }
    }

    @Test
    void liveGmailConnectionAndCloudinaryUploadDelete() throws Exception {
        assumeTrue(Boolean.getBoolean("vd3.live"));
        gmail.testConnection();
        var uploaded = cloudinary.upload(new MockMultipartFile("image", "vd3-test.png", "image/png", png()));
        try {
            assertThat(uploaded.url()).startsWith("https://res.cloudinary.com/");
            assertThat(uploaded.publicId()).startsWith("shop/products/");
        } finally {
            cloudinary.delete(uploaded.publicId());
        }
        assertDeleted(uploaded.publicId());
    }

    private void assertDeleted(String publicId) {
        assertThat(publicId).isNotBlank();
        assertThatThrownBy(() -> cloudinaryClient.api().resource(publicId, Map.of("resource_type", "image")))
            .isInstanceOf(com.cloudinary.api.exceptions.NotFound.class);
    }

    private static byte[] png() throws Exception {
        var bytes = new ByteArrayOutputStream();
        var image = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, java.util.concurrent.ThreadLocalRandom.current().nextInt());
        ImageIO.write(image, "png", bytes);
        return bytes.toByteArray();
    }

    private static void redirectedTo(HttpResponse<String> response, String route) {
        assertThat(response.statusCode()).as("Destination %s", route).isEqualTo(302);
        assertThat(URI.create(response.headers().firstValue("Location").orElseThrow()).getPath()
            + (URI.create(response.headers().firstValue("Location").orElseThrow()).getQuery() == null ? "" :
                "?" + URI.create(response.headers().firstValue("Location").orElseThrow()).getQuery())).startsWith(route);
    }

    private class Browser {
        private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager())
            .connectTimeout(Duration.ofSeconds(5)).build();

        HttpResponse<String> get(String route) throws Exception {
            return send(request(route).GET());
        }

        HttpResponse<String> login(String username, String password) throws Exception {
            return post("/login", "/login", Map.of("username", username, "password", password));
        }

        HttpResponse<String> post(String route, String form, Map<String, String> fields) throws Exception {
            var payload = new java.util.HashMap<>(fields);
            payload.put("_csrf", csrf(form));
            return rawPost(route, payload);
        }

        HttpResponse<String> rawPost(String route, Map<String, String> fields) throws Exception {
            String data = fields.entrySet().stream().map(field -> encode(field.getKey()) + "=" + encode(field.getValue()))
                .collect(Collectors.joining("&"));
            return send(request(route).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(data)));
        }

        HttpResponse<String> multipart(String route, String form, Map<String, String> fields, byte[] png) throws Exception {
            String boundary = "vd3-" + UUID.randomUUID();
            var body = new ByteArrayOutputStream();
            var payload = new java.util.HashMap<>(fields);
            payload.put("_csrf", csrf(form));
            for (var field : payload.entrySet()) {
                body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + field.getKey()
                    + "\"\r\n\r\n" + field.getValue() + "\r\n").getBytes(StandardCharsets.UTF_8));
            }
            if (png != null) {
                body.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"image\"; filename=\"vd3.png\""
                    + "\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                body.write(png);
                body.write("\r\n".getBytes(StandardCharsets.UTF_8));
            }
            body.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
            return send(request(route).header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())));
        }

        private String csrf(String route) throws Exception {
            var token = Pattern.compile("name=\"_csrf\" value=\"([^\"]+)\"").matcher(get(route).body());
            assertThat(token.find()).as("CSRF field on %s", route).isTrue();
            return token.group(1);
        }

        private HttpRequest.Builder request(String route) {
            return HttpRequest.newBuilder(URI.create("http://localhost:" + port + route)).timeout(Duration.ofSeconds(40));
        }

        private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        }

        private String encode(String value) {
            return URLEncoder.encode(value, StandardCharsets.UTF_8);
        }
    }
}
