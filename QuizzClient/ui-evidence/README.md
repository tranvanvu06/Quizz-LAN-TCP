# Bằng chứng kiểm tra Client UI

Ngày kiểm tra: **15/12/2026 (UTC+7)**. Java 17, JavaFX 21.0.2, desktop Ubuntu hiện tại.

Chạy ứng dụng Client thật từ `dist/QuizzClient.jar`. Server dùng JAR hiện có, MySQL mới trong `/tmp`, catalog `QuizzTest_clientui_*`, cổng ngẫu nhiên. Công cụ mở ca bằng API quản trị hiện có trên DEMO riêng; Client đăng nhập/lưu/nộp bằng TCP v2 thật. Proxy TCP thử nghiệm chỉ trì hoãn phản hồi lưu hoặc ngắt kết nối khi Server đã trả phản hồi nộp; không sửa gói tin hay tính điểm.

## Kết quả

| Kiểm tra | Kết quả |
|---|---|
| Test nền trước sửa | Common 4 + Client 2, không lỗi |
| Build/test sau sửa | Common 4 + Client 5, không lỗi |
| Form trống, consent chưa tick | Không gửi AUTH, có lỗi gần trường |
| Sai mật khẩu / đăng nhập đúng | Thông báo lỗi; định danh đúng StudentID đã AUTH thành công |
| Phòng chờ | Không nhận câu hỏi, không hiện countdown hoặc trạng thái đã lưu |
| Bắt đầu từ Server | Chuyển màn thi và tự vào fullscreen |
| 10 / 24 / 64 câu | Đúng số nút và ordinal, độc lập QuestionID |
| Thứ tự ID khác thứ tự hiển thị | QuestionID được đảo; AnswerID theo thứ tự 9, 3, 7, 1; lưu đúng ID |
| Radio bằng Space, chuyển focus bằng Tab | Chạy qua JavaFX Robot trên desktop |
| Click vào hàng phương án | Một click gửi đúng một lần SAVE_ANSWER |
| Chọn nhanh, ACK chậm 1,1–1,5 giây | ACK cũ không ghi đè lựa chọn mới và không báo đã lưu thay lựa chọn mới |
| Bỏ chọn, chuyển qua/lại, render lại | Đúng lựa chọn/tiến độ; render không phát sinh SAVE_ANSWER |
| Lọc chưa trả lời / nhảy câu trống | Câu hiện tại vẫn hiện, không đổi dữ liệu |
| Chọn đủ 10 câu rồi bỏ một câu | Tiến độ 10/10 khóa nhảy câu trống; bỏ chọn còn 1 câu trống và bật lại điều hướng |
| Hai vùng cuộn | Nội dung câu và lưới cuộn độc lập; giữ được nút nộp/thời gian |
| 1366×768 / 1920×1080 | Kiểm tra kích thước Scene thực tế và vị trí nút nộp/cột phải |
| Vùng làm việc thấp hơn | Kiểm tra thêm Scene 1366×690 để tính đến thanh cửa sổ/desktop |
| Câu, phương án, tên đề dài | Không sửa văn bản; xuống dòng/cuộn; header có tooltip |
| Đình chỉ / cho tiếp tục | Không hiện điểm khi đình chỉ; AUTH lại giữ cùng lượt/đáp án/deadline |
| Mất TCP / reconnect | Khóa sửa khi offline; AUTH đúng ca giữ deadline ban đầu |
| Enter trong dialog nộp | Không phát sinh SUBMIT; nút Tiếp tục làm bài được đặt mặc định và nhận focus ban đầu |
| Nộp còn câu trống / đang lưu | Có thống kê/cảnh báo, giữ barrier của service; không tự tính điểm |
| Nộp lặp | Nút bị vô hiệu hóa trong lúc nộp; SUBMIT lặp trả cùng kết quả; truy vấn DEMO đối chiếu số bài nộp |
| Mất phản hồi SUBMIT | Chưa xác nhận kết quả; không hiện thành công/điểm; AUTH lại mới hiện kết quả chính thức |
| Đổi tài khoản | StudentID và đáp án của tài khoản mới không lẫn phiên trước |
| Deadline thực 60 giây khi offline | Client chờ xác nhận, không chấm cục bộ; AUTH lại nhận EXPIRED với deadline ban đầu |

