# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 12
- **Họ và tên:** Nguyễn Duy Mạnh
- **Lớp:** HN-KS24-CNTT3
- **Link repository GitHub:** https://github.com/DynamicND/HN-KS24-CNTT3_AIDD_Hackathon_01_De12
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** JDK 17.0.12, Node.js v24.8.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

- `docs/AGENTS.md`: quy ước dự án và kiểm chứng.
- `docs/spec.md`: đặc tả nghiệp vụ, trường hợp biên, phạm vi không làm.
- `docs/plan.md`: kế hoạch chia giai đoạn và cách kiểm.
- Quyết định thất lạc đồ một phần: `docs/spec.md`, mục 4.1 trong phần Lấy đồ. Khi khách báo thất lạc, đơn giữ READY, chưa thu tiền hoặc cộng điểm, chờ nhân viên xử lý sự cố trước khi bàn giao.
- Commit tài liệu chuẩn bị: `63488b5`, sau commit starter kit nguyên bản `84913cc`, trước các commit triển khai chức năng.

### Môi trường và cách chạy bằng chứng

Chạy thực tế ngày 18/12/2026 trên Windows, Java 17.0.12, Node.js 24.8.0, Spring Boot 3.3.5, MySQL 8.4.13 và Vite 5.4.21. Ngày nghiệp vụ lấy từ cấu hình là 2026-12-22. MySQL của máy từ chối mật khẩu trong .env, nên dùng container MySQL 8.4 kiểm thử riêng, chỉ bind loopback cổng 33307. Tệp init.sql gốc được nạp trong container này và không sửa dữ liệu mẫu trong repository.

Lệnh thực tế (tại thư mục cha của starter-kit):

```powershell
docker run -d --rm --name laundrygo-exam12-verification -p 127.0.0.1:33307:3306 -e MYSQL_ALLOW_EMPTY_PASSWORD=yes -e MYSQL_ROOT_HOST=% mysql:8.4
Get-Content starter-kit/laundrygo-orders/database/init.sql -Raw | docker exec -i laundrygo-exam12-verification mysql -uroot
docker exec laundrygo-exam12-verification mysql -uroot -N -e 'SELECT VERSION(), COUNT(*) FROM laundrygo_db.laundry_orders;'
```

```text
8.4.13  22
```

Chạy Backend từ laundrygo-orders/backend:

```powershell
$env:JAVA_HOME='D:/Java'
$env:PATH='D:/Java/bin;'+$env:PATH
$env:DB_URL='jdbc:mysql://127.0.0.1:33307/laundrygo_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
$env:DB_USERNAME='root'
.\gradlew.bat --offline --no-daemon bootRun '--args=--spring.datasource.password='
```

```text
> Task :compileJava
> Task :bootRun
:: Spring Boot :: (v3.3.5)
Tomcat started on port 8080 (http) with context path '/'
Started LaundryGoApplication in 5.728 seconds (process running for 6.253)
```

Chạy Frontend từ laundrygo-orders/frontend:

```powershell
npm.cmd ci
npm.cmd run dev -- --host 127.0.0.1
```

```text
VITE v5.4.21 ready in 964 ms
Local: http://127.0.0.1:5173/
```

Các bảng bên dưới ghi 54 HTTP request thực tế theo thứ tự thực hiện với base URL `http://127.0.0.1:8080/api`, body JSON với Content-Type application/json. Phần kết quả hiển thị các trường đã đối chiếu từ response (các trường không liên quan được lược bỏ); các assertion đều đạt. Ví dụ tái hiện một ca:

