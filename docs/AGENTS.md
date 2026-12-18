# Quy ước dự án

- Java 17, Spring Boot 3, Spring Data JPA, MySQL 8, React 18 và Vite. Giữ cấu trúc controller/service/repository/model/dto hiện có.
- Tên lớp, biến, hàm, bảng và cột bằng tiếng Anh. Tiền và điểm là số nguyên.
- Nguồn dữ liệu ngày hiện tại là OrderService.getToday() (LAUNDRYGO_TODAY, 2026-12-22). Không sửa cấu hình ngày, không dùng ngày máy.
- Kiểm tra mọi đầu vào tại backend; lỗi nghiệp vụ dùng ApiException và JSON {"error":"..."}, mã 400/404/409.
- Giá, sức chứa, điểm và đơn được đọc từ MySQL. Không viết cứng ID hoặc dữ liệu mẫu trong nghiệp vụ.
- Giữ nguyên API tạo đơn và danh mục; bộ lọc kết hợp theo AND, danh sách đơn tăng dần theo ID.
- Dời lịch và ghi lịch sử phải cùng giao dịch; lấy đồ và cập nhật điểm khách cũng vậy. Kiểm tra lại trạng thái trước khi ghi.
- Schema mới phải tương thích init.sql gốc và được Hibernate tạo/cập nhật khi khởi động. Không bịa lịch sử cho đơn mẫu đã dời trước đó.
- React gọi API thật, hiển thị lỗi và làm mới dữ liệu từ server sau thao tác.
- Kiểm thử mỗi giai đoạn bằng HTTP và giao diện; ghi đầu vào, mã HTTP và kết quả thật vào submission.md.
- Commit theo giai đoạn; không commit .env, build, .gradle, node_modules hoặc dist. Giữ nguyên sample-agent.diff.
