# Học code và database Quizz để vấn đáp

Đối chiếu source local ngày 20/12/2026. Các số dòng là chỗ mở đầu để Ctrl+F, không thay việc đọc cả nhánh xử lý.

## 1. Học theo thứ tự này

1. **Framing TCP:** vì sao cần 4 byte độ dài, readFully, UTF-8, synchronized write.
2. **Một lần lưu:** UI chọn → StartClient.saveChoice → ExamEngine.handle → ExamStore.tx → commit → RESPONSE → UI nhận ACK.
3. **Xác thực và dữ liệu:** StudentID khác UID; nhóm của ca; bcrypt; ca/lượt/kết nối/bài nộp.
4. **Tình huống lỗi:** mất ACK, retry UUID, revision, mất mạng, deadline, hai lần nộp, đình chỉ.
5. **UI/DAO/Thống kê:** biết chỉ chức năng vào đúng controller/service/SQL, giải thích phần nào chỉ đọc.

Mẫu trả lời 30 giây: **chức năng → đường gọi → câu SQL/bảng dữ liệu → tình huống lỗi và giới hạn**.

## 2. Bảng chỉ code theo chức năng

| Chức năng | File và dòng | Đoạn cần giải thích | Dữ liệu liên quan |
|---|---|---|---|
| Mở workspace | [WorkspaceAuthority.java:16](../QuizzServer/src/main/java/exam/WorkspaceAuthority.java#L16) — `public static Admin unlock` | Kiểm PIN và trạng thái; cấp Admin trong RAM | Workspaces |
| Danh sách nhóm | [Student_controller.java:937](../QuizzServer/src/main/java/controllers/Student_controller.java#L937) — `public void LoadListGroup` | Controller gọi manager/DAO hoặc snapshot danh mục; toolbar tìm/lọc | SGroups → WorkspaceID |
| Lấy nhóm đúng workspace | [GroupDAO.java:18](../QuizzServer/src/main/java/data/GroupDAO.java#L18) — `public ArrayList<Group> getAllGroupInWorkSpace` | PreparedStatement bind WorkspaceID, Archived=0 | SGroups |
| Mở ca TCP | [Exam_controller.java:1260](../QuizzServer/src/main/java/controllers/Exam_controller.java#L1260) — `void btn_StartTest_HostExam` | Kiểm cổng/phút/nhóm; tạo HostExam; Runtime.open | Exams, HostExams, ExamSessions |
| Bind và tạo ca | [ExamRuntime.java:25](../QuizzServer/src/main/java/exam/ExamRuntime.java#L25) — `open(...)` | Bind ServerSocket trước khi lưu WAITING/snapshot | HostExams, ExamSessions |
| Nhận nhiều Client | [StartServer.java:33](../QuizzServer/src/main/java/services/StartServer.java#L33) — `private void accept` | accept Socket riêng; reader có giới hạn mỗi listener | ExamConnections qua engine |
| Đọc/ghi frame | [FramedConnection.java:11](../QuizzCommon/src/main/java/quizz/protocol/FramedConnection.java#L11) — `public Protocol.Message read` | readInt → kiểm N → readFully; writeInt/write/flush | Chưa đụng DB |
| Kiểm giao thức | [Protocol.java:37](../QuizzCommon/src/main/java/quizz/protocol/Protocol.java#L37) — `public static Message decode` | Đúng năm field, version=2, type, UUID/token/payload | Chưa đụng DB |
| Form đăng nhập | [Connect_Server.java:32](../QuizzClient/src/main/java/controller/Connect_Server.java#L32) — `void btn_StartExam_Connect` | Kiểm form/consent; tạo StartClient; danh tính sau AUTH | AUTH qua TCP |
| Đăng nhập Server | [ExamEngine.java:139](../QuizzServer/src/main/java/exam/ExamEngine.java#L139) — `private ObjectNode authenticate` | Tra StudentID trong nhóm ca; bcrypt; tạo/lấy lượt, ghi kết nối | Students + SGroups + HostExams + StudentCredentials + ExamAttempts |
| Bắt đầu và deadline | [ExamEngine.java:72](../QuizzServer/src/main/java/exam/ExamEngine.java#L72) — `public synchronized void startSession` | WAITING → RUNNING; lưu started/deadline chung, broadcast | ExamSessions |
| Chọn đáp án trên UI | [TestHostExam.java:117](../QuizzClient/src/main/java/controller/TestHostExam.java#L117) — `private void save` | Lựa chọn tạm/sequence rồi gọi service; callback về FX | Không JDBC tại Client |
| Giữ click mới khi ACK cũ về | [ExamPresentation.java:24](../QuizzClient/src/main/java/controller/ExamPresentation.java#L24) — `void complete` | Chỉ xóa unconfirmed nếu sequence còn khớp | Lựa chọn cục bộ |
| Gửi SAVE có retry | [StartClient.java:92](../QuizzClient/src/main/java/services/StartClient.java#L92) — `public CompletableFuture<ObjectNode> saveChoice` | changes queue; revision kế; UUID giữ nguyên khi RPC timeout retry | SAVE_ANSWER |
| Server xử lý SAVE | [ExamEngine.java:102](../QuizzServer/src/main/java/exam/ExamEngine.java#L102) — `case "SAVE_ANSWER"` | Khóa ca/lượt; tra receipt; kiểm deadline/revision/choice; lưu | ExamAttempts + AttemptRequests |
| Commit trước ACK | [ExamStore.java:15](../QuizzServer/src/main/java/exam/ExamStore.java#L15) — `tx(...)` | autoCommit=false; work; commit; return; lỗi rollback | Transaction JDBC |
| Ghép response | [StartClient.java:64](../QuizzClient/src/main/java/services/StartClient.java#L64) — `private void read` | RESPONSE khớp requestId hoàn thành Future; EVENT riêng | Không chấm điểm tại Client |
| Đề công khai | [Snapshot.java:28](../QuizzServer/src/main/java/exam/Snapshot.java#L28) — `public static ArrayNode publicView` | Dựng DTO mới, bỏ correctAnswerId | Snapshot của ca |
| Chấm điểm | [Snapshot.java:35](../QuizzServer/src/main/java/exam/Snapshot.java#L35) — `Snapshot.score(...)` | Số đúng / tổng câu × 10; HALF_UP hai chữ số | Snapshot + Answers đã commit |
| Chốt một lần | [ExamEngine.java:189](../QuizzServer/src/main/java/exam/ExamEngine.java#L189) — `private void finish` | Chỉ ACTIVE; INSERT bài và UPDATE lượt trong một tx | Submissions + ExamAttempts |
| Offline tới hạn | [ExamEngine.java:45](../QuizzServer/src/main/java/exam/ExamEngine.java#L45) — `private synchronized void tick` | Tìm RUNNING quá hạn và chốt ACTIVE, kể cả offline | ExamSessions + ExamAttempts |
| Đình chỉ / tiếp tục | [ExamEngine.java:217](../QuizzServer/src/main/java/exam/ExamEngine.java#L217) — `public synchronized void suspend` | Giữ dữ liệu, thu phiên; allowResume trước hạn rồi AUTH lại | ExamAttempts + ExamAudit |
| Đọc thống kê | [StatisticsDAO.java:11](../QuizzServer/src/main/java/statistics/StatisticsDAO.java#L11) — `public Data load` | Quyền và WHERE workspace; RR readOnly; tránh đếm kép | Lượt v2 + bài nộp cũ |
| Tính thống kê | [StatisticsService.java:22](../QuizzServer/src/main/java/statistics/StatisticsService.java#L22) — `public Result analyze` | Điểm chính thức, null khác 0; snapshot một ca để phân tích | Không UPDATE điểm |
| UI thống kê | [StatisticsPane.java:92](../QuizzServer/src/main/java/statistics/StatisticsPane.java#L92) — `private void load` | I/O nền + generation; filter, tab, pagination; không chấm lại | StatisticsDAO/Service |
| Xuất CSV | [StatisticsCsv.java:6](../QuizzServer/src/main/java/statistics/StatisticsCsv.java#L6) — `public static void write` | UTF-8 BOM, quote/escape, chống công thức, đủ dòng bộ lọc | Đọc dữ liệu đã tổng hợp |
| Cấu hình DB | [DatabaseConfig.java:12](../QuizzServer/src/main/java/utils/DatabaseConfig.java#L12) — `public static DatabaseConfig load` | Cấu hình ngoài Git; JDBC chỉ ở Server | QuizzDB |

## 3. Backend không phải một web server

- `QuizzClient`: JavaFX, chỉ Socket TCP trong luồng thi, không tự truy vấn MySQL.
- `QuizzCommon`: codec/frame dùng chung, không phải một máy/dịch vụ riêng.
- `QuizzServer`: GUI giám thị + listener TCP + ExamEngine + JDBC/DAO.
- MySQL lưu bền; quyền quyết định điểm/deadline/đáp án hợp lệ ở Server.

## 4. Quan hệ database phải nhớ

```text
Workspaces → SGroups → Students → StudentCredentials
Workspaces → Subjects → Questions / Exams
Exams + SGroups → HostExams → ExamSessions
ExamSessions + Students → ExamAttempts
ExamAttempts → AttemptRequests / ExamConnections
ExamAttempts.SubmissionID → Submissions.SubmissionsID
ExamAudit → ExamSessions và (nullable) ExamAttempts
```

Mũi tên trên minh họa quan hệ nghiệp vụ; xem migration để biết chiều FK thật.

| ID | Giải thích ngắn |
|---|---|
| StudentID | Mã sinh viên nhập khi đăng nhập; không UNIQUE toàn database |
| UID | PK hồ sơ; credentials liên kết UID |
| ExamID | Đề có thể dùng để mở nhiều ca |
| HostExamID | Một lần tổ chức, gắn đề/nhóm/cổng/snapshot |
| AttemptID | Một sinh viên trong một ca; UNIQUE(HostExamID,UID) |
| ConnectionID / token | Thay khi AUTH lại; token giữ trong RAM |
| RequestID / revision | UUID yêu cầu SAVE / phiên bản đáp án lượt |
| SubmissionsID | PK bài nộp; khác tên FK SubmissionID trong lượt |

V002 có **15 bảng, 99 cột, 19 FK vật lý**. `ActiveConnectionID`, `ExamAudit.UID/ConnectionID` và các ID trong JSON không tự có FK. `Questions.Answers` là VARCHAR chứa JSON; `ExamAttempts.Answers` là cột JSON. `QuestionIDs` không phải bảng liên kết chuẩn hóa.

## 5. Theo một lần SAVE đến tận DB

1. `TestHostExam.save`: thay lựa chọn trên UI, đánh dấu chưa xác nhận; ID là ID thật, không lấy số thứ tự nút.
2. `StartClient.saveChoice`: xếp thay đổi tuần tự; lấy revision kế và một UUID.
3. `FramedConnection.write`: JSON → UTF-8 → độ dài byte → thân; writer không xen frame.
4. `StartServer.serve` → `ExamEngine.handle`: kiểm token, chủ lượt, trạng thái, thời hạn; khóa ca trước lượt.
5. Nhánh SAVE: tra `(AttemptID,RequestID)`; kiểm hash nội dung; yêu cầu mới đúng revision và câu/phương án.
6. `UPDATE ExamAttempts` và `INSERT AttemptRequests` trong cùng giao dịch.
7. `ExamStore.tx`: commit rồi return; `serve` mới gửi RESPONSE success.
8. `StartClient.read`: requestId khớp Pending → callback UI; ACK cũ không xóa click mới nhờ sequence.

Nếu mất ACK sau commit: **chưa biết kết quả**, không tự nói dữ liệu mất. Service chỉ retry SAVE tối đa hai lần khi lỗi RPC timeout thích hợp, cùng UUID/payload. Receipt trùng hợp lệ trả lại; đổi payload cùng UUID bị từ chối. Không phải cơ chế retry vô hạn.

## 6. Mười câu thầy hay hỏi

| Câu hỏi | Câu trả lời cần thuộc |
|---|---|
| TCP đã tin cậy, vì sao còn ACK? | TCP xác nhận byte, không xác nhận DB commit. ACK nghiệp vụ trả sau commit. |
| TCP có ranh giới message không? | Không. Đọc N big-endian, kiểm 1..1 MiB, rồi readFully N byte JSON UTF-8. |
| Nộp có gửi điểm không? | SUBMIT chỉ có attemptId; Server chấm snapshot và Answers đã lưu. |
| Mất mạng/tắt Client có tự nộp? | Disconnect/GOODBYE không phải SUBMIT. ACTIVE vẫn chốt khi tới deadline. |
| Xác thực lại giữ gì? | Cùng ca+UID giữ lượt, đáp án đã commit, revision, deadline; đổi kết nối/token. Người dùng AUTH lại, không tự reconnect. |
| Đình chỉ quá hạn có 0 không? | Giữ SUSPENDED, Score null, không tự chấm 0. Cho tiếp tục chỉ trước hạn. |
| Nộp hai lần hay đua timer? | Khóa + guard ACTIVE + tx chốt bài; lần sau trả kết quả đã chốt. SUBMIT không dùng receipt SAVE. |
| Bcrypt bảo vệ đường truyền không? | Không. Nó bảo vệ hash mật khẩu trong DB; Socket hiện chưa TLS. |
| Snapshot/trộn đề thế nào? | Snapshot theo ca; publicView bỏ khóa đáp án; GUI hiện truyền shuffle=false. |
| 64 reader chứng minh 64 Client? | Không. Giới hạn mỗi listener, không phải tổng thread JVM hay phép đo 64 máy. |

## 7. Năm lý thuyết DB cần nói bằng ví dụ

- **Transaction/ACID:** đáp án + receipt hoặc bài nộp + trạng thái lượt cùng commit/rollback. Dùng JDBC setAutoCommit(false); không tự tuyên bố isolation SERIALIZABLE.
- **Khóa:** synchronized ở một JVM; SELECT FOR UPDATE ở DB; UNIQUE là constraint bền; GET_LOCK bảo vệ một runtime/catalog. Bốn việc khác nhau.
- **PreparedStatement:** bind giá trị bằng dấu `?`, không nối mã/mật khẩu người dùng vào SQL.
- **PK/FK/UNIQUE/AUTO_INCREMENT:** UID/GroupID do DB cấp; lấy generated keys; khóa ghép không đồng nghĩa UNIQUE từng cột.
- **NULL:** chưa chấm khác điểm 0. Thống kê giữ phân biệt; group lúc thi lấy từ ca, không suy roster quá khứ từ danh sách hiện tại.

## 8. Ba câu SELECT để tập giải thích (chỉ đọc)

```sql
SELECT s.UID,s.StudentID,g.GroupID,g.WorkspaceID
FROM Students s JOIN SGroups g ON g.GroupID=s.GroupID
WHERE g.WorkspaceID=1 AND s.StudentID='DEMO000001';

SELECT a.AttemptID,a.HostExamID,a.UID,a.State,a.Revision,
       a.Score,a.SubmissionID
FROM ExamAttempts a JOIN ExamSessions s ON s.HostExamID=a.HostExamID
WHERE s.WorkspaceID=1 ORDER BY a.AttemptID;

SELECT r.AttemptID,r.RequestID,r.AcceptedRevision,r.AcceptedAt
FROM AttemptRequests r WHERE r.AttemptID=1;
```

Các ID trong câu lệnh là ví dụ; không có nghĩa ca/lượt 1 đang là ca cần thi. Không SELECT PasswordHash để trình chiếu; không mở tệp cấu hình/tài khoản chứa mật khẩu khi vấn đáp.

## 9. Kịch bản chỉ code 5 phút

- Phút 1: ba module; mở ca và accept Socket.
- Phút 2: FramedConnection + Protocol, vì sao dùng framing.
- Phút 3: đường SAVE đến transaction/ACK; retry và revision.
- Phút 4: authenticate/tick/finish; bảng dữ liệu và các ID.
- Phút 5: Snapshot.publicView/score, Thống kê và các giới hạn chưa TLS/LAN hai máy.

Số liệu 20/24 Client là phép đo cũ loopback 01/12/2026; các ảnh Client 15/12 là DEMO riêng 10/24/64 câu. Không đổi chúng thành bằng chứng chạy LAN hai máy hoặc tải 64 Client.