```powershell
curl.exe -i 'http://127.0.0.1:8080/api/orders?status=DONE'
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Lọc đơn, lọc theo dịch vụ, giặt xong)

| Request | HTTP | Response (selected fields) |
|---|---:|---|
| `GET /health` | 200 | `{"today":"2026-12-22","ok":true}` |
| `GET /orders` | 200 | `{"count":22}` |
| `GET /orders?status=DONE` | 400 | `{"error":"Invalid status filter"}` |
| `GET /orders?washDate=2026-13-01` | 400 | `{"error":"washDate is not a valid calendar date"}` |
| `GET /orders?washDate=2026-02-30` | 400 | `{"error":"washDate is not a valid calendar date"}` |
| `GET /orders?serviceType=BAD` | 400 | `{"error":"Invalid serviceType filter"}` |
| `GET /orders?status=RECEIVED&serviceType=WASH_FOLD&washDate=2026-12-27` | 200 | `[8,9]` |
| `GET /orders?status=READY&serviceType=DRY_CLEAN` | 200 | `[13]` |
| `POST /orders/2/ready` `{}` | 409 | `{"error":"Only received orders whose wash date has arrived can be marked ready"}` |
| `POST /orders/12/ready` `{}` | 409 | `{"error":"Only received orders whose wash date has arrived can be marked ready"}` |
| `POST /orders/99999/ready` `{}` | 404 | `{"error":"Order not found"}` |
| `POST /orders/3/ready` `{}` | 200 | `{"id":3,"status":"READY","washDate":"2026-12-21","pickupDeadline":"2026-12-24","rescheduleCount":0,"rescheduleFee":0,"storageFee":0,"pointsEarned":0,"paymentMethod":null,"pickedUpDate":null}` |

---

## 3. Bằng chứng chạy thật – mục 4.2 (Dời lịch và lịch sử)

Trong kiểm thử #2, tạo thêm đơn DRY_CLEAN 3 kg ngày 25/12 (#23) trước khi dời #2 (3 kg). Tổng 6 + 3 + 3 = 12 kg đúng sức chứa, đơn #10 CANCELLED không tính. Dời #2 thành công, tạo thêm 1 kg bị chặn. Ca #1 được thử dời khi vẫn RECEIVED vào đúng ngày giặt rồi mới giặt xong.

| Request | HTTP | Response (selected fields) |
|---|---:|---|
| `POST /orders/5/reschedule` `{"newWashDate":"2026-12-27"}` | 409 | `{"error":"Daily capacity of this service is full on the new day"}` |
| `POST /orders/6/reschedule` `{"newWashDate":"2026-12-28"}` | 409 | `{"error":"Maximum reschedule limit (2) reached"}` |
| `POST /orders/1/reschedule` `{"newWashDate":"2026-12-23"}` | 409 | `{"error":"Only received orders with a future wash date can be rescheduled"}` |
| `POST /orders/1/ready` `{}` | 200 | `{"id":1,"status":"READY","washDate":"2026-12-22","pickupDeadline":"2026-12-24","rescheduleCount":0,"rescheduleFee":0,"storageFee":0,"pointsEarned":0,"paymentMethod":null,"pickedUpDate":null}` |
| `POST /orders/10/reschedule` `{"newWashDate":"2026-12-26"}` | 409 | `{"error":"Only RECEIVED orders can be rescheduled"}` |
| `POST /orders/99999/reschedule` `{"newWashDate":"2026-12-26"}` | 404 | `{"error":"Order not found"}` |
| `POST /orders/2/reschedule` `{"newWashDate":"2026-02-30"}` | 400 | `{"error":"newWashDate is not a valid calendar date"}` |
| `POST /orders/2/reschedule` `{"newWashDate":"2026-12-24"}` | 400 | `{"error":"newWashDate must be 1 to 5 days after washDate"}` |
| `POST /orders/2/reschedule` `{"newWashDate":"2026-12-23"}` | 400 | `{"error":"newWashDate must be 1 to 5 days after washDate"}` |
| `POST /orders/2/reschedule` `{"newWashDate":"2026-12-30"}` | 400 | `{"error":"newWashDate must be 1 to 5 days after washDate"}` |
| `POST /orders` `{"customerId":1,"serviceType":"DRY_CLEAN","weightKg":3,"washDate":"2026-12-25"}` | 201 | `{"id":23,"status":"RECEIVED","washDate":"2026-12-25","pickupDeadline":null,"rescheduleCount":0,"rescheduleFee":0,"storageFee":0,"pointsEarned":0,"paymentMethod":null,"pickedUpDate":null}` |
| `POST /orders/2/reschedule` `{"newWashDate":"2026-12-25"}` | 200 | `{"fee":6000,"order":{"id":2,"status":"RECEIVED","washDate":"2026-12-25","pickupDeadline":null,"rescheduleCount":1,"rescheduleFee":6000,"storageFee":0,"pointsEarned":0,"paymentMethod":null,"pickedUpDate":null},"history":[{"id":1,"orderId":2,"oldWashDate":"2026-12-24","newWashDate":"2026-12-25","movedDays":1,"fee":6000,"createdAt":"2026-12-22"}]}` |
| `POST /orders/4/reschedule` `{"newWashDate":"2026-12-24"}` | 200 | `{"fee":6000,"order":{"id":4,"status":"RECEIVED","washDate":"2026-12-24","pickupDeadline":null,"rescheduleCount":1,"rescheduleFee":6000,"storageFee":0,"pointsEarned":0,"paymentMethod":null,"pickedUpDate":null},"history":[{"id":2,"orderId":4,"oldWashDate":"2026-12-23","newWashDate":"2026-12-24","movedDays":1,"fee":6000,"createdAt":"2026-12-22"}]}` |
| `POST /orders/4/reschedule` `{"newWashDate":"2026-12-26"}` | 200 | `{"fee":15000,"order":{"id":4,"status":"RECEIVED","washDate":"2026-12-26","pickupDeadline":null,"rescheduleCount":2,"rescheduleFee":21000,"storageFee":0,"pointsEarned":0,"paymentMethod":null,"pickedUpDate":null},"history":[{"id":2,"orderId":4,"oldWashDate":"2026-12-23","newWashDate":"2026-12-24","movedDays":1,"fee":6000,"createdAt":"2026-12-22"},{"id":3,"orderId":4,"oldWashDate":"2026-12-24","newWashDate":"2026-12-26","movedDays":2,"fee":15000,"createdAt":"2026-12-22"}]}` |
| `POST /orders/4/reschedule` `{"newWashDate":"2026-12-27"}` | 409 | `{"error":"Maximum reschedule limit (2) reached"}` |
| `POST /orders/5/reschedule` `{"newWashDate":"2026-12-28"}` | 200 | `{"fee":24000,"order":{"id":5,"status":"RECEIVED","washDate":"2026-12-28","pickupDeadline":null,"rescheduleCount":1,"rescheduleFee":24000,"storageFee":0,"pointsEarned":0,"paymentMethod":null,"pickedUpDate":null},"history":[{"id":4,"orderId":5,"oldWashDate":"2026-12-25","newWashDate":"2026-12-28","movedDays":3,"fee":24000,"createdAt":"2026-12-22"}]}` |
| `POST /orders/7/reschedule` `{"newWashDate":"2026-12-30"}` | 200 | `{"fee":33000,"order":{"id":7,"status":"RECEIVED","washDate":"2026-12-30","pickupDeadline":null,"rescheduleCount":1,"rescheduleFee":33000,"storageFee":0,"pointsEarned":0,"paymentMethod":null,"pickedUpDate":null},"history":[{"id":5,"orderId":7,"oldWashDate":"2026-12-26","newWashDate":"2026-12-30","movedDays":4,"fee":33000,"createdAt":"2026-12-22"}]}` |
| `POST /orders/8/reschedule` `{"newWashDate":"2027-01-01"}` | 200 | `{"fee":42000,"order":{"id":8,"status":"RECEIVED","washDate":"2027-01-01","pickupDeadline":null,"rescheduleCount":1,"rescheduleFee":42000,"storageFee":0,"pointsEarned":0,"paymentMethod":null,"pickedUpDate":null},"history":[{"id":6,"orderId":8,"oldWashDate":"2026-12-27","newWashDate":"2027-01-01","movedDays":5,"fee":42000,"createdAt":"2026-12-22"}]}` |
| `GET /orders/4` | 200 | `[{"id":2,"orderId":4,"oldWashDate":"2026-12-23","newWashDate":"2026-12-24","movedDays":1,"fee":6000,"createdAt":"2026-12-22"},{"id":3,"orderId":4,"oldWashDate":"2026-12-24","newWashDate":"2026-12-26","movedDays":2,"fee":15000,"createdAt":"2026-12-22"}]` |
| `POST /orders` `{"customerId":1,"serviceType":"DRY_CLEAN","weightKg":1,"washDate":"2026-12-25"}` | 409 | `{"error":"Daily machine capacity of this service is full on that day"}` |

Đối chiếu trực tiếp bảng lịch sử trong MySQL sau kiểm thử giao diện:

```sql
SELECT order_id,old_wash_date,new_wash_date,moved_days,fee,created_at
FROM reschedule_logs ORDER BY id;
```

```text
2	2026-12-24	2026-12-25	1	6000	2026-12-22
4	2026-12-23	2026-12-24	1	6000	2026-12-22
4	2026-12-24	2026-12-26	2	15000	2026-12-22
5	2026-12-25	2026-12-28	3	24000	2026-12-22
7	2026-12-26	2026-12-30	4	33000	2026-12-22
8	2026-12-27	2027-01-01	5	42000	2026-12-22
16	2026-12-23	2026-12-24	1	6000	2026-12-22
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Lấy đồ và báo cáo)

