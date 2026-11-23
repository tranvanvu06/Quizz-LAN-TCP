# Quizz TCP v2 — hợp đồng đang triển khai

Mã nguồn chuẩn: `QuizzCommon/src/main/java/quizz/protocol/{Protocol,FramedConnection,Errors}.java`,
`QuizzServer/src/main/java/exam/ExamEngine.java`, `services/StartServer.java` và Client `services/StartClient.java`.
Không có chế độ Object Streams song song. Nâng cấp và khởi động lại cả Server/Client cùng bản build.

## Khung và envelope

Mỗi thông điệp: **4 byte số nguyên độ dài big-endian**, tiếp theo chính xác N byte JSON UTF-8.
`1 <= N <= 1_048_576`. TCP chia/gộp gói không làm đổi ranh giới này. UTF-8 lỗi, JSON lỗi/trùng khóa,
trailing JSON, nesting >16, chuỗi >65536 ký tự, envelope sai, phiên bản/type không hỗ trợ bị từ chối.
Khung chưa hoàn chỉnh khi EOF bị bỏ; không thực hiện thao tác từ một phần frame.
Schema được kiểm tra trước nghiệp vụ, không deserialize tùy ý sang Java object/domain model.

```json
{
  "protocolVersion": 2,
  "type": "HELLO",
  "requestId": "c7d34676-f74f-4a81-914d-2ebbc8cb2349",
  "sessionToken": null,
  "payload": {}
}
```

Chỉ có đúng 5 thuộc tính envelope. `requestId` là UUID dạng chuẩn, bắt buộc cho yêu cầu/RESPONSE;
EVENT có `requestId=null`. `sessionToken=null` trước AUTH; sau AUTH là chuỗi base64url 43 ký tự
của 32 byte ngẫu nhiên. Không ghi token/mật khẩu vào log. Mã phiên trên bảng Server là
**ConnectionID UUID**, không phải sessionToken.

Mỗi socket có một reader. Server có writer/queue tối đa 8 frame mỗi kết nối; Client có một writer
serialize mọi ghi. Tối đa 64 reader Client đồng thời; quá tải bị đóng kết nối. Không dùng Java serialization.
Server không ghi socket đồng bộ trong scheduler deadline: EVENT được xếp hàng, Client quá chậm bị ngắt.

## Yêu cầu

Mọi payload chỉ được có các field liệt kê (kể cả field nullable vẫn phải hiện diện).
Số ID/revision phải là số nguyên JSON dương, không phải chuỗi. HELLO/AUTH không cần token;
các yêu cầu còn lại phải có token của đúng socket/tài khoản/ca/lượt.

| Type | Payload | Hành vi |
|---|---|---|
| HELLO | `{}` | Metadata HostExamID, tên đề/nhóm, trạng thái ca, thời gian, port; chưa gửi câu hỏi |
| AUTH | `hostExamId`, `studentId` (1–10 ký tự), `password` | Đối chiếu ca đang phục vụ; kiểm tra mật khẩu bcrypt và thành viên nhóm; tạo/khôi phục cùng lượt |
| STATE | `attemptId` | Đọc trạng thái/đáp án/kết quả chuẩn của Server |
| HEARTBEAT | `attemptId` | Như STATE, cập nhật liên lạc; Client gửi mỗi 5 giây |
| SAVE_ANSWER | `attemptId`, `revision`, `questionId`, `answerId` (ID hoặc null để bỏ chọn) | Lưu một lựa chọn vào snapshot; revision kế tiếp phải bằng revision Server + 1 |
| SUBMIT | `attemptId` | Chốt thủ công bằng dữ liệu đã lưu, trả cùng kết quả nếu chốt lặp |
| WINDOW_EVENT | `attemptId`, `eventId` UUID, `clientAt` UTC epoch ms, `observations` | Ghi sự kiện thuộc chính lượt; không làm đổi điểm/trạng thái bài |
| GOODBYE | `attemptId` | Trả trạng thái và đóng kết nối, không chốt bài |

