# Ôn vấn đáp Quizz LAN TCP — bản tinh gọn để học

Bản ôn tập biên soạn ngày **15/12/2026**, xuất bản cùng source trên GitHub ngày **20/12/2026**. Liên kết code trỏ vào các module trong repository; số dòng là điểm bắt đầu tra cứu, dùng thêm tên hàm khi source thay đổi. Xem [HOC-CODE-DATABASE.md](HOC-CODE-DATABASE.md) để đối chiếu giao diện và database của bản bàn giao.

**Cách học:** học phần 1–4 trước; dùng [MO-CODE-KHI-VAN-DAP.md](MO-CODE-KHI-VAN-DAP.md) để mở file khi trình bày. Không cần thuộc toàn bộ source: phải nói được nguyên lý, chỉ đúng đoạn áp dụng và giải thích tình huống lỗi.

## 1. Trọng tâm theo đúng đề tài

Đề tài: **Hệ thống thi trắc nghiệm trên LAN theo mô hình Client–Server sử dụng TCP**. Vì vậy ưu tiên **lập trình mạng và giao thức**, sau đó tính nhất quán bài thi; giao diện và Thống kê là phần hỗ trợ.

| Ưu tiên | Phần phải hiểu | Phải chỉ được |
|---|---|---|
| 1 | TCP/Socket, luồng byte, đóng khung, JSON UTF-8 | FramedConnection.read/write; Protocol.decode |
| 2 | Server bind/accept; Client HELLO/AUTH; request/response/event | ExamRuntime.open; StartServer.accept/serve; StartClient |
| 3 | Một click tới DB và ACK; retry/revision; đồng thời | saveChoice → handle SAVE_ANSWER → ExamStore.tx |
| 4 | Khôi phục, deadline, nộp/chấm, offline, đình chỉ | authenticate; tick; finish; Snapshot |
| 5 | CSDL, JavaFX, bảo mật, kiểm thử, Thống kê | Khóa/constraint, runLater, bcrypt, số liệu và giới hạn |

**Câu giới thiệu khoảng 30 giây:** “Đồ án của em là hệ thống thi trắc nghiệm trong LAN. Server quản lý đề, ca, tài khoản và dữ liệu MySQL; Client phục vụ sinh viên. Hai bên trao đổi JSON qua TCP có đóng khung. Em đặt xác thực, kiểm deadline, lưu đáp án và chấm điểm tại Server. Client chỉ coi đáp án đã lưu khi nhận xác nhận nghiệp vụ sau commit; khi mất kết nối sẽ xác thực lại để lấy đúng lượt và thời hạn cũ.”

## 2. Lý thuyết cần hiểu — gắn ngay với code