| Request | HTTP | Response (selected fields) |
|---|---:|---|
| `GET /reports/customers?from=2026-12-10&to=2026-12-21` | 200 | `{"customers":[{"customerId":1,"customerName":"Nguyen Thi Lan","orderCount":1,"lateCount":0,"totalAmount":150000},{"customerId":2,"customerName":"Tran Van Hung","orderCount":1,"lateCount":1,"totalAmount":81000},{"customerId":5,"customerName":"Vo Thu Trang","orderCount":2,"lateCount":0,"totalAmount":270000},{"customerId":6,"customerName":"Dang Gia Bao","orderCount":1,"lateCount":1,"totalAmount":213000}]}` |
| `GET /reports/customers?from=2026-12-10` | 400 | `{"error":"to must be a valid YYYY-MM-DD date"}` |
| `GET /reports/customers?to=2026-12-21` | 400 | `{"error":"from must be a valid YYYY-MM-DD date"}` |
| `GET /reports/customers?from=2026-12-30&to=2026-12-21` | 400 | `{"error":"from must be on or before to"}` |
| `GET /reports/customers?from=2026-02-30&to=2026-12-21` | 400 | `{"error":"from is not a valid calendar date"}` |
| `POST /orders/12/pickup` `{}` | 400 | `{"error":"paymentMethod must be CASH or CARD"}` |
| `POST /orders/12/pickup` `{"paymentMethod":"OTHER"}` | 400 | `{"error":"paymentMethod must be CASH or CARD"}` |
| `POST /orders/2/pickup` `{"paymentMethod":"CASH"}` | 409 | `{"error":"Only READY orders can be picked up"}` |
| `POST /orders/99999/pickup` `{"paymentMethod":"CASH"}` | 404 | `{"error":"Order not found"}` |
| `POST /orders/12/pickup` `{"paymentMethod":"CASH","partialLoss":true}` | 409 | `{"error":"Partial loss: resolve the issue before confirming pickup"}` |
| `GET /orders/12` | 200 | `{"id":12,"status":"READY","washDate":"2026-12-20","pickupDeadline":"2026-12-22","rescheduleCount":0,"rescheduleFee":0,"storageFee":0,"pointsEarned":0,"paymentMethod":null,"pickedUpDate":null}` |
| `GET /customers` | 200 | `{"id":6,"name":"Dang Gia Bao","points":60}` |
| `POST /orders/12/pickup` `{"paymentMethod":"CASH"}` | 200 | `{"id":12,"status":"PICKED_UP","washDate":"2026-12-20","pickupDeadline":"2026-12-22","rescheduleCount":0,"rescheduleFee":0,"storageFee":0,"pointsEarned":14,"paymentMethod":"CASH","pickedUpDate":"2026-12-22"}` |
| `POST /orders/13/pickup` `{"paymentMethod":"CARD"}` | 200 | `{"id":13,"status":"PICKED_UP","washDate":"2026-12-18","pickupDeadline":"2026-12-20","rescheduleCount":0,"rescheduleFee":0,"storageFee":15000,"pointsEarned":0,"paymentMethod":"CARD","pickedUpDate":"2026-12-22"}` |
| `POST /orders/14/pickup` `{"paymentMethod":"CASH"}` | 200 | `{"id":14,"status":"PICKED_UP","washDate":"2026-12-16","pickupDeadline":"2026-12-18","rescheduleCount":0,"rescheduleFee":0,"storageFee":33000,"pointsEarned":0,"paymentMethod":"CASH","pickedUpDate":"2026-12-22"}` |
| `POST /orders/15/pickup` `{"paymentMethod":"CARD"}` | 200 | `{"id":15,"status":"PICKED_UP","washDate":"2026-12-13","pickupDeadline":"2026-12-15","rescheduleCount":0,"rescheduleFee":0,"storageFee":40000,"pointsEarned":0,"paymentMethod":"CARD","pickedUpDate":"2026-12-22"}` |
| `POST /orders/3/pickup` `{"paymentMethod":"CARD"}` | 200 | `{"id":3,"status":"PICKED_UP","washDate":"2026-12-21","pickupDeadline":"2026-12-24","rescheduleCount":0,"rescheduleFee":0,"storageFee":0,"pointsEarned":12,"paymentMethod":"CARD","pickedUpDate":"2026-12-22"}` |
| `GET /customers` | 200 | `{"id":6,"name":"Dang Gia Bao","points":74}` |
| `POST /orders/12/pickup` `{"paymentMethod":"CASH"}` | 409 | `{"error":"Only READY orders can be picked up"}` |
| `POST /orders/12/ready` `{}` | 409 | `{"error":"Only received orders whose wash date has arrived can be marked ready"}` |
| `POST /orders/12/reschedule` `{"newWashDate":"2026-12-21"}` | 409 | `{"error":"Only RECEIVED orders can be rescheduled"}` |
| `GET /reports/customers?from=2026-12-22&to=2026-12-22` | 200 | `{"customers":[{"customerId":1,"customerName":"Nguyen Thi Lan","orderCount":1,"lateCount":1,"totalAmount":150000},{"customerId":2,"customerName":"Tran Van Hung","orderCount":1,"lateCount":1,"totalAmount":213000},{"customerId":3,"customerName":"Le Minh Chau","orderCount":2,"lateCount":1,"totalAmount":200000},{"customerId":6,"customerName":"Dang Gia Bao","orderCount":1,"lateCount":0,"totalAmount":140000}]}` |

