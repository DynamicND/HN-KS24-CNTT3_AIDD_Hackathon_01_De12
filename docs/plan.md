# Kế hoạch

1. Xác nhận commit starter kit gốc; xác định tài liệu quy ước, đặc tả và kế hoạch. Kiểm: git log, git status.
2. Chạy MySQL với init.sql gốc, Backend qua gradlew.bat bootRun, Frontend qua npm install/npm run dev. Kiểm /api/health, ngày TODAY và danh sách 22 đơn.
3. Làm mục 4.1 Backend và React. Kiểm lọc hợp lệ/kết hợp, enum/ngày sai, giặt xong thành công/chưa tới hạn/sai trạng thái/không tồn tại. Commit.
4. Làm mục 4.2: bảng lịch sử, transactional, cập nhật UI. Kiểm phí 1–5 ngày, biên sức chứa, giới hạn lượt, ngày sai, trạng thái, đọc lịch sử sau tải lại. Commit.
5. Làm mục 4.3: thanh toán, điểm, thất lạc và báo cáo. Kiểm đủ các mức trễ, phí chạm trần, cộng điểm, paymentMethod sai, trạng thái, báo cáo đúng/sai. Commit.
6. Kiểm tích hợp qua giao diện và backend, xây dựng frontend, điền submission.md bằng kết quả thực tế, phản biện 3 lỗi sample-agent.diff. Kiểm git diff --stat, git status, không lộ .env. Commit bàn giao.