`observations`: 1–8 giá trị khác nhau trong `FOCUS_LOST`, `FOCUS_GAINED`, `MINIMIZED`,
`RESTORED`, `FULLSCREEN_EXIT`, `FULLSCREEN_ENTER`, `CLOSE_REQUEST`.
`clientAt` là dữ liệu Client khai báo, không được dùng để tính giờ/chấm điểm. Server lưu riêng `ReceivedAt`.
Không có lệnh TCP quản trị/kick/cho tiếp tục, cũng không có field điểm/thời gian Client được tin cậy.

## RESPONSE và EVENT

RESPONSE giữ nguyên requestId, envelope sessionToken null:

```json
{"ok":true,"serverNow":1795410000000,"data":{"hostExamId":12,"sessionState":"WAITING"}}
```

Lỗi nghiệp vụ/payload đã đọc được:

```json
{"ok":false,"serverNow":1795410000000,"errorCode":"ALREADY_ONLINE","message":"..."}
```

JSON trên là payload RESPONSE, không phải toàn bộ envelope. Lỗi frame/envelope trước khi có
requestId đáng tin cậy sẽ đóng socket; không cố trả requestId lấy từ dữ liệu lỗi.

AUTH thành công có `data.sessionToken` và `data.connectionId`, cùng canonical state.
Token chỉ nằm trong bộ nhớ; Client loại token khỏi bản state dùng cho UI. Restart Server thu hồi mọi token cũ.

Canonical state gồm:

- `hostExamId`, `examName`, `groupName`, `port`, `sessionState`, `serverNow`.
- `startedAt`, `deadlineAt`: UTC epoch ms hoặc null khi chưa bắt đầu.
- `attemptId`, `attemptState`, `revision`, `answers` (map questionId → answerId, chỉ các câu đã chọn).
- `score`, `finalReason`, `finalizedAt`: null trước chốt; score thang 10 sau chốt.
- `questions`: `[{questionId,content,choices:[{answerId,content}]}]`. Không có `isCorrect`,
  `correctAnswerId` hoặc khóa đáp án. Phòng chờ nhận mảng rỗng.

SAVE_ANSWER thành công: `data={acceptedRevision,acceptedAt,replayed,state}`.
`acceptedAt` là thời điểm Server kiểm tra hạn sau khi đã khóa các hàng ca/lượt;
ACK chỉ được ghi ra socket **sau commit**. Retry cùng requestId phải cùng attempt/revision/câu/lựa chọn.
Nếu đã chấp nhận, Server trả acceptedRevision/acceptedAt cũ và state hiện tại, kể cả sau deadline;
không áp lại đáp án cũ. Cùng requestId nhưng nội dung khác trả REQUEST_ID_REUSED.

EVENT không gắn với request đang chờ:

```json
{"event":"STATE","state":{"attemptId":42,"attemptState":"EXPIRED"}}
```

hoặc `{"event":"SUSPENDED","reason":"lý do giám thị đã nhập"}`.
Đây cũng là payload bên trong envelope EVENT. Client không coi EVENT là ACK của SAVE/SUBMIT.
Nếu EVENT đình chỉ không tới được Client, token đã bị thu hồi và DB vẫn chặn mọi lần xác thực tiếp theo.

## Quy tắc thời gian, quyền và chốt

- Mở cổng tạo WAITING; **Bắt đầu tính giờ** chuyển RUNNING và ghi startedAt/deadlineAt chung
  trong DB. Bấm bắt đầu lại không đặt lại giờ. Sinh viên vào sau dùng cùng deadline.
- Định danh lượt là `(HostExamID, Students.UID)`, có UNIQUE ở DB. StudentID được tra trong nhóm
  của ca; khi dữ liệu có mã trùng trong cùng nhóm thì từ chối xác thực, không đoán UID.