### Ca bổ sung: trễ đúng một ngày

Ca riêng trên database kiểm thử, sau khi #1 đã chuyển READY. Tạo fixture hạn lấy trước TODAY một ngày để kiểm tra mức phí 6.000.

```sql
UPDATE laundry_orders SET pickup_deadline='2026-12-21'
WHERE id=1 AND status='READY';
```

```powershell
Invoke-RestMethod -Method Post -Uri 'http://127.0.0.1:8080/api/orders/1/pickup' -ContentType 'application/json' -Body '{"paymentMethod":"CARD"}'
```

Kết quả HTTP 200:

```json
{"id":1,"status":"PICKED_UP","pickupDeadline":"2026-12-21","storageFee":6000,"pointsEarned":0,"paymentMethod":"CARD","pickedUpDate":"2026-12-22"}
```

Đối chiếu thanh toán, điểm và phí lưu kho trong MySQL:

```sql
SELECT id,status,payment_method,points_earned,storage_fee,picked_up_date
FROM laundry_orders WHERE id IN (12,13,14,15,24) ORDER BY id;
SELECT id,points FROM customers WHERE id=6;
```

```text
12	PICKED_UP	CASH	14	0	2026-12-22
13	PICKED_UP	CARD	0	15000	2026-12-22
14	PICKED_UP	CASH	0	33000	2026-12-22
15	PICKED_UP	CARD	0	40000	2026-12-22
24	PICKED_UP	CASH	2	0	2026-12-22
6	74
```

