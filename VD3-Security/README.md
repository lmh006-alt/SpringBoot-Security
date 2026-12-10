# VD3-Security

Ví dụ 3 của môn Lập trình Web. Ứng dụng dùng Spring MVC, Thymeleaf, Spring Security theo phiên, Spring Data JPA và SQL Server `webst4`.

## Môi trường và cấu hình

- Java 25.0.5, Maven 3.10.0, Spring Boot 4.1.1, Spring Security 7.1.1.
- MapStruct 1.6.3, Lombok 1.18.46, lombok-mapstruct-binding 0.2.0.
- Microsoft JDBC 13.4.0.jre11, Cloudinary HTTP5 2.4.0, Spring Mail và Jakarta Validation.
- Spring Boot nạp `.env` từ thư mục chạy Maven bằng `spring.config.import`. Khi thiết lập ở máy khác, dùng `.env.example` để tạo `.env` và điền cấu hình riêng.
- VD3 cố định cổng 8082 và dùng `ddl-auto=validate`. Trong `.env` dùng chung hiện tại, `SERVER_PORT` và `DDL_AUTO` có giá trị phục vụ ví dụ trước. VD3 tải các thông số SQL Server, Gmail và Cloudinary từ cùng file.

## SQL Server và khởi động

Trên môi trường đã triển khai, `webst4` đã có hai bảng bổ sung. Khi thiết lập trên một cơ sở dữ liệu `webst4` khác đã có schema VD1/VD2, chạy `schema-webst4.sql` bằng SSMS hoặc `sqlcmd` trước khi khởi động. Script tạo `products` và `otp_tokens` khi chúng chưa tồn tại. Nó dùng khóa ngoại sang `users.id` và dùng lại `roles` hiện có.

```powershell
mvn clean compile
mvn spring-boot:run
```

| Chức năng | URL |
| --- | --- |
| Đăng nhập theo username hoặc email | http://localhost:8082/login |
| Đăng ký | http://localhost:8082/register |
| Xác nhận đăng ký | http://localhost:8082/verify-otp |
| Quên mật khẩu | http://localhost:8082/forgot-password |
| Đặt lại mật khẩu | http://localhost:8082/reset-password |
| Dashboard | http://localhost:8082/ |
| Quản lý User | http://localhost:8082/users |
| Quản lý Product | http://localhost:8082/products |

Tài khoản đã kích hoạt có thể đăng nhập VD3 bằng username hoặc email và mật khẩu hiện có. Tài khoản cũ có username NULL dùng email. Khi thử đăng ký, dùng một địa chỉ riêng do bạn quản lý. Để thử mục Users, dùng tài khoản ADMIN được cấp sẵn với thông tin đăng nhập hợp lệ. Bài kiểm thử tự tạo tài khoản tạm và dọn sau khi chạy.

## Kiểm thử

```powershell
mvn clean test
mvn clean test "-Dvd3.live=true"
```

Bài kiểm thử HTTP tích hợp cần SQL Server `webst4` và dùng dữ liệu có tiền tố ngẫu nhiên riêng. Nó dùng mock ở điểm gửi thư để kiểm tra OTP, mật khẩu và trạng thái tài khoản. Tùy chọn `vd3.live` mở kết nối Gmail SMTP thật và upload, đọc, thay thế, giữ nguyên và xóa ảnh thử trên Cloudinary. Luồng nhận OTP qua Gmail có thể kiểm tra bằng tài khoản đăng ký dùng địa chỉ thử riêng.

Maven sinh `UserMapperImpl.java` và `ProductMapperImpl.java` tại `target/generated-sources/annotations/vn/iotstar/mapper/`. Trong VS Code, mở thư mục chứa `pom.xml` và dùng một Java language server cho workspace. Nếu Oracle Java và Red Hat Java cùng hoạt động, tắt một extension ở phạm vi workspace. Nếu lần chạy Maven dùng phải class do Java Language Server ghi, tắt Java Autobuild ở phạm vi workspace rồi xây lại bằng Maven. Giữ diagnostics để đọc lỗi biên dịch.

## Đối chiếu PDF