- IP chỉ là nguồn lấy từ socket, không là tài khoản/máy/khóa khôi phục. Một lượt có tối đa
  một ConnectionID đang hoạt động. Không tự chiếm phiên sống; phải đợi socket đóng hoặc timeout được xác nhận.
- Client đối chiếu HostExamID qua HELLO với mã ca người dùng nhập hoặc binding IP/cổng đã ghi nhớ.
  Cổng dùng cho ca khác trả HOST_MISMATCH; nhập đúng mã ca mới là thao tác xác nhận rõ của người dùng.
- Server kiểm tra thời gian sau khi lấy khóa ca rồi khóa lượt. **now >= deadline là quá hạn**.
  Chấp nhận lựa chọn theo thời điểm Server kiểm tra trong transaction, không theo thời điểm click/gửi
  hay thời điểm ACK tới Client; ACK có thể tới sau hạn. Scheduler chạy khoảng mỗi giây và chốt cả lượt offline.
- Điểm = số câu đúng / tổng số câu × 10, làm tròn HALF_UP 2 số. Không chọn là sai.
  Snapshot server giữ cả câu, thứ tự lựa chọn và khóa đáp án; sửa ngân hàng không đổi snapshot đã mở.
- Nộp tay/hết giờ/đóng ca dùng chung hàm finish: ghi legacy Submissions và trạng thái/điểm/lý do/thời điểm
  ExamAttempts trong **cùng transaction**. Khóa hàng và UNIQUE bảo đảm một kết quả/lượt; retry trả lại kết quả đó.
- FinalReason: MANUAL, DEADLINE, SESSION_CLOSED. AttemptState: ACTIVE, SUBMITTED, EXPIRED, SUSPENDED.
  Trạng thái ca: WAITING, RUNNING, FINISHED (hết hạn), CLOSED (giám thị đóng).
- Đình chỉ giữ đáp án, score null, thu hồi token; không tự gán 0. Cho tiếp tục chỉ khi ca còn mở và còn hạn,
  cần xác thực lại, cùng attempt/deadline. Lượt còn SUSPENDED lúc hết giờ/đóng ca được giữ nguyên không chấm;
  không được tiếp tục quá hạn. Deadline đã tới được xử lý trước một lệnh đình chỉ muộn.
- Đóng ca chốt ACTIVE nhưng còn giữ listener để đọc kết quả. **Ngừng cổng** chỉ cho ca đã kết thúc,
  đặt ListenerEnabled=false và giải phóng port. Thoát Server khác đóng ca: không chốt sớm, deadline vẫn lưu.
- Khi khởi động lại, lấy khóa runtime MySQL theo catalog để tránh hai Server cùng điều phối DB; thu hồi
  kết nối cũ, đánh dấu SERVER_RESTART (không kết luận cố tình thoát), chốt lượt quá hạn rồi mới phục hồi listener.
  Port bị chiếm được báo lỗi, không giả là đã lắng nghe; giải phóng cổng rồi khởi động lại Server.

## Mã lỗi

`AUTH_FAILED`, `ALREADY_ONLINE`, `BAD_TOKEN`, `NOT_OWNER`, `HOST_MISMATCH`, `SUSPENDED`,
`DEADLINE_PASSED`, `ATTEMPT_FINAL`, `NOT_STARTED`, `SESSION_ENDED`, `REVISION_CONFLICT`,
`REQUEST_ID_REUSED`, `DB_UNAVAILABLE`, `INVALID_EXAM`, `INVALID_CHOICE`, `FORBIDDEN`,
`REASON_REQUIRED`, `SERVER_ALREADY_RUNNING`, `BAD_STATE`, `INVALID_PASSWORD`,
`PROCTOR_NAME_REQUIRED`, `BAD_SCHEMA`, `UNKNOWN_TYPE`, `VERSION_MISMATCH`, `SERVER_CLOSED`, `NOT_FOUND`.
Codec còn phát hiện `BAD_LENGTH`, `BAD_UTF8`, `BAD_JSON` và ngắt socket. Thông báo tiếng Việt chuẩn
ở `QuizzCommon/Errors.java`. Mất ACK không được tự kết luận mất bài: STATE/AUTH đọc dữ liệu Server trước.

