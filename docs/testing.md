# Build và kiểm thử

Từ thư mục gốc, với JDK 17 và Maven:

```bash
mvn verify
```

Không bật các biến `QUIZZ_*_TEST` hoặc `QUIZZ_TEST_DB_*` trỏ môi trường vận hành. Các test integration/GUI được đánh dấu điều kiện và mặc định bỏ qua nếu thiếu cấu hình thử riêng. Không gọi trực tiếp test ghi dữ liệu với cấu hình QuizzDB thật.

## Test database riêng

Nếu đã có `mysqld`, `mysql`, `mysqladmin` và Maven, script tạo instance MySQL/schema thử mới, không dùng cấu hình Server thật:

```bash
python3 scripts/verify-stage2.py --phase core --online --bounded-memory
```

Script tạo `QuizzTest_*`, cấu hình và mật khẩu ngẫu nhiên ngoài Git; dừng instance do chính script tạo khi kết thúc. Không reset database cũ, không cài phần mềm hoặc thay cấu hình MySQL hệ thống. Log và thư mục data thử được giữ lại để kiểm tra; không đưa vào Git.

Nếu có desktop/DISPLAY, chạy bước GUI riêng sau khi core đạt:

```bash
python3 scripts/verify-stage2.py --phase gui --online --bounded-memory
```

Bước GUI mở các cửa sổ JavaFX và kiểm tra luồng hiện có. Chạy tuần tự; không coi một lệnh bị ngắt hoặc chỉ build thành công là GUI đạt. Các script dùng cache Maven offline mặc định; `--online` cho phép tải dependency khi chưa cache. `--bounded-memory` giới hạn heap theo các mức ghi trong trợ giúp; hãy kiểm tra tài nguyên máy trước khi chạy.

## Demo tương tác

```bash
python3 scripts/verify-stage2.py --demo --online --bounded-memory
```

Chế độ này build với `-DskipTests`, vì vậy **không phải kết quả kiểm thử tự động**. Nó tạo riêng 3 nhóm/30 sinh viên giả, 3 môn/60 câu/6 đề và credential demo, mở Server/Client. Chỉ đọc đường dẫn file PIN/tài khoản riêng tại máy, không in/chia sẻ nội dung. Chọn workspace theo chỉ dẫn terminal; mở ca mới, xác thực Client vào phòng chờ rồi mới bắt đầu giờ. Enter/Ctrl+C ở terminal dừng hai ứng dụng và MySQL demo.

Mặc định artifact ở thư mục tạm, có thể mất sau reboot. Muốn giữ bền vững, tạo thư mục riêng ngoài Git, chmod 700 và thêm `--directory /duong-dan-rieng`.

Các bài kiểm chứng copy/production cần manifest/evidence và quyền riêng. Chúng được giữ trong source để rà soát nhưng không phải suite mặc định và không có sẵn dữ liệu triển khai/tài khoản trong repository.