| Khái niệm | Hiểu và nói ngắn gọn | Code áp dụng |
|---|---|---|
| LAN, IP, cổng | LAN là mạng cục bộ. IP xác định đầu mạng; cổng xác định dịch vụ. IP không là tài khoản hay máy vật lý duy nhất. | [LanAddresses.java:7](../QuizzServer/src/main/java/utils/LanAddresses.java#L7); [StartServer.java:43](../QuizzServer/src/main/java/services/StartServer.java#L43) |
| TCP và UDP | TCP có kết nối, đưa luồng byte có thứ tự và truyền lại khi cần; UDP là datagram, ứng dụng phải tự xử lý thêm mất/thứ tự nếu cần. Thi chọn TCP để giảm phần tự làm độ tin cậy. | [ExamRuntime.java:26](../QuizzServer/src/main/java/exam/ExamRuntime.java#L26); [StartClient.java:35](../QuizzClient/src/main/java/services/StartClient.java#L35) |
| Tầng mạng | IP ở tầng Internet, TCP ở tầng Transport; framing/JSON/HELLO là giao thức ứng dụng Quizz. Cổng không phải địa chỉ IP. | `Socket` + `FramedConnection` + `Protocol` |
| Socket/ServerSocket | ServerSocket bind và accept; mỗi lần accept trả một Socket riêng. Các kết nối có thể cùng cổng Server nhưng khác endpoint phía Client. | [StartServer.java:33](../QuizzServer/src/main/java/services/StartServer.java#L33) |
| Luồng byte/đóng khung | TCP không giữ ranh giới mỗi write. Ứng dụng tự quy định một thông điệp dài bao nhiêu byte. | [FramedConnection.java:11](../QuizzCommon/src/main/java/quizz/protocol/FramedConnection.java#L11) |
| JSON, UTF-8, big-endian | JSON biểu diễn dữ liệu; UTF-8 mã hóa chữ thành byte. Big-endian ghi byte cao trước. JSON vẫn cần framing vì TCP không chia message. | [FramedConnection.java:20](../QuizzCommon/src/main/java/quizz/protocol/FramedConnection.java#L20); [Protocol.java:50](../QuizzCommon/src/main/java/quizz/protocol/Protocol.java#L50) |
| TCP ACK và ACK nghiệp vụ | TCP ACK do hệ điều hành xử lý; không chứng minh DB đã lưu. RESPONSE của Quizz mới xác nhận nghiệp vụ sau commit. | [ExamStore.java:18](../QuizzServer/src/main/java/exam/ExamStore.java#L18); [StartServer.java:51](../QuizzServer/src/main/java/services/StartServer.java#L51) |
| RPC/Future/EVENT | RPC là yêu cầu–phản hồi. Future là kết quả bất đồng bộ. EVENT là thông báo đẩy riêng, không phải ACK của request đang chờ. | [StartClient.java:64](../QuizzClient/src/main/java/services/StartClient.java#L64) |
| Thread/executor/queue | Thread thực thi; executor quản lý task; queue giữ việc chờ. Nhiều Socket không đồng nghĩa nghiệp vụ DB hoàn toàn song song. | [StartServer.java:17](../QuizzServer/src/main/java/services/StartServer.java#L17); [StartClient.java:22](../QuizzClient/src/main/java/services/StartClient.java#L22) |
| Transaction/khóa | Transaction gom thay đổi: commit toàn bộ hoặc rollback. synchronized bảo vệ trong JVM; FOR UPDATE khóa hàng DB; UNIQUE chống trùng khóa nghiệp vụ. | [ExamStore.java:15](../QuizzServer/src/main/java/exam/ExamStore.java#L15); [ExamEngine.java:175](../QuizzServer/src/main/java/exam/ExamEngine.java#L175) |
| Idempotency/revision | Gửi lại cùng ý định không áp thêm lần nữa; revision là số phiên bản tăng theo thay đổi được chấp nhận. | [ExamEngine.java:106](../QuizzServer/src/main/java/exam/ExamEngine.java#L106) |
| Snapshot/DTO | Snapshot là bản đề đóng băng theo ca. DTO là dữ liệu được chọn lọc để truyền, ở đây bỏ khóa đáp án. | [Snapshot.java:13](../QuizzServer/src/main/java/exam/Snapshot.java#L13); [Snapshot.java:28](../QuizzServer/src/main/java/exam/Snapshot.java#L28) |
| Bcrypt/TLS | Bcrypt băm mật khẩu lưu DB; TLS bảo vệ kênh truyền. Bản này dùng Socket thường, chưa có TLS. | [Passwords.java:10](../QuizzServer/src/main/java/exam/Passwords.java#L10); [StartClient.java:19](../QuizzClient/src/main/java/services/StartClient.java#L19) |
| OOP/interface/generic | Đóng gói giữ state private; interface định nghĩa hợp đồng; generic giữ kiểu kết quả. Ví dụ Transport có event/close, Work<T> nhận công việc trong transaction; Fault kế thừa RuntimeException. | [ExamEngine.java:22](../QuizzServer/src/main/java/exam/ExamEngine.java#L22); [ExamStore.java:14](../QuizzServer/src/main/java/exam/ExamStore.java#L14); [Protocol.java:51](../QuizzCommon/src/main/java/quizz/protocol/Protocol.java#L51) |
| PK/FK/UNIQUE | PK định danh hàng; FK liên kết và kiểm toàn vẹn; UNIQUE ngăn trùng tổ hợp. StudentID khác UID; một ca+UID chỉ có một lượt. | [V002__server_authoritative_exams.sql:15](../QuizzServer/src/main/resources/db/migration/V002__server_authoritative_exams.sql#L15) |
| Phân lớp | Controller nhận thao tác UI; service/engine xử lý nghiệp vụ; DAO/store truy cập DB; model/DTO mang dữ liệu. Mục đích là tách trách nhiệm để sửa/kiểm tra dễ hơn. | `TestHostExam → StartClient`; `StatisticsPane → StatisticsService/StatisticsDAO` |
| JDBC/JavaFX/Maven | JDBC truy cập MySQL; JavaFX/FXML tạo UI; Maven build/dependency/test ba module. DB/network chạy nền, render về FX thread. | [ExamStore.java:16](../QuizzServer/src/main/java/exam/ExamStore.java#L16); [TestHostExam.java:29](../QuizzClient/src/main/java/controller/TestHostExam.java#L29); `pom.xml` |

TCP bắt tay SYN → SYN-ACK → ACK, truyền lại, kiểm thứ tự/luồng/tắc nghẽn là việc TCP stack của hệ điều hành. Code Java gọi Socket để dùng TCP; **không tự hiện thực lại TCP**. TCP không tự bảo đảm commit DB, bí mật đường truyền hay khôi phục đúng tài khoản.

## 3. Các phần phải trả lời và chỉ code được

### 01. Chương trình khởi động, ba module làm gì?

**Nói:** Common chứa giao thức chung; Server quản trị/JDBC/engine; Client nhập tài khoản, hiển thị đề và gửi lựa chọn. MySQL nằm phía Server. JavaFX nạp FXML; runtime ca sống theo ứng dụng, không theo tab.

**Chỉ code:** [Main.java:52](../QuizzServer/src/main/java/app/Main.java#L52) → `Main.start` → background `ExamRuntime.get`; Client tại [Main.java:45](../QuizzClient/src/main/java/application/Main.java#L45). Cấu hình JDBC tại [DatabaseConfig.java:12](../QuizzServer/src/main/java/utils/DatabaseConfig.java#L12).

**Hiểu thêm:** entry đóng gói qua `app.Launcher` / `application.Launcher`. Server chỉ kiểm có schema V002, không tự migration. Phần UI/DAO/model có nguồn kế thừa ttasc/Quizz; protocol JSON/engine ca là phần phát triển tiếp, xem `NOTICE`.

### 02. Server mở cổng và nhận nhiều Client ở đâu?

**Nói:** GUI gửi cấu hình ca xuống ExamRuntime.open. Server bind cổng, lưu ca WAITING và snapshot trong transaction rồi mới chạy accept. Mỗi Socket có reader/writer; IP nguồn lấy trực tiếp từ Socket.

**Chỉ code:** [Exam_controller.java:1260](../QuizzServer/src/main/java/controllers/Exam_controller.java#L1260) → [ExamRuntime.java:25](../QuizzServer/src/main/java/exam/ExamRuntime.java#L25) → [ExamEngine.java:51](../QuizzServer/src/main/java/exam/ExamEngine.java#L51) → [StartServer.java:33](../QuizzServer/src/main/java/services/StartServer.java#L33) → `serve`.

**Đào sâu:** accept không phải AUTH. TCP Client có thể kết nối thành công rồi bị đóng nếu reader đã đầy. Chuyển tab không mở lại cổng hoặc reset thời gian.

### 03. Một thông điệp được đọc/ghi thế nào?

**Nói:** Khung gồm **4 byte N big-endian + đúng N byte JSON UTF-8**. N tính cả envelope JSON, không tính prefix; giới hạn 1..1.048.576 byte. readInt/readFully xử lý frame bị chia hoặc nhiều frame nối nhau; chỉ parse khi đủ thân.

**Chỉ code:** [FramedConnection.java:11](../QuizzCommon/src/main/java/quizz/protocol/FramedConnection.java#L11) và [FramedConnection.java:18](../QuizzCommon/src/main/java/quizz/protocol/FramedConnection.java#L18).

**Đào sâu:** một read không chắc đủ message; số ký tự không bằng số byte UTF-8. EOF giữa khung làm lỗi, không lưu nửa message. synchronized write ngăn header/body các lần ghi bị xen, không thay thế transaction.

### 04. JSON và giao thức Quizz kiểm gì?

**Nói:** Envelope đúng năm field: protocolVersion, type, requestId, sessionToken, payload. Codec kiểm version/type/schema/UUID/token format; engine kiểm tiếp payload và quyền.

**Chỉ code:** [Protocol.java:16](../QuizzCommon/src/main/java/quizz/protocol/Protocol.java#L16) → [Protocol.java:37](../QuizzCommon/src/main/java/quizz/protocol/Protocol.java#L37) → [ExamEngine.java:81](../QuizzServer/src/main/java/exam/ExamEngine.java#L81).

**Đào sâu:** JSON/UTF-8 lỗi, trùng khóa, trailing JSON, quá giới hạn bị từ chối. Lỗi frame/codec đóng socket; Fault nghiệp vụ sau decode được RESPONSE lỗi. Không deserialize Java object tùy ý và không dùng Object Streams trong đường v2.

### 05. Client xác thực và vào phòng chờ?

**Nói:** Client connect → HELLO kiểm HostExamID → AUTH gửi mã/mật khẩu. Server tìm sinh viên trong nhóm của ca, kiểm bcrypt; tạo hoặc lấy cùng lượt, ghi kết nối rồi cấp token. WAITING trả trạng thái nhưng chưa gửi câu hỏi.

**Chỉ code:** [Connect_Server.java:32](../QuizzClient/src/main/java/controller/Connect_Server.java#L32) → [StartClient.java:32](../QuizzClient/src/main/java/services/StartClient.java#L32) → [ExamEngine.java:139](../QuizzServer/src/main/java/exam/ExamEngine.java#L139) → `view`.

**Đào sâu:** sessionToken là bí mật ngẫu nhiên 32 byte, base64url 43 ký tự, gắn peer trong RAM; ConnectionID chỉ là UUID kết nối. Token đúng regex chưa chắc có quyền. AUTH sai nhóm/tài khoản dùng AUTH_FAILED chung. Server không ép phải HELLO trước AUTH; đây là thứ tự của Client chính.

### 06. Giám thị bắt đầu thì Client nhận đề ra sao?

**Nói:** Bắt đầu ca ghi StartedAt/DeadlineAt chung, chuyển RUNNING rồi broadcast EVENT STATE có đề công khai. Reader Client cập nhật state, controller đưa lên FX thread để render.

**Chỉ code:** [ExamSessionPane.java:29](../QuizzServer/src/main/java/controllers/ExamSessionPane.java#L29) → [ExamEngine.java:72](../QuizzServer/src/main/java/exam/ExamEngine.java#L72) → `broadcast` → [StartClient.java:74](../QuizzClient/src/main/java/services/StartClient.java#L74) → [TestHostExam.java:43](../QuizzClient/src/main/java/controller/TestHostExam.java#L43).

**Đào sâu:** mở cổng khác bắt đầu tính giờ. Gọi start lại khi RUNNING không đặt lại giờ; heartbeat/STATE có thể đọc trạng thái nếu chưa nhận EVENT.

### 07. Click đáp án đi qua những đâu? — trọng tâm nhất

**Nói:** UI hiển thị lựa chọn tạm trước. changes executor xếp click theo thứ tự, tạo revision kế và requestId; writer gửi SAVE_ANSWER. Server kiểm token/owner/thời gian/receipt/revision/choice rồi ghi Answers và receipt cùng transaction. Commit xong mới gửi RESPONSE; Client ghép đúng requestId, nhận canonical state và cập nhật UI.

**Chỉ code:** [TestHostExam.java:117](../QuizzClient/src/main/java/controller/TestHostExam.java#L117) → [StartClient.java:92](../QuizzClient/src/main/java/services/StartClient.java#L92) → [ExamEngine.java:102](../QuizzServer/src/main/java/exam/ExamEngine.java#L102) → [ExamStore.java:15](../QuizzServer/src/main/java/exam/ExamStore.java#L15) → [StartServer.java:51](../QuizzServer/src/main/java/services/StartServer.java#L51) → [StartClient.java:67](../QuizzClient/src/main/java/services/StartClient.java#L67).

**Đào sâu:** chọn radio chưa đồng nghĩa đã lưu. acceptedAt là lúc Server kiểm tra trong giao dịch sau khóa, không là lúc click hoặc lúc ACK về. EVENT STATE không hoàn thành Future của SAVE.

### 08. Mất ACK, retry và chọn liên tục?

**Nói:** Client thử gửi SAVE tối đa hai lần khi timeout, giữ cùng UUID và payload. Server lưu receipt theo (AttemptID,RequestID); cùng hash trả receipt, khác payload trả REQUEST_ID_REUSED. Mutation mới phải revision đúng Server+1.

**Chỉ code:** [StartClient.java:99](../QuizzClient/src/main/java/services/StartClient.java#L99) → [ExamEngine.java:106](../QuizzServer/src/main/java/exam/ExamEngine.java#L106) → `REVISION_CONFLICT`.

**Đào sâu:** DB commit nhưng ACK mất thì chưa thể kết luận mất bài. Retry receipt hoặc đọc STATE/AUTH để biết dữ liệu chuẩn. Nhiều click đi một changes queue; sequence giúp ACK cũ không xóa dirty của click mới. Không có cơ chế tự gộp và bảo đảm mọi click lỗi đều được gửi lại; Client không tự reconnect.

### 09. Mất mạng/đăng nhập lại khôi phục gì?

**Nói:** Server lưu lượt theo HostExamID+UID. Khi Socket mất, disconnect thu token/clear ActiveConnectionID nhưng không chấm bài. Người dùng AUTH lại đúng ca để nhận cùng AttemptID, Answers, Revision và deadline, có ConnectionID/token mới.

**Chỉ code:** [ExamEngine.java:209](../QuizzServer/src/main/java/exam/ExamEngine.java#L209) → [ExamEngine.java:151](../QuizzServer/src/main/java/exam/ExamEngine.java#L151); Client [StartClient.java:132](../QuizzClient/src/main/java/services/StartClient.java#L132) và [TestHostExam.java:97](../QuizzClient/src/main/java/controller/TestHostExam.java#L97).

**Đào sâu:** IP không là khóa khôi phục. Hai Client cùng tài khoản trong cùng ca: ALREADY_ONLINE nếu phiên cũ còn sống; không tự chiếm phiên. Đáp án chưa ACK không tự lấy từ local vào bài khôi phục; dữ liệu đã commit có thể đã có trong DB dù ACK bị mất.

### 10. Deadline, offline và đồng hồ Client?

**Nói:** Deadline do Server ghi cho ca; vào muộn hoặc xác thực lại không thêm thời gian. tick quét các lượt ACTIVE đến hạn, kể cả offline. Client chỉ hiển thị ước lượng từ serverNow và nanoTime, không quyết định điểm/hết hạn.

**Chỉ code:** [ExamEngine.java:76](../QuizzServer/src/main/java/exam/ExamEngine.java#L76) → [ExamEngine.java:187](../QuizzServer/src/main/java/exam/ExamEngine.java#L187) → [ExamEngine.java:197](../QuizzServer/src/main/java/exam/ExamEngine.java#L197); [ServerClock.java:6](../QuizzClient/src/main/java/services/ServerClock.java#L6).

**Đào sâu:** now >= deadline là hết hạn. Tick fixedDelay khoảng mỗi giây, không real time tuyệt đối; SAVE/SUBMIT cũng kiểm hạn. Server tắt thì không có timer chạy, nhưng khi khởi động lại constructor tick xử lý quá hạn. Không bảo vệ khỏi quản trị viên sửa giờ Server.

### 11. Nộp và chấm, hai yêu cầu đua nhau?

**Nói:** Client.submit vào cùng queue sau các lần lưu, còn dirty thì chặn. SUBMIT chỉ gửi attemptId; finish lấy đáp án đã lưu và khóa đáp án của snapshot để chấm. Ghi Submissions và trạng thái/điểm/SubmissionID của ExamAttempts cùng transaction.

**Chỉ code:** [StartClient.java:107](../QuizzClient/src/main/java/services/StartClient.java#L107) → [ExamEngine.java:118](../QuizzServer/src/main/java/exam/ExamEngine.java#L118) → [ExamEngine.java:189](../QuizzServer/src/main/java/exam/ExamEngine.java#L189) → [Snapshot.java:35](../QuizzServer/src/main/java/exam/Snapshot.java#L35).

**Đào sâu:** điểm = đúng/tổng×10, HALF_UP hai số; không chọn là sai. finish chỉ áp dụng ACTIVE nên nộp lặp/đua deadline chỉ tạo một kết quả dưới khóa. SUBMIT không dùng receipt như SAVE; idempotency của nó dựa terminal state. Đóng Client/GOODBYE không tự nộp.

### 12. Thread, queue và khóa bảo vệ gì?

**Nói:** Server có accept thread, pool reader và writer/queue riêng mỗi Socket. Engine synchronized tuần tự hóa mutation; DB khóa ca trước lượt và có UNIQUE. Client có reader, writer, changes executor và heartbeat scheduler.

**Chỉ code:** [StartServer.java:17](../QuizzServer/src/main/java/services/StartServer.java#L17) / [StartServer.java:63](../QuizzServer/src/main/java/services/StartServer.java#L63); [StartClient.java:22](../QuizzClient/src/main/java/services/StartClient.java#L22); [ExamEngine.java:88](../QuizzServer/src/main/java/exam/ExamEngine.java#L88) / [ExamEngine.java:175](../QuizzServer/src/main/java/exam/ExamEngine.java#L175); [V002__server_authoritative_exams.sql:20](../QuizzServer/src/main/resources/db/migration/V002__server_authoritative_exams.sql#L20).

**Đào sâu:** 64 reader là mặc định mỗi listener, không là tổng thread JVM hoặc kết quả đo tải. SynchronousQueue không chứa task chờ; reader đầy đóng Socket mới. Writer queue 8 đầy đóng peer. Client singleThreadExecutor không có bound 8 này. JDBC còn chờ trong khóa Java nên một ca chậm có thể ảnh hưởng ca khác.

### 13. Snapshot và bảo mật?

**Nói:** Snapshot đóng băng câu/thứ tự/đáp án đúng theo ca. publicView tạo DTO chỉ có nội dung/ID/phương án để Client không nhận khóa đáp án. Bcrypt bảo vệ lưu mật khẩu, chưa có TLS nên chưa mã hóa kênh AUTH/token.

**Chỉ code:** [Snapshot.java:13](../QuizzServer/src/main/java/exam/Snapshot.java#L13) / [Snapshot.java:28](../QuizzServer/src/main/java/exam/Snapshot.java#L28); [Passwords.java:11](../QuizzServer/src/main/java/exam/Passwords.java#L11); [ExamEngine.java:171](../QuizzServer/src/main/java/exam/ExamEngine.java#L171).

**Đào sâu:** sửa ngân hàng không đổi snapshot cũ; không phải trộn riêng từng sinh viên. Engine hỗ trợ shuffle nhưng đường GUI mở ca hiện truyền false tại [Exam_controller.java:1271](../QuizzServer/src/main/java/controllers/Exam_controller.java#L1271). Có kiểm schema/owner/choice/revision/deadline, chưa chống giả Client hoặc gian lận toàn diện.

### 14. Đình chỉ, đóng ca, ngừng cổng và restart?

**Nói:** Đình chỉ giữ đáp án, chưa chấm, thu token; cho tiếp tục cần còn hạn và AUTH lại. Đóng ca chốt ACTIVE nhưng có thể giữ listener xem kết quả; ngừng cổng chỉ sau kết thúc; thoát Server không chốt sớm.

**Chỉ code:** [ExamEngine.java:217](../QuizzServer/src/main/java/exam/ExamEngine.java#L217) / [ExamEngine.java:226](../QuizzServer/src/main/java/exam/ExamEngine.java#L226) / [ExamEngine.java:235](../QuizzServer/src/main/java/exam/ExamEngine.java#L235) / [ExamRuntime.java:34](../QuizzServer/src/main/java/exam/ExamRuntime.java#L34) / [ExamRuntime.java:16](../QuizzServer/src/main/java/exam/ExamRuntime.java#L16).

**Đào sâu:** SUSPENDED kéo đến quá hạn vẫn chưa chấm, không tự điểm 0, không resume quá hạn. Restart lấy GET_LOCK theo catalog, đánh dấu kết nối cũ, tick rồi phục hồi cổng đã lưu; token RAM cũ hết hiệu lực. GET_LOCK khác row lock, không thay thế transaction.

### 15. Database, JavaFX và Thống kê mới?

**Nói:** PreparedStatement bind tham số; try-with-resources đóng JDBC; commit sau work, exception thì rollback. Network/DB làm nền, UI cập nhật qua Platform.runLater. Thống kê chỉ đọc theo workspace và dùng điểm chính thức, không chấm lại hoặc cập nhật điểm.

**Chỉ code:** [ExamStore.java:15](../QuizzServer/src/main/java/exam/ExamStore.java#L15) / [ExamStore.java:49](../QuizzServer/src/main/java/exam/ExamStore.java#L49); [TestHostExam.java:29](../QuizzClient/src/main/java/controller/TestHostExam.java#L29); [StatisticsDAO.java:12](../QuizzServer/src/main/java/statistics/StatisticsDAO.java#L12) → [StatisticsService.java:22](../QuizzServer/src/main/java/statistics/StatisticsService.java#L22) → [StatisticsPane.java:92](../QuizzServer/src/main/java/statistics/StatisticsPane.java#L92).

**Đào sâu:** thống kê giữ 0 khác null, chống trùng bài cũ liên kết lượt, phân tích câu theo một ca và bản đề lưu lúc thi. generation bỏ kết quả tải cũ, rời màn hình dọn executor/binding. Ngưỡng phân tích không là ngưỡng chính thức và không ghi DB; CSS đẹp không chứng minh nghiệp vụ đúng.

## 4. Thuộc một luồng xuyên suốt, không học rời từng file

```text
Mở ca → ServerSocket → lưu WAITING + snapshot → accept
Client connect → HELLO → AUTH → phòng chờ (questions rỗng)
Giám thị start → deadline chung → EVENT STATE → Client hiện đề
RadioButton → saveChoice → SAVE_ANSWER → khóa + kiểm tra + transaction
commit → RESPONSE đúng requestId → Client xác nhận đã lưu
SUBMIT hoặc Server tick → finish → Submissions + ExamAttempts → kết quả
Mất kết nối → AUTH lại → cùng lượt/deadline, token mới
```

Ví dụ giả: ca 12, UID 55, lượt 42, câu 101, chọn đáp án 3, revision 1, request R. Server commit Answers+receipt; ACK mất; R gửi lại cùng nội dung trả replayed, không ghi lần hai. Nếu đăng nhập lại, lấy lượt 42 và dữ liệu DB, không tạo deadline mới. Không dùng ví dụ này làm tài khoản thật.

## 5. Bốn đoạn code ngắn nên chỉ và giải thích

### Đọc đủ frame

```java
    public Protocol.Message read()throws IOException {
        int length=input.readInt();if(length<1 || length>Protocol.MAX_FRAME)throw new Protocol.Fault("BAD_LENGTH");
        byte[] bytes=new byte[length];input.readFully(bytes);
        try {StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes));}
        catch(CharacterCodingException e){throw new Protocol.Fault("BAD_UTF8");}
        return Protocol.decode(bytes);
    }
```

readInt đọc bốn byte; kiểm kích thước; readFully đọc đủ N byte; decoder bắt UTF-8 lỗi; cuối cùng mới decode JSON. EOF giữa khung làm lỗi.

### Tuần tự ghi frame

```java
    public synchronized void write(Protocol.Message message)throws IOException {
        byte[] bytes=Protocol.encode(message);if(bytes.length<1 || bytes.length>Protocol.MAX_FRAME)throw new Protocol.Fault("BAD_LENGTH");
        output.writeInt(bytes.length);output.write(bytes);output.flush();
    }
```

Jackson encode ra byte, lấy bytes.length, ghi prefix rồi thân và flush trong cùng synchronized. flush không chứng minh DB đã lưu.

### Commit trước khi trả kết quả

```java
    public <T>T tx(Work<T> work) {
        try(Connection c=source.getConnection()) {
            c.setAutoCommit(false);
            try {T result=work.run(c);c.commit();return result;}
            catch(Exception failure){c.rollback();throw failure;}
        }catch(Protocol.Fault failure){throw failure;}
        catch(Exception failure){throw new Protocol.Fault("DB_UNAVAILABLE");}
    }
```

work.run trả kết quả tạm; c.commit thành công mới return. Exception làm rollback; success response nằm ở StartServer sau engine.handle.

### Nhận retry bằng receipt

```java
                        String hash=sha(peer.attemptId+":"+revision+":"+question+":"+answer);var receipt=rows(c,"SELECT PayloadHash,AcceptedRevision,AcceptedAt FROM AttemptRequests WHERE AttemptID=? AND RequestID=?",peer.attemptId,request.requestId());
                        if(!receipt.isEmpty()) {
                            if(!receipt.get(0).path("PayloadHash").asText().equals(hash))throw new Fault("REQUEST_ID_REUSED");
                            return object().put("acceptedRevision",receipt.get(0).path("AcceptedRevision").asLong()).put("acceptedAt",receipt.get(0).path("AcceptedAt").asLong()).put("replayed",true).set("state",view(s,a));
                        }
                        requireEditable(s,a,now);if(revision!=a.path("Revision").asLong()+1)throw new Fault("REVISION_CONFLICT");
```

Tra receipt trước kiểm revision kế. Hash khớp trả biên nhận cũ và state hiện tại; hash khác từ chối; request mới mới phải đủ điều kiện chỉnh sửa.

## 6. Hợp đồng giao thức và thông số cần nhớ

| Request | Payload chính | Ý nghĩa |
|---|---|---|
| HELLO | object rỗng | Metadata ca, chưa đề; Client đối chiếu HostExamID |
| AUTH | hostExamId, studentId, password | Kiểm tài khoản/nhóm; trả state, token, connectionId |
| STATE / HEARTBEAT | attemptId | Trạng thái chuẩn; cập nhật liên lạc, có thể chốt quá hạn |
| SAVE_ANSWER | attemptId, revision, questionId, answerId | answerId=null để bỏ chọn; trả acceptedRevision/acceptedAt/replayed/state |
| SUBMIT | attemptId | Chốt bằng dữ liệu Server đã lưu |
| WINDOW_EVENT | attemptId, eventId, clientAt, observations | Quan sát cửa sổ; thời điểm Client khai không dùng chấm |
| GOODBYE | attemptId | Trả state rồi đóng kết nối, không tự nộp |

RESPONSE có requestId tương ứng, payload ok/serverNow/data hoặc errorCode/message. EVENT có requestId=null, payload event=STATE hoặc SUSPENDED. Source: [Protocol.java:14](../QuizzCommon/src/main/java/quizz/protocol/Protocol.java#L14), [ExamEngine.java:81](../QuizzServer/src/main/java/exam/ExamEngine.java#L81), [StartClient.java:64](../QuizzClient/src/main/java/services/StartClient.java#L64).

| Thông số | Giá trị thực tế | Chỗ mở |
|---|---|---|
| Max frame / version | 1 MiB / 2 | Protocol:10 |
| Client connect / RPC | 5 giây / 8 giây | StartClient:35 / 88 |
| HELLO/AUTH chờ ngoài | 10 / 15 giây; RPC bên trong vẫn 8 giây | StartClient:38–40 |
| Retry SAVE | Tối đa 2 lần gửi, cùng UUID/payload; chỉ retry timeout | StartClient:99 |
| Heartbeat / timeout | Mỗi 5 giây / mặc định 20 giây, property clamp 10–300 | StartClient:43–46; ExamEngine:34 |
| Read Server | Trước AUTH 15 giây; sau AUTH timeout+1 giây | StartServer:35/49 |
| Read Client | Không setSoTimeout; reader có thể block đến dữ liệu/đóng Socket | StartClient:19/35/64 |
| Reader / writer queue | Mặc định 64 reader mỗi listener, property 1–64; queue writer 8 mỗi Socket | StartServer:17–26/63 |
| Tick deadline | Fixed delay 1 giây sau mỗi tick | ExamEngine:45 |

Phân biệt timeout RPC với mất Socket: timeout không tự rollback công việc từ xa. Client.close đóng Socket, làm lỗi các Pending còn trong map và dừng executor; không khẳng định mọi Future Server đều được hủy ngay khi writer lỗi. [StartClient.java:142](../QuizzClient/src/main/java/services/StartClient.java#L142), [StartServer.java:77](../QuizzServer/src/main/java/services/StartServer.java#L77).

**Ví dụ byte tự tính, không phải packet capture:** JSON `{"x":"A"}` có 9 byte → prefix `00 00 00 09`; `{"x":"Việt"}` có 14 byte UTF-8 → `00 00 00 0e`. Đây chỉ minh họa framing, thiếu envelope nên không qua codec. Hai frame liền nhau được hai lần read tách theo N; frame có thể bị chia bất kỳ giữa các lần đọc.

## 7. Câu đào sâu dễ gặp — trả lời trong một đến hai câu

| Câu hỏi | Trả lời |
|---|---|
| TCP tin cậy rồi, vì sao còn requestId/revision? | TCP lo byte; ứng dụng còn timeout/không biết commit. requestId nhận retry, revision kiểm thứ tự thay đổi. |
| Vì sao setTcpNoDelay(true)? | Tắt Nagle trên Socket để hạn chế chờ gộp các lần gửi nhỏ; không tạo ranh giới message hoặc bảo đảm độ trễ. Xem StartClient:35, StartServer:35. |
| Cùng requestId đổi payload? | REQUEST_ID_REUSED; UUID mới nhưng revision cũ/nhảy là REVISION_CONFLICT. |
| ACK về sau hạn có bị loại? | Không mặc nhiên. Thời điểm Server chấp nhận quyết định; receipt hợp lệ có thể replay sau hạn nếu token/quyền còn hợp lệ. |
| Nộp đúng lúc hết giờ? | Dùng now Server sau khóa. Timer và SUBMIT chung đường finish/guard ACTIVE nên chỉ một kết quả; lý do chốt tùy thời điểm kiểm tra. |
| Hai Client cùng một tài khoản? | Cùng ca bị ALREADY_ONLINE khi kết nối cũ còn hoạt động; chờ disconnect/timeout, không chiếm phiên bằng IP. |
| Hai Client khác tài khoản nhưng cùng IP? | Được nếu thuộc nhóm ca và còn điều kiện; UID/AttemptID mới là định danh nghiệp vụ. |
| Vào muộn/đổi giờ máy Client? | Không gia hạn: deadline Server chung ca, Client chỉ ước lượng hiển thị bằng nanoTime. |
| Kill Client có ghi được event đóng không? | Không bảo đảm. Heartbeat mất không cho biết mất mạng, mất điện hay cố tình thoát. |
| Mất focus có chứng minh gian lận? | Không. Chỉ là JavaFX quan sát; không biết ứng dụng khác hoặc ý định người dùng. |
| Bcrypt có che mật khẩu trên mạng không? | Không; nó bảo vệ hash lưu DB. Chưa TLS nên AUTH/token chưa được mã hóa đường truyền. |
| Token/UUID có chống giả Client toàn diện? | Không. Server kiểm quyền và dữ liệu nhưng Client bị sửa vẫn có thể gửi lựa chọn hợp lệ/bỏ báo focus. |
| Java synchronized thay UNIQUE được không? | Không. Khóa Java chỉ trong JVM; DB cần constraint/row lock. GET_LOCK chỉ chống hai runtime cùng catalog, không chống DBA. |
| 64 reader có nghĩa 64 thread JVM? | Không; còn writer, accept, timer, UI, GC... và giới hạn là mỗi listener. |
| Toàn hệ thống có chạy song song không? | Mạng có nhiều reader nhưng engine serialize mutations; JDBC chậm trong monitor có thể gây chờ. |
| Trộn đề riêng mỗi sinh viên? | Không, snapshot theo ca; GUI mở ca hiện truyền shuffle=false, dù engine có hỗ trợ shuffle. |
| Đình chỉ quá hạn chấm 0? | Không. SUSPENDED giữ đáp án/chưa chấm, không cho tiếp tục quá hạn. |
| Thống kê có chấm lại lịch sử? | Không. Lấy điểm lưu và bản đề lịch sử; thiếu dữ liệu thì báo giới hạn, không lấy đáp án ngân hàng hiện tại thay thế. |
| Vì sao cần ghi SQL tham số hóa? | Bind giá trị vào PreparedStatement thay nối chuỗi input; vẫn phải kiểm quyền/owner, không chỉ chống SQL injection. |

Các câu này được đối chiếu tại mục 3: receipt/revision → 08; deadline → 10–11; quyền → 05/09/13; thread/khóa → 12; đình chỉ → 14; UI/DB/thống kê → 15.

## 8. Định danh và bảng DB — không nhầm khi thầy chỉ sơ đồ

| Tên | Ý nghĩa / nơi lưu |
|---|---|
| ExamID | Đề trong Exams; một đề có thể mở nhiều ca |
| HostExamID | Ca: HostExams và ExamSessions; nhóm, cổng, snapshot, deadline |
| UID / StudentID | Students.UID là khóa nội bộ; StudentID là mã đăng nhập, tra trong nhóm của ca |
| AttemptID | Lượt trong ExamAttempts; UNIQUE(HostExamID,UID) |
| ConnectionID | UUID mỗi kết nối trong ExamConnections; đổi khi nối lại |
| sessionToken | Bí mật peer trong RAM, khác ConnectionID; không là khóa khôi phục DB |
| requestId | UUID từng request; SAVE có PK(AttemptID,RequestID) tại AttemptRequests |
| SubmissionsID | PK của Submissions; ExamAttempts.SubmissionID là FK nullable/unique, hai tên khác nhau |
| ExamAudit | Sự kiện quan sát/thao tác giám thị; ClientAt khác ReceivedAt |

Nguồn: [V002__server_authoritative_exams.sql:15](../QuizzServer/src/main/resources/db/migration/V002__server_authoritative_exams.sql#L15), [ExamEngine.java:139](../QuizzServer/src/main/java/exam/ExamEngine.java#L139), [ExamEngine.java:189](../QuizzServer/src/main/java/exam/ExamEngine.java#L189). Khóa ca trước lượt ở session()/attempt(); ExamStore không tự đặt isolation SERIALIZABLE, đừng suy từ tên transaction.

**Nhớ hai máy trạng thái riêng:** ca `WAITING → RUNNING → FINISHED` (hết hạn) hoặc `CLOSED` (giám thị đóng). Lượt mới là `ACTIVE`, có thể `SUSPENDED → ACTIVE` nếu được cho tiếp tục trước hạn; chốt thành `SUBMITTED` hoặc `EXPIRED`. Ca WAITING vẫn có lượt ACTIVE nhưng chưa được làm bài. Socket online/offline là trạng thái kết nối, không thay các trạng thái ca/lượt.

## 9. Kiểm thử và điều phải nói thật

Hồ sơ `goi-nop-quizz-v2/kiem-thu/acceptance-results.json` + `save-latency-raw.csv` ghi **20/24 TCP Client trên một máy, loopback**, giới hạn reader đặt 24, mỗi Client 5 vòng. 100/100 và 120/120 ACK, 0 lỗi/timeout; p95 khoảng 136,35/129,30 ms. Đây là phép đo cũ trong workspace, không phải chạy lại trong nhiệm vụ viết tài liệu.

- Đo từ nanoTime trước call SAVE tới RESPONSE đúng requestId/ok/acceptedRevision; gồm mạng, chờ khóa, DB/commit và đọc phản hồi; không đo click tới JavaFX render. [ReportAcceptance.java:32](../scripts/report/ReportAcceptance.java#L32).
- p95 là mẫu vị trí ceil(0,95×N) sau sort, max là lớn nhất đã quan sát. Server+driver chung JVM; CPU/heap không riêng Server. [ReportAcceptance.java:38](../scripts/report/ReportAcceptance.java#L38).
- ReaderLimitTest/FramingTest/EngineIntegrationTest/NetworkV2Test/ProcessRecoveryTest là nơi chỉ test liên quan; test có điều kiện môi trường có thể bị skip. Build đạt không bằng mọi integration/GUI/LAN đã đạt.
- Chưa có bằng chứng LAN hai máy vật lý trong hồ sơ trên; không lấy nhiều Socket cùng máy làm hai máy. Chưa có TLS/chống gian lận toàn diện/kiểm tải dài; không nói bảo mật tuyệt đối hoặc chịu 64 Client chỉ vì cấu hình 64.
- Khi test LAN: Client thứ hai dùng IP LAN Server, cùng cổng/ca, tài khoản khác cùng nhóm; 127.0.0.1 luôn là máy đang chạy Client. MySQL không cần phát cho Client; firewall và mạng phải cho tới cổng thi.

**Câu chốt nên dùng:** “Phần này em chỉ được luồng và cơ chế trong code. Kết quả thực nghiệm em giới hạn đúng điều kiện đã đo; phần chưa có bằng chứng em chưa kết luận.”