### Kiểm thử dữ liệu khác và yêu cầu đồng thời

Trên bản sao riêng, sau khi hoàn thành tất cả ca dữ liệu gốc:

```sql
UPDATE service_types SET price_per_kg=23750,daily_capacity_kg=17
WHERE code='WASH_FOLD';
```

```text
Changed WASH_FOLD in test DB: pricePerKg=23750; dailyCapacityKg=17.
Two concurrent creates, 10 kg each on 2026-12-31: HTTP [409, 201]; washFee=237500
Concurrent pickup #26 twice and #27: HTTP [409, 200, 200]; customer #3 points 12 -> 23 (+4,+7 exactly once).
Concurrent reschedule two 9 kg orders into 2027-01-04 (17 kg capacity): HTTP [409, 200]
```

### Kiểm thử Frontend trên Chrome

Dùng Chrome headless qua Playwright, mở http://127.0.0.1:5173, thực hiện tương tác thật với các form, nút và bảng; các POST/GET đi qua Vite proxy tới Backend. Sau POST chờ dữ liệu cập nhật, tải lại trang rồi mở lại lịch sử. Kết quả thực tế:

```text
Lọc RECEIVED + WASH_FOLD: 4 dòng phù hợp
Dời lịch thành công, phí
Tải lại trang, lịch sử đơn #16 giữ nguyên.
Đã tạo đơn #24
Đã giặt xong đơn #24
Đã nhận đồ đơn #24
Báo cáo từ 10–21/12: 1Nguyen Thi Lan10150.000 VND | 2Tran Van Hung1181.000 VND | 5Vo Thu Trang20270.000 VND | 6Dang Gia Bao11213.000 VND
Console/pageerror: 0
```