[checks.json](checks.json) chứa các mốc hoàn thành của lần chạy GUI; [isolated-server-proof.json](isolated-server-proof.json) là trạng thái từ Server DEMO; [isolated-db-verification.json](isolated-db-verification.json) là truy vấn chỉ đọc trên DEMO. Thông tin kết nối và file cấp mật khẩu thử được giữ ngoài repository.

## Ảnh thực tế

Ảnh chụp trực tiếp JavaFX Scene của ứng dụng, không dựng lại bằng đồ họa. Ảnh 1920×1080 chụp Scene fullscreen; ảnh 1366×768 chụp cửa sổ với kích thước Scene được kiểm tra; ảnh bổ sung 1366×690 mô phỏng vùng làm việc còn lại khi có thanh desktop/cửa sổ.

- [Đăng nhập](01-login-1366.png), [lỗi xác thực](02-auth-error.png), [phòng chờ](03-waiting.png).
- [64 câu, nội dung dài — 1366×768](04-exam-64-long-1366.png), [1920×1080](05-exam-64-1920.png).
- [Câu 64 đang xem và đã trả lời](17-grid-current-answered-64.png).
- [10 câu — 1366×768](10-exam-10-1366.png), [1920×1080](11-exam-10-1920.png), [vùng làm việc 1366×690](19-exam-desktop-workarea.png).
- [Đã trả lời đủ đề](18-complete-progress-10.png).
- [24 câu — 1366×768](13-exam-24-1366.png), [1920×1080](14-exam-24-1920.png).
- [Đình chỉ](06-suspended.png), [mất kết nối](07-disconnected.png), [kết quả nộp chưa xác nhận](08-submit-unknown.png).
- [Khôi phục kết quả sau mất phản hồi nộp](09-result-restored.png), [nộp bình thường](12-result-normal.png).
- [Hết giờ, chờ xác nhận](15-deadline-await-confirmation.png), [kết quả hết giờ chính thức](16-deadline-official-result.png).

Đã xem lại ảnh và sửa lỗi cắt chú thích lưới, form quá cao, màu chữ bị selector chung ghi đè và vị trí báo lỗi đăng nhập. Các thử nghiệm Robot cần chờ focus/window transition ổn định; ca thử click được đặt vào phương án đang trong viewport. Không thay logic sản phẩm để bỏ qua kiểm tra nghiệp vụ.

## Giới hạn và phạm vi

- Chưa kiểm chứng trực tiếp Windows, nhiều mức DPI hoặc hai máy vật lý. Các kiểm tra mạng lần này chạy hai tiến trình trên cùng máy qua loopback/proxy.
- Protocol không gửi họ tên/môn/maxScore nên không kiểm thử tên sinh viên dài và không hiển thị dữ liệu tự suy đoán. Định danh là StudentID của lần AUTH thành công. Điểm hiển thị nguyên giá trị Server gửi, không tự thêm mẫu số.
- Không thay cơ chế audit hoặc kết luận gian lận. Fullscreen bắt đầu/kết thúc, dialog nội bộ và rời màn đi qua tracker sẵn có; không tuyên bố bao phủ mọi thao tác của hệ điều hành.
- Kiểm tra SHA-256 trước/sau các file được bảo vệ ghi trong [verification.json](verification.json): Server, Common, service Client, WindowTracker và JAR Client cũ không đổi. Bằng chứng mô tả đợt nâng cấp UI. Khi xuất bản GitHub chỉ đồng bộ phần Client và tài liệu liên quan; giữ nguyên các thay đổi local ngoài phạm vi.
