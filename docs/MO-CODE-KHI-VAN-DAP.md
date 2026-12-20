# Tra nhanh khi vấn đáp Quizz LAN TCP

Bản hướng dẫn biên soạn ngày 15/12/2026, xuất bản cùng source trên GitHub ngày 20/12/2026. Số dòng là điểm bắt đầu tra cứu, có thể thay đổi theo commit; dùng thêm tên hàm để tìm. Chi tiết lý thuyết/câu đào sâu: [ON-VAN-DAP-QUIZZ.md](ON-VAN-DAP-QUIZZ.md).

## 1. Năm ý học trước

1. **TCP/Socket và framing:** luồng byte, 4 byte N + N byte JSON UTF-8, readFully.
2. **Một lần SAVE:** click → queue → SAVE_ANSWER → transaction → commit → RESPONSE → UI.
3. **ACK mất/retry/đồng thời:** cùng requestId/payload, receipt, revision, khóa Java + DB.
4. **AUTH/khôi phục/deadline:** cùng ca+UID, token mới, lượt/deadline cũ, offline vẫn chốt.
5. **Chấm/bảo mật/giới hạn:** snapshot Server, không gửi key, bcrypt chưa phải TLS; loopback chưa phải LAN hai máy.

**Mẫu trả lời:** Nguyên lý là gì → project áp dụng thế nào → mở hàm và trỏ dòng → nói tình huống lỗi/giới hạn. Không chỉ đọc tên API.

## 2. Mở sẵn mười file theo thứ tự