| Bước | Hạng mục |
| --- | --- |
| 1–3 | POM, thiết lập Spring Boot, nạp `.env` và mẫu cấu hình |
| 4–6 | User, Role, OtpToken, Product, sáu DTO, hai mapper MapStruct |
| 7–8 | Kiểm tra `webst4`, bổ sung hai bảng và tạo bốn repository |
| 9–10 | Các service Auth, OTP, User, Product, Email, Cloudinary và lớp triển khai |
| 11–13 | SecurityConfig, CloudinaryConfig, cấu hình UTF-8/multipart, controller và UserDetails |
| 14–16 | CSS, layout, header, footer, Dashboard, trang lỗi, Auth và các trang Users/Products |
| 17–18 | Chạy Maven, dùng role có sẵn và kiểm tra qua HTTP, SQL Server, Gmail SMTP, Cloudinary |

Giữ cấu trúc `src/main/java/vn/iotstar/{config,controller,dto,entity,mapper,repository,security,service,service/impl}`. Giao diện ở `src/main/resources/templates` và CSS ở `src/main/resources/static/css`.

### Điều chỉnh so với PDF

- Dùng JDK 25 đang có, khai báo ba annotation processor bằng POM và dùng Cloudinary 2.4.0. Spring Boot quản lý phiên bản Security và JDBC.
- Giữ `users.username` nullable, các cột `created_at` và `images` cùng độ dài cột đang dùng. Quyền Spring Security `ROLE_USER` và `ROLE_ADMIN` ánh xạ từ giá trị `USER` và `ADMIN`. VD3 chấp nhận email của tài khoản VD1 và username hoặc email của tài khoản VD2. Nếu một định danh khớp hai tài khoản, yêu cầu đăng nhập bị từ chối.
- Yêu cầu admin nhập mật khẩu khởi tạo khi thêm user. Xóa user đang có sản phẩm bị từ chối để bảo toàn dữ liệu.
- OTP gồm 6 chữ số, hết hạn sau 5 phút, tối đa 5 lượt thử và gửi lại cách nhau ít nhất 60 giây. OTP khôi phục có loại riêng và được dùng cùng transaction đổi mật khẩu.
- Người đăng nhập xem được sản phẩm. Chủ sở hữu hoặc ADMIN được sửa/xóa. URL và public ID ảnh lưu riêng, ảnh cũ chỉ được xóa sau khi dữ liệu SQL đã được xác nhận.
- Thymeleaf có trang chi tiết User/Product, trạng thái rỗng, lỗi validation, phân trang giữ từ khóa và form POST có CSRF. Spring Boot cấu hình UTF-8 để tránh trùng bean với tự cấu hình.

## Kết quả xác minh tại máy hiện tại

| Kiểm tra | Kết quả |
| --- | --- |
| Maven, annotation processing | `clean compile` và `dependency:tree` thành công. Cả hai mapper đã được sinh và chạy trong bài kiểm thử HTTP. |
| Khởi động và Thymeleaf | Tomcat chạy ở 8082. Các trang xác thực trả HTTP 200. Users và Products chuyển hướng đến đăng nhập khi chưa có phiên. Trang đăng nhập hiển thị đúng nhãn tiếng Việt trong Chrome. |
| Xác thực và OTP | Kiểm thử tích hợp qua HTTP, SQL Server thật và mock gửi thư. Kiểm tra đăng ký, trùng dữ liệu, OTP sai/hết hạn/đã dùng, giới hạn lượt thử, gửi lại, đặt lại mật khẩu, đăng nhập và đăng xuất. |
| Users và Products | Kiểm thử CRUD, tìm kiếm, phân trang, đếm sản phẩm, khóa ngoại, kiểm tra quyền backend và CSRF. Tài khoản bị vô hiệu hóa mất phiên sau khi cập nhật. |
| Gmail | Xác thực kết nối SMTP thật thành công. Gửi và nhận OTP thật còn chờ địa chỉ thử riêng vì địa chỉ SMTP hiện thuộc một tài khoản có sẵn trong `webst4`. |
| Cloudinary | Tải ảnh thật khi thêm Product, hiển thị URL trả HTTP 200, thay ảnh, giữ ảnh khi sửa không chọn file và xác nhận các ảnh thử đã bị xóa qua API. |
| Dữ liệu dùng chung | Sau khi dọn dữ liệu thử, còn 3 Users và 2 Roles. Products, OTP và tài khoản có tiền tố kiểm thử đều có 0 bản ghi. |


VD2 đã khởi động từ bản sao tạm với schema validate. Trang /login trả HTTP 200 và Hibernate kết nối được với webst4. VD1 đã được đối chiếu mapping Users/Roles với schema. Phiên chạy VD1 chưa được kiểm tra vì trình khởi tạo của VD1 có thể ghi tài khoản khi khởi động.