Chi tiết các dòng báo cáo trên DOM theo thứ tự mã khách: 1 (1 đơn, 0 trễ, 150.000đ), 2 (1 đơn, 1 trễ, 81.000đ), 5 (2 đơn, 0 trễ, 270.000đ), 6 (1 đơn, 1 trễ, 213.000đ). Ca lấy đồ #24 dùng CASH, trạng thái PICKED_UP, phí lưu kho 0 và +2 điểm. Ca dời #16 ngày 23/12 sang 24/12 ghi phí 6.000, mở lại lịch sử sau reload vẫn thấy bản ghi. Trong ca thành công, Chrome Console/pageerror = 0.

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `markReady`: `ChronoUnit.DAYS.between(order.getWashDate(), today)` rồi `if (daysUntilWash > 0)` | #3 ngày 21/12 cho hiệu +1 nên bị từ chối mặc dù đã đến ngày; #2 ngày 24/12 cho hiệu -2 nên được chuyển READY sớm. | Dùng `if (order.getWashDate().isAfter(today))` trả 409; chỉ khi washDate <= TODAY mới cho phép. |
| 2 | `rescheduleOrder`: không kiểm tra `order.getStatus() == OrderStatus.RECEIVED`. | #10 CANCELLED, ngày 25/12 dời sang 26/12 (1 ngày) lọt các điều kiện ngày, lượt và sức chứa, bị ghi thay đổi/lịch sử trái nghiệp vụ. | Sau khi tìm đơn, trả 409 nếu `order.getStatus() != OrderStatus.RECEIVED`. |
| 3 | `int fee = LOW_DAILY_HOLDING_FEE * movedDays;` rồi cộng `HIGH_DAILY_HOLDING_FEE * (movedDays - LOW_FEE_DAYS)`. | #5 ngày 25/12 dời sang 28/12 (3 ngày), mã sai tính 18.000 + 18.000 = 36.000; phải là 24.000. | Với 1–5 ngày, phí = 6.000 + 9.000 × (movedDays - 1), tức chỉ một ngày đầu tiên 6.000. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

