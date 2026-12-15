# Giao diện Quizz Client — 15/12/2026

Thành viên 2 clone từ GitHub: xem [hướng dẫn Ubuntu/Windows](../docs/CHAY-CLIENT-MOI.md).

## Chạy bản mới

Từ thư mục gốc project, dùng Java 17 trở lên trên máy có môi trường desktop:

```bash
java -Xmx256m -jar QuizzClient/dist/QuizzClient.jar
```

Trên máy khác, chép JAR Client mới; nhập IP LAN của máy Server, cổng TCP và mã ca do giám thị cung cấp. Dùng `127.0.0.1` khi Client và Server cùng máy. Server hiện có tiếp tục dùng giao thức v2; Client không kết nối MySQL.

Build riêng Common và Client, xuất vào `dist`:

```bash
mvn -pl QuizzClient -am package \
  -Dclient.jar.output="$PWD/QuizzClient/dist/QuizzClient.jar"
```

Tùy chọn đường xuất chỉ thuộc POM Client. Không chạy build trên JAR đang được sử dụng; đóng bản `dist` trước khi build lại. JAR cũ ở `bin` và JAR Server không bị ghi đè trong lần nâng cấp này.

## Sử dụng

- **Đăng nhập:** điền mã sinh viên, mật khẩu, endpoint và mã ca. Đọc thông báo fullscreen/sự kiện cửa sổ/thời gian rồi tự tick xác nhận. Mật khẩu được xóa khỏi ô sau khi gửi xác thực; UI không ghi mật khẩu vào file hay log. Enter trong ô nhập chạy cùng kiểm tra hợp lệ và chặn đăng nhập lặp.
- **Phòng chờ:** chỉ hiển thị định danh đã xác thực và ca thi. Không có câu hỏi, lưới giả, đồng hồ giả hoặc thông báo đã lưu bài. Server bắt đầu ca thì Client chuyển sang làm bài/fullscreen như trước.
- **Làm bài:** nội dung và phương án ở cột trái; bấm radio hoặc hàng phương án để chọn. Có thể dùng Tab/Space. Nút Bỏ lựa chọn, Câu trước/Câu tiếp và lưới số câu giữ nguyên thứ tự snapshot. Cuộn nội dung câu và cuộn lưới độc lập.
- **Lưới câu:** chưa trả lời có viền xám; có lựa chọn có nền teal và dấu ✓; câu đang xem có viền xanh và dấu ›. Câu hiện tại vẫn hiện khi bật lọc câu chưa trả lời. Tiến độ tính lựa chọn hiện tại, **không đồng nghĩa đã lưu trên Server**.
- **Lưu:** chỉ hiện Đã lưu trên Server khi các thay đổi hiện tại đã được xác nhận. ACK cũ không xóa lựa chọn mới hoặc xác nhận thay cho nó. Nếu chưa xác nhận, có thể chọn lại để gửi hoặc đăng nhập lại để lấy dữ liệu Server đã giữ. Không bảo đảm khôi phục lựa chọn chưa ACK.
- **Nộp:** dialog báo số câu đã trả lời/còn trống và cảnh báo lưu chưa xác nhận. Enter mặc định tiếp tục làm bài. Service vẫn thực hiện hàng đợi/barrier lưu trước nộp. Trong lúc nộp, nút bị khóa. Chỉ hiển thị kết quả sau state chính thức.
- **Mất mạng/kết quả nộp chưa rõ:** dùng Đọc trạng thái Server hoặc Đăng nhập / khôi phục. Cùng tài khoản và đúng mã ca khôi phục cùng lượt, đáp án đã lưu và deadline ban đầu. Không đặt lại thời lượng. Nếu mất phản hồi nộp, UI không tự báo thành công.
- **Hết giờ/đình chỉ:** khóa sửa bài. Hết giờ chờ Server xác nhận kết quả; lượt đình chỉ chưa được coi là đã chấm. Chỉ giám thị quyết định cho tiếp tục theo nghiệp vụ sẵn có.
- **Kết quả:** điểm/phương thức/thời điểm lấy từ state Server. MANUAL hiển thị “Nộp chủ động”, DEADLINE hiển thị “Chốt khi hết giờ”. Không còn đồng hồ đang làm bài. Hoàn tất trở về đăng nhập.

## Nguồn dữ liệu và giới hạn

Response `view` v2 hiện không có họ tên, môn học, StudentID hoặc `maxScore`. Header dùng chính StudentID của lần **AUTH đã thành công**, gắn với đúng đối tượng Client hiện tại; không đoán họ tên hoặc dùng UID/AttemptID thay tên. Không hiển thị môn hoặc mẫu số điểm khi response không cung cấp. UI chỉ hiển thị giá trị `score` Server trả về, không chấm điểm tại Client.

Model hiện tại là **một AnswerID trên mỗi câu** nên dùng RadioButton, không thêm chế độ nhiều đáp án. Nội dung, tiền tố, xuống dòng và thứ tự câu/phương án được giữ nguyên; model không có metadata đoạn code đáng tin cậy nên không tự phân loại hay sửa nội dung để tô code.

Font System và controls JavaFX dùng font cài sẵn; không tải font/icon qua mạng. Đã chạy trực tiếp trên Ubuntu; **chưa chạy kiểm chứng Windows, DPI khác hoặc hai máy vật lý**. Protocol không cung cấp họ tên nên không kiểm thử được tên sinh viên dài; đã kiểm tra tên đề dài và tooltip.

## Phạm vi code

- `controller/Connect_Server.java`: form, validation, loading và định danh AUTH thành công.
- `controller/TestHostExam.java`: bố cục/trạng thái màn thi, điều hướng, dialog, lifecycle UI.
- `controller/ExamPresentation.java`: lựa chọn hiển thị và sequence chống ACK cũ ở UI; không thay thế revision/hàng đợi service.
- Hai FXML trong `src/main/resources/ui/` và CSS mới `src/main/resources/css/client.css`.
- `application/Main.java`: giảm kích thước cửa sổ tối thiểu để dùng ở 1366×768.
- POM Client: thêm tùy chọn đường xuất JAR.

Không sửa `StartClient`, `ServerClock`, `HostBinding`, `WindowJournal`, `WindowTracker`, Server, Common hoặc schema trong lần nâng cấp này. Giữ chính sách quan sát focus/fullscreen; dialog nội bộ vẫn dùng `beginDialog/endDialog`. Timer/listener được dọn khi rời màn; callback màn cũ không cập nhật màn mới.

## Kiểm thử

Xem [bằng chứng và kết quả GUI](ui-evidence/README.md). Build/test nền: 6 test qua (Common 4, Client 2). Sau nâng cấp: 9 test qua (Common 4, Client 5, gồm 3 test mới kiểm tra ACK cũ, lỗi lưu, tiến độ/ID và tách phiên).

Các lần ghi dữ liệu chỉ dùng MySQL mới, cổng ngẫu nhiên, catalog `QuizzTest_clientui_*` trong `/tmp`; đăng nhập/lưu/nộp qua Server thật và lớp TCP proxy thử lỗi. Không mở/đóng ca hoặc gửi bài trong database thật. Công cụ thử không nằm trong luồng sản phẩm.
