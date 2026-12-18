# Đặc tả LaundryGo

## 1. Quy tắc chung
TODAY lấy từ cấu hình, mặc định 2026-12-22. Mỗi ngày mỗi dịch vụ có giới hạn kg lấy từ DB; cộng tất cả đơn cùng dịch vụ/ngày trừ CANCELLED. Bằng sức chứa hợp lệ. Phí giữ đồ F(0)=0; F(d)=6000+9000*(d-1) nếu d>=1. Dữ liệu tiền và điểm nguyên.

## 2. Lọc và giặt xong (4.1)
GET /api/orders?status=&serviceType=&washDate= kết hợp AND, trả orders tăng dần theo ID. Không truyền hoặc rỗng nghĩa là không lọc; enum sai hoặc ngày không đúng YYYY-MM-DD/ngày lịch không hợp lệ trả 400.
POST /api/orders/{id}/ready: 404 nếu không có đơn; 409 nếu trạng thái khác RECEIVED hoặc washDate>TODAY. Thành công trả order, đặt READY và pickupDeadline=TODAY+2.

## 3. Dời lịch (4.2)
POST /api/orders/{id}/reschedule với {"newWashDate":"YYYY-MM-DD"}. Ngày sai, bằng/trước ngày cũ hoặc dời trên 5 ngày: 400. Không tìm thấy: 404. Khác RECEIVED, ngày cũ <= TODAY, đã dời 2 lần hoặc vượt sức chứa: 409.
Thành công cập nhật washDate, tăng rescheduleCount, cộng F(movedDays) vào rescheduleFee và tạo một bản ghi reschedule_logs (order_id, old_wash_date, new_wash_date, moved_days, fee, created_at). Trả order, fee, history theo thứ tự ID. GET /api/orders/{id} trả order và history; đơn mẫu lịch sử cũ không có bản ghi chi tiết nên trả lịch sử thực tế đã ghi.
Ca biên: #5 sang 27/12 vượt 30 kg; #6 hết lượt; #1 tới ngày; #10 CANCELLED; cùng ngày 400. Dời 1 ngày 6000, 2 ngày 15000, 5 ngày 42000.

## 4. Lấy đồ (4.3)
POST /api/orders/{id}/pickup với paymentMethod bắt buộc CASH hoặc CARD; thiếu/sai 400. Không tìm thấy 404; khác READY 409. lateDays=max(0,TODAY-pickupDeadline), storageFee=min(F(lateDays),washFee). Đúng hạn pointsEarned=washFee/10000 lấy phần nguyên, trễ 0 điểm. Cộng vào customers.points và lưu paymentMethod, storageFee, pointsEarned, pickedUpDate=TODAY, status=PICKED_UP cùng giao dịch. Trả order. Đơn PICKED_UP không dời, không giặt xong, không lấy lần nữa.

### 4.1. Quyết định thất lạc một phần
Câu hỏi: khách đến lấy nhưng một phần đồ chưa tìm thấy thì thu tiền, bồi thường, tính điểm thế nào?
Quyết định: request có trường optional partialLoss (mặc định false). Nếu true và đơn READY, trả 409 thông báo chưa thể bàn giao; giữ READY, chưa thu tiền, chưa cộng điểm, chưa ghi ngày lấy. Không tự động giảm tiền hay bồi thường; nhân viên xử lý ngoài hệ thống, sau khi giải quyết thực hiện pickup bình thường.
Lý do: chưa bàn giao đủ đồ nên tránh xác nhận giao dịch hoàn tất hoặc ghi doanh thu, điểm sai.
Ca kiểm: #12 READY, gửi CASH và partialLoss=true -> 409; vẫn READY, phí/điểm/ngày lấy chưa thay đổi. Gửi bình thường sau đó -> PICKED_UP, 14 điểm.

## 5. Báo cáo
GET /api/reports/customers?from=YYYY-MM-DD&to=YYYY-MM-DD, bắt buộc hai ngày hợp lệ, from<=to, nếu sai 400. Chỉ PICKED_UP và pickedUpDate trong khoảng kể cả hai đầu. Nhóm theo customer ID, mỗi dòng customerId, customerName, orderCount, lateCount, totalAmount=sum(washFee+rescheduleFee+storageFee), tăng dần customerId. Không có khách phù hợp trả danh sách rỗng.

## 6. Giao diện
Bổ sung lọc dịch vụ, nút Giặt xong, Dời lịch, lịch sử, lấy đồ với hình thức thanh toán và tùy chọn thất lạc, báo cáo hai ngày. Hiển thị thông báo thành công/lỗi, làm mới bảng và dữ liệu khách sau mỗi giao dịch. Giữ tạo đơn.

## 7. Phạm vi không làm
Không thêm xác thực, xếp hạng khách, quản lý kho, hủy đơn, tích hợp cổng thanh toán hay quy trình bồi thường. Không sửa sample-agent.diff hoặc dữ liệu mẫu để làm đẹp kết quả.