### Build Frontend cuối

```text
> laundrygo-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.47 kB │ gzip:  0.31 kB
dist/assets/index-CVsx41nt.css    1.20 kB │ gzip:  0.56 kB
dist/assets/index-DlvanQQ9.js   152.43 kB │ gzip: 48.81 kB
✓ built in 629ms
```

### Git

Kết quả kiểm tra tại commit `a4228c6` sau khi commit mã nguồn, tài liệu và bằng chứng, ngay trước commit bổ sung nhật ký Git cuối.

```text
$ git log --oneline
a4228c6 docs: record verified API browser and database evidence
8d24614 fix: harden concurrent operations and verify browser integration
c0a68fc feat: implement pickup rewards and customer report
cf2d8d3 feat: implement rescheduling and persistent history
1ad2b33 feat: fix filters and implement ready action
63488b5 docs: define project rules, specification and plan
84913cc Initial Commit

$ git diff --stat 84913cc HEAD
 docs/AGENTS.md                                     |  13 ++
 docs/plan.md                                       |   8 +
 docs/spec.md                                       |  31 +++
 .../main/java/com/laundrygo/config/CorsConfig.java |   2 +-
 .../com/laundrygo/controller/OrderController.java  |  24 ++-
 .../com/laundrygo/controller/ReportController.java |  23 ++
 .../java/com/laundrygo/dto/CustomerReportRow.java  |   3 +
 .../java/com/laundrygo/dto/PickupOrderRequest.java |   3 +
 .../com/laundrygo/dto/RescheduleOrderRequest.java  |   3 +
 .../java/com/laundrygo/model/LaundryOrder.java     |   7 +
 .../java/com/laundrygo/model/PaymentMethod.java    |   5 +
 .../java/com/laundrygo/model/RescheduleLog.java    |  49 +++++
 .../repository/LaundryOrderRepository.java         |  11 +
 .../repository/RescheduleLogRepository.java        |   9 +
 .../java/com/laundrygo/service/OrderService.java   | 158 +++++++++++++-
 laundrygo-orders/frontend/index.html               |   1 +
 laundrygo-orders/frontend/src/App.jsx              | 149 ++++++++++++-
 laundrygo-orders/frontend/src/api/ordersApi.js     |  24 ++-
 laundrygo-orders/frontend/src/styles.css           |   9 +-
 submission.md                                      | 240 ++++++++++++++++++---
 20 files changed, 727 insertions(+), 45 deletions(-)

$ git status
On branch master
nothing to commit, working tree clean
```

Thay đổi tập trung vào tài liệu, phiếu nộp, các lớp Backend phục vụ nghiệp vụ và mã Frontend. `init.sql`, `sample-agent.diff` và cấu hình .env không thay đổi trong Git. Kiểm tra `git ls-files` xác nhận không có .env, build, .gradle, node_modules hoặc dist được theo dõi. Repository hiện đang ở máy cục bộ theo yêu cầu, chưa push GitHub.