## Giới hạn quan sát và vận hành

Heartbeat 5 giây, timeout mặc định 20 giây (`-Dquizz.heartbeat.timeoutSeconds=20`, khoảng 10–300 giây).
Đây là timeout quan sát, không phân biệt mất điện, kill, mất mạng hay cố tình thoát. Server tự cập nhật GUI
bằng truy vấn nền mỗi giây và Platform.runLater, không cần Nạp lại.

Client đếm bằng System.nanoTime giữa các lần đồng bộ serverNow; không dùng giờ hệ điều hành Client
làm căn cứ deadline. Đồng hồ Server/MySQL vẫn phải được vận hành đúng; không bảo vệ chống quản trị viên
sửa giờ Server hoặc sửa DB. Không có TLS trong phạm vi này: bcrypt bảo vệ lưu mật khẩu, không mã hóa TCP.
API bcrypt dùng [jBCrypt](https://www.mindrot.org/projects/jBCrypt/), work factor 10; mật khẩu cấp mới tối thiểu
8 ký tự, tối đa 72 byte UTF-8, không NUL. Không dùng PIN workspace làm mật khẩu sinh viên.

WindowTracker debounce 500ms, gộp các cờ của một chuỗi chuyển trạng thái. Dialog xác nhận nội bộ được
bao phạm vi bỏ qua focus và khoảng ổn định 350ms. Fullscreen thực sự là JavaFX Stage.fullScreen;
không có hook/chặn phím hệ thống, điều khiển OS hay nhận diện ứng dụng khác.

Trên Ubuntu Wayland, JavaFX GTK thường chạy qua XWayland; compositor quyết định việc chuyển focus,
fullscreen và minimize. X11/Windows cũng chịu quyết định window manager/OS. API không cung cấp bằng chứng
chắc chắn về hành vi gian lận hoặc nguyên nhân thoát. Kiểm thử tự động chỉ xác nhận các sự kiện JavaFX
thực tế quan sát được ở desktop đang chạy; chưa nghiệm thu Windows hay hai máy LAN vật lý.

Sự kiện offline được lưu ngoài Git trong `~/.local/share/Quizz` (hoặc `-Dquizz.client.dataDir=...`),
file/quyền thư mục 600/700 trên POSIX; Windows dùng ACL của thư mục người dùng. Outbox tối đa 1000 sự kiện,
báo lỗi rõ nếu không ghi được/đầy. Sau xác thực đúng ca, gửi lại theo eventId rồi xóa sau ACK.
Timestamp Client và Server luôn tách riêng. Kill/mất điện có thể không ghi được sự kiện cuối;
không suy diễn "cố tình thoát" từ heartbeat.

Đáp án chưa ACK không được tự nhận đã lưu. Client có retry cùng requestId khi mất ACK trong kết nối;
sau mở lại, đọc canonical answers từ Server, chọn lại câu chưa lưu nếu còn hạn. Không tự gán đáp án
chưa được Server chấp nhận vào bài khôi phục. Đóng bình thường đợi hàng đợi/ACK có giới hạn (tối đa khoảng 4 giây),
không treo ứng dụng và không tự nộp. Nhật ký cục bộ không lưu password/token/khóa đáp án.

Tên giám thị do người mở khóa khai báo, ghi cùng workspace + unlock UUID; quyền xác nhận bằng PIN
workspace đang có. Đây chưa phải tài khoản giám thị định danh trung tâm. Khóa workspace thu hồi capability
quản trị nhưng dịch vụ ca vẫn tiếp tục; mở khóa lại để thao tác. Client không được gửi lệnh quản trị.