| File | Hàm / dòng mở đầu | Câu mở miệng và đoạn cần chỉ | Ctrl+F |
|---|---|---|---|
| [FramedConnection.java:11](../QuizzCommon/src/main/java/quizz/protocol/FramedConnection.java#L11) | read / write, dòng 11 | TCP không chia message. Trỏ readInt → kiểm N → readFully; writeInt(bytes.length) → write → flush trong synchronized. | `readFully` |
| [Protocol.java:37](../QuizzCommon/src/main/java/quizz/protocol/Protocol.java#L37) | decode, dòng 37 | JSON chỉ biểu diễn dữ liệu. Trỏ exact năm field, version/type, UUID/token/payload. | `exact(node` |
| [StartServer.java:33](../QuizzServer/src/main/java/services/StartServer.java#L33) | accept / serve / WirePeer, dòng 33 | accept trả Socket riêng. Trỏ pool reader, handle rồi response, queue writer 8. | `listener.accept()` |
| [StartClient.java:32](../QuizzClient/src/main/java/services/StartClient.java#L32) | constructor / read / saveChoice, dòng 32 | HELLO/AUTH rồi giữ token; RESPONSE ghép requestId, EVENT riêng; changes queue gửi lựa chọn. | `saveChoice` |
| [ExamEngine.java:81](../QuizzServer/src/main/java/exam/ExamEngine.java#L81) | handle / authenticate, dòng 81 | Server quyết định quyền, hạn và mutation. Trỏ SAVE receipt/update; AUTH ca+UID. | `case "SAVE_ANSWER"` |
| [ExamStore.java:15](../QuizzServer/src/main/java/exam/ExamStore.java#L15) | tx, dòng 15 | Kết quả work chưa là ACK. Trỏ autoCommit false → work → commit → return; catch rollback. | `c.commit()` |
| [Snapshot.java:13](../QuizzServer/src/main/java/exam/Snapshot.java#L13) | create / publicView / score, dòng 13 | Đề chụp theo ca, Client không có key. Trỏ DTO dựng mới và công thức điểm Server. | `correctAnswerId` |
| [ExamRuntime.java:25](../QuizzServer/src/main/java/exam/ExamRuntime.java#L25) | open / constructor, dòng 25 | Bind cổng trước tạo WAITING rồi accept; restart phục hồi listener từ DB. | `new ServerSocket(port)` |
| [TestHostExam.java:117](../QuizzClient/src/main/java/controller/TestHostExam.java#L117) | showQuestion / save / receive, dòng 117 | UI chọn tạm trước, chỉ Server xác nhận mới là đã lưu; runLater đưa kết quả về FX. | `client.saveChoice` |
| [ExamSessionPane.java:29](../QuizzServer/src/main/java/controllers/ExamSessionPane.java#L29) | constructor / refresh, dòng 29 | Nút giám thị gọi engine ở nền; monitor khác dịch vụ ca, chuyển tab không chốt ca. | `startSession` |

## 3. Thầy hỏi tình huống → mở đúng chỗ

| Thầy hỏi | Trả lời đầu tiên | Mở code |
|---|---|---|
| Entry Server? | Launcher → Main.main/start, FXML; runtime được tạo nền. | [Main.java:52](../QuizzServer/src/main/java/app/Main.java#L52) |
| Mở ca từ UI? | Mở cổng tạo WAITING; start mới chạy deadline. | [Exam_controller.java:1260](../QuizzServer/src/main/java/controllers/Exam_controller.java#L1260) |
| Mã/mật khẩu/nhóm? | AUTH tra StudentID trong nhóm của ca, bcrypt, owner. | [ExamEngine.java:139](../QuizzServer/src/main/java/exam/ExamEngine.java#L139) |
| ACK sau commit đâu? | tx commit rồi return; serve sau handle mới send RESPONSE. | [ExamStore.java:18](../QuizzServer/src/main/java/exam/ExamStore.java#L18) |
| Mất ACK sau lưu? | Retry cùng UUID/payload, receipt trả lại; không áp lần hai. | [ExamEngine.java:106](../QuizzServer/src/main/java/exam/ExamEngine.java#L106) |
| Chọn liên tục? | changes executor tuần tự, revision kế, sequence bảo vệ click mới. | [StartClient.java:92](../QuizzClient/src/main/java/services/StartClient.java#L92) |
| EVENT là ACK không? | Không; EVENT null requestId, RESPONSE mới ghép pending. | [StartClient.java:64](../QuizzClient/src/main/java/services/StartClient.java#L64) |
| Cùng tài khoản hai Client? | ALREADY_ONLINE khi phiên cũ còn hoạt động. | [ExamEngine.java:158](../QuizzServer/src/main/java/exam/ExamEngine.java#L158) |
| Nối lại/máy đổi IP? | Cùng HostExamID+UID lấy lượt và deadline cũ, token mới. | [ExamEngine.java:151](../QuizzServer/src/main/java/exam/ExamEngine.java#L151) |
| Vào muộn/đổi giờ Client? | Không thêm giờ; Server giữ deadline, Client chỉ hiển thị. | [ExamEngine.java:72](../QuizzServer/src/main/java/exam/ExamEngine.java#L72) |
| Offline hết giờ? | tick tìm ACTIVE quá hạn và chốt theo DB. | [ExamEngine.java:197](../QuizzServer/src/main/java/exam/ExamEngine.java#L197) |
| Nộp sát giờ/nhấn hai lần? | Cùng khóa và guard ACTIVE, một kết quả. | [ExamEngine.java:189](../QuizzServer/src/main/java/exam/ExamEngine.java#L189) |
| Đóng Client tự nộp? | Không; GOODBYE/disconnect khác SUBMIT. | [StartClient.java:124](../QuizzClient/src/main/java/services/StartClient.java#L124) |
| Đình chỉ quá hạn? | Giữ SUSPENDED chưa chấm, không tự 0. | [ExamEngine.java:226](../QuizzServer/src/main/java/exam/ExamEngine.java#L226) |
| 64 là tổng thread? | Không: reader mỗi listener, còn writer/accept/UI/timer/GC. | [StartServer.java:20](../QuizzServer/src/main/java/services/StartServer.java#L20) |
| IP/focus là gian lận? | Chỉ quan sát, không suy nguyên nhân hay ứng dụng khác. | [WindowTracker.java:25](../QuizzClient/src/main/java/controller/WindowTracker.java#L25) |
| Bcrypt mã hóa mạng? | Không. Hash lưu DB; chưa TLS trên Socket này. | [Passwords.java:10](../QuizzServer/src/main/java/exam/Passwords.java#L10) |
| Thống kê có đổi điểm? | Không; DAO có workspace/quyền, service đọc điểm lưu. | [StatisticsDAO.java:12](../QuizzServer/src/main/java/statistics/StatisticsDAO.java#L12) |

## 4. Lệnh mở VS Code — chỉ mở, không chạy hoặc ghi dữ liệu

```bash
code -g "/home/tranvanvu/Projects/Quizz/QuizzCommon/src/main/java/quizz/protocol/FramedConnection.java:11"
code -g "/home/tranvanvu/Projects/Quizz/QuizzCommon/src/main/java/quizz/protocol/Protocol.java:37"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/services/StartServer.java:33"
code -g "/home/tranvanvu/Projects/Quizz/QuizzClient/src/main/java/services/StartClient.java:32"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/exam/ExamEngine.java:81"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/exam/ExamStore.java:15"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/exam/Snapshot.java:13"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/exam/ExamRuntime.java:25"
code -g "/home/tranvanvu/Projects/Quizz/QuizzClient/src/main/java/controller/TestHostExam.java:117"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/controllers/ExamSessionPane.java:29"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/exam/ExamEngine.java:106"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/exam/ExamEngine.java:139"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/exam/ExamEngine.java:189"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/exam/ExamEngine.java:197"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/app/Main.java:52"
code -g "/home/tranvanvu/Projects/Quizz/QuizzServer/src/main/java/controllers/Exam_controller.java:1260"
```

## 5. Kịch bản chỉ code 3–5 phút

- **0:00–0:30:** Giới thiệu ba module và quyền quyết định ở Server.
- **0:30–1:10:** Runtime.open + StartServer.accept: bind → WAITING → accept; Client HELLO/AUTH.
- **1:10–1:50:** FramedConnection: TCP byte stream, 4 byte N, UTF-8, readFully, khóa write.
- **1:50–3:10:** Theo SAVE: TestHostExam.save → StartClient.saveChoice → Engine.handle → Store.tx → Server RESPONSE → Client.read. Nhấn mạnh commit trước ACK và retry receipt.
- **3:10–4:10:** Engine.authenticate/tick/finish: cùng lượt/deadline; offline cũng chốt; hai SUBMIT không tạo hai kết quả.
- **4:10–5:00:** Snapshot.publicView/score; nói giới hạn TLS, focus/IP và phép đo loopback. Nếu chỉ có 3 phút, ưu tiên framing + SAVE + khôi phục, rút ngắn phần giới thiệu.

## 6. Những câu phải thuộc nguyên ý

> TCP tin cậy ở tầng byte không có nghĩa DB đã commit. ACK nghiệp vụ chỉ được phát sau commit.
>
> Client hiển thị lựa chọn trước; chỉ dữ liệu Server chấp nhận mới được tính. Mất ACK là chưa biết kết quả, không tự kết luận mất bài.
>
> Khôi phục theo ca + UID; đổi kết nối/token nhưng giữ lượt và deadline. Không tự reconnect, không tự gia hạn.
>
> Deadline và điểm do Server quyết định. Tắt Client không tự nộp; ACTIVE offline được Server chốt đến hạn, SUSPENDED quá hạn chưa chấm.
>
> Snapshot theo ca, DTO Client không có khóa đáp án. Bcrypt không mã hóa TCP; chưa có TLS/chống gian lận toàn diện.

Nhớ số: frame tối đa 1 MiB; connect 5 giây; RPC 8 giây; heartbeat 5 giây; timeout Server mặc định 20 giây; tick khoảng 1 giây; default 64 reader/listener; Server writer queue 8; SAVE tối đa hai lần gửi khi timeout. Không nhầm 64 reader với 64 tổng thread/đã đo 64 Client.

Trước khi trình chiếu, đóng các tab chứa thông tin xác thực. Dùng ID giả khi giải thích. Lượt viết tài liệu này chỉ đọc code/hồ sơ, không chạy lại app/test/DB; không nói kết quả cũ là nghiệm thu mới. Phép đo 20/24 Client có sẵn là loopback một máy, chưa là LAN hai máy.
