# TV2 — clone và chạy Client giao diện mới

Bản giao diện hai cột ngày **15/12/2026** nằm trên nhánh `main`. Cần **Git, JDK 17 (java/javac), Maven và desktop**. Máy chỉ chạy Client không cần MySQL hoặc cấu hình database.

## Clone mới và build Client

Chạy các lệnh giống nhau trong Terminal Ubuntu hoặc Windows PowerShell:

```bash
git clone https://github.com/tranvanvu06/Quizz-LAN-TCP.git
cd Quizz-LAN-TCP
mvn -pl QuizzClient -am verify "-Dclient.jar.output=dist/QuizzClient.jar"
java -Xmx256m -jar QuizzClient/dist/QuizzClient.jar
```

Build trên chính hệ điều hành sẽ chạy để Maven lấy thư viện native JavaFX phù hợp. Không cần build hoặc khởi động Server trên máy TV2 khi kết nối vào Server của máy A.

## Nếu đã clone trước đó

Lưu/commit thay đổi riêng trước khi cập nhật. Từ thư mục repository:

```bash
git switch main
git pull --ff-only origin main
mvn -pl QuizzClient -am verify "-Dclient.jar.output=dist/QuizzClient.jar"
java -Xmx256m -jar QuizzClient/dist/QuizzClient.jar
```

Nếu Git báo xung đột hoặc nhánh phân kỳ, giữ nguyên thay đổi riêng để tích hợp; không reset hay force-pull. Đóng JAR `dist` cũ trước khi build lại.

Lệnh `mvn verify` toàn project và `scripts/run-client.sh` cũ vẫn dùng JAR Client ở `bin`. JAR đó cũng có giao diện mới khi được build từ mã mới; đường `dist` ở hướng dẫn này dành cho bản build Client riêng. Không chạy nhầm JAR từ lần build trước.

## Kết nối cùng một ca thi qua LAN

1. Máy A mở Server, chọn đề/nhóm và mở ca; ghi **IP LAN của A, cổng TCP, mã ca**.
2. TV2 nhập ba giá trị này trên form Client; dùng StudentID và mật khẩu do giám thị cấp, thuộc đúng nhóm ca.
3. Hai Client dùng **hai tài khoản khác nhau**. IP trên TV2 là IP LAN của A; `127.0.0.1` chỉ dùng khi Client và Server cùng máy.
4. Tick xác nhận sau khi đọc thông báo, chọn **Đăng nhập / Tiếp tục bài**. Đợi giám thị bắt đầu ca.
5. Câu hỏi/phương án ở trái; đồng hồ, tiến độ, lưới số câu và Nộp bài ở phải. Chờ **Đã lưu trên Server** trước khi kết luận lựa chọn đã được lưu.

Clone code không sao chép database hoặc mật khẩu của máy A. Tài khoản thử chuyển riêng; không cần gửi PIN workspace hoặc cấu hình MySQL cho Client.

Để TV2 tự chạy cả Server và Client trên dữ liệu DEMO riêng, xem [hướng dẫn thử một máy/hai máy](thu-hai-may-lan.md). Hướng dẫn tạo MySQL DEMO tự động hiện dành cho Ubuntu; chưa kiểm chứng trên Windows.

## Tài liệu và ảnh

- [Cách sử dụng giao diện, lưu/nộp/khôi phục](../QuizzClient/UI-CLIENT.md).
- [Ảnh GUI và kiểm thử 10/24/64 câu](../QuizzClient/ui-evidence/README.md).

Đã kiểm thử GUI trực tiếp trên Ubuntu và TCP với DEMO riêng. Chưa kiểm chứng trực tiếp Windows hoặc LAN giữa hai máy vật lý. Protocol v2 hiện không gửi họ tên/điểm tối đa nên Client dùng StudentID đã xác thực và điểm Server trả về.
