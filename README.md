# Quizz LAN TCP — Hệ thống thi trắc nghiệm

**Ứng dụng desktop JavaFX tổ chức thi trắc nghiệm qua mạng LAN, theo mô hình Client–Server sử dụng TCP và MySQL.** Server quản lý ca thi, lưu đáp án và chấm điểm; Client dành cho sinh viên làm bài. Repository chứa source để clone, build và tiếp tục phát triển đề tài.

Bản cập nhật ngày **20/12/2026** hoàn thiện giao diện quản trị Server, trang Thống kê và tài liệu học code/database. Giao diện Client hai cột đã được cập nhật từ ngày 15/12/2026.

- **Thành viên 2 chạy Client:** [Clone, build và kết nối Server](docs/CHAY-CLIENT-MOI.md).
- **Thử một máy hoặc hai máy LAN:** [Hướng dẫn triển khai và đối chiếu ca thi](docs/thu-hai-may-lan.md).
- **Chuẩn bị vấn đáp:** [Bản đồ chức năng → hàm → database](docs/HOC-CODE-DATABASE.md).

![Giao diện Client hai cột với 10 câu hỏi](QuizzClient/ui-evidence/10-exam-10-1366.png)

*Ảnh kiểm chứng giao diện Client ngày 15/12/2026; số câu trong ảnh là dữ liệu thử, không phải số máy Client đồng thời.*

## 1. Chức năng

### Quizz Server — dành cho giám thị

- Mở không gian làm việc bằng tên giám thị và PIN workspace.
- Quản lý nhóm, hồ sơ sinh viên, môn học, ngân hàng câu hỏi và đề thi; tìm kiếm, lọc và lưu trữ danh mục.
- Nhập/xuất dữ liệu Excel theo chức năng hiện có; tạo đề từ các câu đã chọn trong ngân hàng.
- Chọn đề, nhóm, thời lượng và cổng TCP để mở ca ở trạng thái **WAITING**. Giám thị chủ động bắt đầu giờ chung; sinh viên chưa nhận câu hỏi trước khi ca bắt đầu.
- Xem lượt thi, trạng thái kết nối, IP lấy từ socket, heartbeat và nhật ký sự kiện cửa sổ của Client.
- Đình chỉ có lý do, cho phép tiếp tục khi ca còn mở và còn hạn; giữ đáp án đã lưu và deadline ban đầu.
- Lưu đáp án, chấm điểm theo bản chụp đề của ca và ghi kết quả vào MySQL. Trạng thái đã lưu phục vụ khôi phục sau kết nối lại hoặc khởi động lại Server.

Giao diện quản trị có sidebar, thẻ danh mục, thanh tìm/lọc và cách trình bày thống nhất giữa nhóm, môn, ngân hàng câu hỏi và đề thi.

### Quizz Client — dành cho sinh viên

- Form xác thực gồm mã sinh viên, mật khẩu tài khoản thi, IP Server, cổng TCP, mã ca và xác nhận đã đọc thông báo sự kiện cửa sổ.
- Phòng chờ hiển thị thông tin ca, chưa nhận đề trước giờ bắt đầu.
- Màn hình thi hai cột: nội dung câu hỏi/lựa chọn và khu vực thời gian, tiến độ, lưới câu hỏi, điều hướng, nộp bài.
- Phân biệt câu hiện tại, đã trả lời, chưa trả lời; lọc lưới câu và bỏ lựa chọn khi cần.
- Hiển thị riêng trạng thái đang lưu, đã được Server xác nhận, mất kết nối, đình chỉ, đang nộp và chưa xác định kết quả nộp.
- Chỉ hiển thị kết quả chính thức khi Server xác nhận; đăng nhập lại đúng ca để tiếp tục cùng lượt và deadline cũ.

**Client không truy cập MySQL trong luồng thi và không tự chấm điểm.** Việc chọn đáp án trên giao diện khác với việc đáp án đã được Server lưu và ACK.

### Thống kê kết quả thi

Trang Thống kê được tinh gọn để xem kết quả và truy xuất chi tiết:

| Thành phần | Nội dung |
|---|---|
| 4 chỉ số chính | Bài đã nộp, sinh viên tham gia, điểm trung bình, tỷ lệ đạt |
| 2 biểu đồ tổng quan | Phân bố điểm và lượt nộp theo thời gian |
| 5 tab | Tổng quan, Theo ca thi, Theo sinh viên, Theo môn học, Theo câu hỏi |
| Chế độ bảng | Sinh viên/Nhóm; Môn học/Đề thi |
| Bộ lọc | Thời gian, môn, nhóm; nâng cao theo đề, ca, sinh viên, trạng thái, khoảng điểm, ngưỡng phân tích, dữ liệu lưu trữ |
| Tra cứu bảng | Tìm kiếm, sắp xếp và phân trang 20/50/100 dòng |
| Xuất CSV | Toàn bộ dòng theo bộ lọc đã áp dụng, UTF-8 BOM, kèm metadata bộ lọc/thời điểm/múi giờ |

Điểm thống kê lấy từ kết quả chính thức đã lưu. `NULL` không được đổi thành 0; ngưỡng đạt chỉ phục vụ phân tích, không sửa điểm. Bộ lọc đang chỉnh và bộ lọc đã áp dụng được phân biệt rõ. Phân tích câu hỏi cần chọn đúng một ca có snapshot v2, không dùng ngân hàng hiện tại để chấm lại lịch sử. CSV có escape nội dung và xử lý giá trị có thể bị bảng tính hiểu là công thức.

Xem [mô tả triển khai Thống kê và giới hạn kiểm chứng](QuizzServer/UI-STATISTICS.md).

## 2. Kiến trúc và công nghệ

```text
Client sinh viên ── TCP v2 / JSON UTF-8 ── Server giám thị ── JDBC ── MySQL
       │                                         │
       └──────── QuizzCommon dùng chung ─────────┘
```

`QuizzCommon` là thư viện đóng gói cùng hai ứng dụng, không phải một dịch vụ mạng thứ ba.

| Thư mục | Vai trò |
|---|---|
| `QuizzCommon/` | Framing TCP, envelope giao thức, kiểm tra thông điệp, mã lỗi |
| `QuizzServer/` | JavaFX quản trị, engine ca thi, DAO/MySQL, chấm điểm và thống kê |
| `QuizzClient/` | JavaFX sinh viên, kết nối TCP, trạng thái lưu và nhật ký cửa sổ |
| `scripts/` | Chạy ứng dụng, DEMO và kiểm chứng trên môi trường riêng |
| `docs/` | Hướng dẫn build, LAN, migration, giao thức và học code |

Các phiên bản khai báo trong POM: **JDK 17**, JavaFX **21.0.2**, MySQL Connector/J **8.3.0**, Jackson **2.17.0**, Gson **2.8.9**, Apache POI **5.2.5**, jBCrypt **0.4**, JUnit Jupiter **5.11.4**. Dùng Maven để build ba module theo thứ tự Common → Client → Server; Server dùng MySQL 8.

## 3. Clone và build

Cần Git, **JDK 17** (`java`, `javac`), Maven và môi trường desktop hỗ trợ JavaFX. Ubuntu cần các thư viện GTK/đồ họa phù hợp. Build trên chính hệ điều hành sẽ chạy để Maven lấy thư viện native tương ứng.

### Build cả Server và Client

Các lệnh sau chạy từ thư mục gốc repository:

```bash
git clone https://github.com/tranvanvu06/Quizz-LAN-TCP.git
cd Quizz-LAN-TCP
mvn verify "-Dserver.jar.output=dist/QuizzServer.jar" "-Dclient.jar.output=dist/QuizzClient.jar"
```

JAR sau build:

```text
QuizzServer/dist/QuizzServer.jar
QuizzClient/dist/QuizzClient.jar
```

Maven có thể cần Internet trong lần đầu tải dependency. `mvn verify` chạy các test được bật trong môi trường; test MySQL/GUI có điều kiện sẽ bị bỏ qua khi chưa cấu hình môi trường thử riêng.

### Thành viên 2 chỉ build Client

```bash
mvn -pl QuizzClient -am verify "-Dclient.jar.output=dist/QuizzClient.jar"
java -Xmx256m -jar QuizzClient/dist/QuizzClient.jar
```

**Máy chỉ chạy Client không cần MySQL**, tài khoản JDBC hoặc file cấu hình Server.

### Cập nhật bản clone đã có

Lưu hoặc commit thay đổi riêng trước khi cập nhật:

```bash
git switch main
git pull --ff-only origin main
mvn verify "-Dserver.jar.output=dist/QuizzServer.jar" "-Dclient.jar.output=dist/QuizzClient.jar"
```

Nếu Git báo nhánh phân kỳ, cần tích hợp thay đổi riêng trước. Đóng ứng dụng đang dùng JAR cũ rồi build và mở lại bản mới.

**Quy ước đường dẫn:** các lệnh ở README dùng `dist`. Khi chạy `mvn verify` không có hai tham số output, POM mặc định tạo JAR ở `QuizzServer/bin/` và `QuizzClient/bin/`; các script `run-server.sh`/`run-client.sh` cũng dùng `bin`. Chạy đúng JAR của lần build vừa thực hiện.

## 4. Chuẩn bị database cho Server

**Clone source không sao chép QuizzDB, danh sách sinh viên, dữ liệu thi hoặc mật khẩu trên máy tác giả.** Repository chỉ cung cấp migration cấu trúc và công cụ DEMO riêng; không có mật khẩu thật/mặc định dùng chung.

1. Chuẩn bị MySQL 8, database và tài khoản ứng dụng của môi trường mình.
2. Sao chép file cấu hình mẫu rồi tự điền thông tin cục bộ:

   ```bash
   cp QuizzServer/config/database.properties.example QuizzServer/config/database.properties
   chmod 600 QuizzServer/config/database.properties
   ```

   Với PowerShell, dùng `Copy-Item` thay `cp` nếu cần và bảo vệ quyền truy cập file trên Windows.

3. Các khóa cấu hình: `db.url`, `db.user`, `db.password`. Chọn file bằng `QUIZZ_CONFIG` hoặc `-Dquizz.config=...`. Thứ tự ghi đè là system property `quizz.db.*` → biến `QUIZZ_DB_*` → file → giá trị mặc định.
4. **Database mới hoàn toàn trống:** áp dụng V001 rồi V002 theo [hướng dẫn migration](docs/migration-v2.md). **Database v1 đang có dữ liệu:** backup và phục hồi kiểm chứng trước; chỉ nâng cấp bằng V002 theo quy trình. Database v2 đầy đủ không cần chạy lại migration.

Không đặt mật khẩu thật trong README, command line hoặc Git. PIN workspace, mật khẩu tài khoản thi và mật khẩu MySQL là ba loại khác nhau. Tạo hồ sơ sinh viên trên GUI không đồng nghĩa đã cấp tài khoản thi; công cụ cấp tài khoản hiện có được giới hạn theo phạm vi DEMO, chưa phải quy trình cấp tài khoản thật đại trà.

## 5. Chạy Server và Client

Mở hai terminal tại thư mục gốc sau khi build.

**Ubuntu — Server:**

```bash
env -u QUIZZ_DB_URL -u QUIZZ_DB_USER -u QUIZZ_DB_PASSWORD \
  QUIZZ_CONFIG="$PWD/QuizzServer/config/database.properties" \
  java -Xmx512m -jar QuizzServer/dist/QuizzServer.jar
```

**Client:**

```bash
java -Xmx256m -jar QuizzClient/dist/QuizzClient.jar
```

**Windows PowerShell — Server:** sau khi điền file cấu hình riêng, kiểm tra không có biến `QUIZZ_DB_*` ngoài ý muốn ghi đè file:

```powershell
$env:QUIZZ_CONFIG = "$PWD\QuizzServer\config\database.properties"
java -Xmx512m -jar QuizzServer/dist/QuizzServer.jar
```

### Thao tác một ca thi

1. Server: đối chiếu nhãn database/schema, mở workspace bằng tên giám thị và PIN của môi trường mình.
2. Chuẩn bị nhóm, hồ sơ và tài khoản thi; chuẩn bị môn/câu hỏi/đề. Câu hỏi dùng cho ca v2 cần **4 lựa chọn, đúng 1 đáp án đúng**.
3. Chọn đề và nhóm, nhập thời lượng/cổng TCP còn trống, mở ca; ghi lại **HostExamID, IP Server và cổng**.
4. Client: nhập đúng StudentID, mật khẩu đã cấp, IP/cổng và HostExamID để xác thực vào phòng chờ.
5. Giám thị bấm **Bắt đầu tính giờ**. Client nhận đề, chọn đáp án và theo dõi trạng thái Server xác nhận lưu.
6. Nộp bài và chờ kết quả chính thức. Khi mất kết nối, đăng nhập lại cùng tài khoản/ca để khôi phục cùng lượt; thời gian không được đặt lại.
7. Server: xem bài nộp hoặc mở Thống kê theo môn, nhóm, ca và thời gian cần tra cứu.

### Hai máy qua LAN

Máy A chạy Server; máy B chạy Client và nhập **IP LAN của A**, không dùng `127.0.0.1`. Nếu A cũng mở Client, hai Client dùng **hai tài khoản khác nhau thuộc nhóm của cùng ca**. Đối chiếu cổng TCP và HostExamID trước khi đăng nhập. Chỉ cần cho phép cổng thi phù hợp qua firewall; Client không cần truy cập cổng MySQL.

Xem đầy đủ [hướng dẫn thử hai máy LAN](docs/thu-hai-may-lan.md). Hướng dẫn này không phải bằng chứng đã nghiệm thu trên hai máy vật lý.

## 6. DEMO tách biệt và kiểm thử

Để thử Server + Client trên một máy Ubuntu có sẵn `mysqld`, `mysql`, `mysqladmin`, Maven, JDK, Python 3 và `DISPLAY`:

```bash
python3 scripts/verify-stage2.py --demo --online --bounded-memory
```

Đọc [hướng dẫn kiểm thử](docs/testing.md) trước khi chạy. Lệnh tạo một instance/schema MySQL thử riêng `QuizzTest_*`, mở ứng dụng và chờ Enter/Ctrl+C để kết thúc; không dùng QuizzDB đang vận hành. Công cụ không tự cài MySQL. Dữ liệu DEMO của script gồm **3 nhóm, 30 sinh viên, 3 môn, 60 câu hỏi và 6 đề**, không phải bản sao dữ liệu thật. File cấu hình, PIN và tài khoản được tạo ở thư mục riêng ngoài Git; chỉ cấp cho người tham gia thử.

Chế độ `--demo` chuẩn bị dữ liệu và mở GUI, không thay cho một lần chạy toàn bộ test.

### Kết quả kiểm tra bản cập nhật 20/12/2026

| Module | Test thực thi đạt | Test bị bỏ qua do điều kiện môi trường |
|---|---:|---:|
| QuizzCommon | 4 | 0 |
| QuizzClient | 5 | 0 |
| QuizzServer | 19 | 20 |
| **Tổng** | **28** | **20** |

Build reactor và đóng gói hai JAR đã thành công. Test bị bỏ qua không được tính là đạt; lần build này không chạy test DB/GUI trên QuizzDB thật.

Bằng chứng giao diện Client ngày 15/12 nằm ở [ui-evidence](QuizzClient/ui-evidence/README.md): các bộ đề 10/24/64 câu và các trạng thái thi. Đây không phải thử tải 64 Client. Kiểm tra Server/Thống kê và giới hạn từng đợt được ghi trong [UI-STATISTICS.md](QuizzServer/UI-STATISTICS.md); ảnh quản trị có dữ liệu cục bộ được giữ ngoài bản source công khai. Chưa thực hiện lại nghiệm thu LAN hai máy hoặc Windows trong lần cập nhật này.

## 7. Giao thức và tính nhất quán bài thi

- **Framing:** 4 byte độ dài big-endian, tiếp theo là toàn bộ envelope JSON mã hóa UTF-8; tối đa 1 MiB. TCP truyền luồng byte nên ứng dụng tự quy định ranh giới thông điệp.
- **Envelope v2:** `protocolVersion`, `type`, `requestId`, `sessionToken`, `payload`.
- **8 loại yêu cầu:** `HELLO`, `AUTH`, `STATE`, `SAVE_ANSWER`, `SUBMIT`, `HEARTBEAT`, `WINDOW_EVENT`, `GOODBYE`. Phản hồi dùng `RESPONSE`; thông báo chủ động dùng `EVENT`.
- **Lưu đáp án:** Server kiểm tra ca, lượt, phiên, câu hỏi, revision và requestId; cập nhật đáp án/receipt trong transaction rồi mới trả ACK. Client chỉ thử gửi lại tối đa hai lần cho thao tác lưu khi gặp timeout phù hợp, giữ cùng UUID và payload.
- **Nộp bài:** Client gửi định danh lượt, không gửi điểm để Server tin dùng. Server chấm từ snapshot riêng và đáp án đã lưu; nộp lặp không tạo bài nộp thứ hai cho cùng lượt.
- **Khôi phục:** AUTH lại dùng cùng ca/tài khoản, giữ AttemptID, đáp án đã ACK, revision và deadline; tạo ConnectionID/token mới. Client hiện yêu cầu đăng nhập lại, chưa tự tạo lại socket sau mất mạng.
- **Hết giờ:** lượt ACTIVE được Server chốt khi đến hạn, kể cả đang offline. Lượt SUSPENDED giữ riêng và chưa chấm, không tự đổi điểm `NULL` thành 0.

Trạng thái ca, trạng thái lượt và trạng thái socket là ba khái niệm riêng. Giới hạn mặc định 64 reader trên mỗi listener là cấu hình tài nguyên, không phải cam kết đã kiểm chứng tải 64 máy. Xem [đặc tả giao thức v2](docs/protocol-v2.md) và code [FramedConnection](QuizzCommon/src/main/java/quizz/protocol/FramedConnection.java), [StartServer](QuizzServer/src/main/java/services/StartServer.java), [StartClient](QuizzClient/src/main/java/services/StartClient.java), [ExamEngine](QuizzServer/src/main/java/exam/ExamEngine.java).

## 8. Database và bản đồ học code

Schema V001 + V002 gồm **15 bảng, 99 cột và 19 khóa ngoại vật lý**. Quan hệ chính:

```text
Workspaces → SGroups → Students → StudentCredentials
          → Subjects → Questions / Exams
Exams + SGroups → HostExams → ExamSessions → ExamAttempts
ExamAttempts → AttemptRequests / ExamConnections
ExamAttempts → Submissions; ExamSessions / ExamAttempts → ExamAudit
QuizzSchemaVersion: marker phiên bản schema
```

Sơ đồ trên tóm tắt liên kết nghiệp vụ; danh sách FK chính xác xem SQL migration. Tham chiếu nằm trong JSON được kiểm tra tại ứng dụng, không tự trở thành FK của MySQL.

| Định danh | Ý nghĩa |
|---|---|
| `StudentID` / `UID` | Mã sinh viên để đăng nhập / khóa chính hồ sơ; StudentID không phải khóa duy nhất toàn hệ thống |
| `ExamID` / `HostExamID` | Đề mẫu / một ca mở từ đề cho một nhóm |
| `AttemptID` / `ConnectionID` | Lượt thi được khôi phục / một phiên kết nối |
| `Submissions.SubmissionsID` | Khóa bài nộp; được `ExamAttempts.SubmissionID` tham chiếu khi chốt |

Tài liệu học đi từ chức năng trên GUI đến đúng class/hàm và bảng liên quan:

- [HOC-CODE-DATABASE.md](docs/HOC-CODE-DATABASE.md): bản đồ chức năng, luồng BE, transaction và quan hệ database.
- [MO-CODE-KHI-VAN-DAP.md](docs/MO-CODE-KHI-VAN-DAP.md): thứ tự mở file và chỉ vào code khi trả lời.
- [ON-VAN-DAP-QUIZZ.md](docs/ON-VAN-DAP-QUIZZ.md): câu hỏi, lý thuyết TCP, đa luồng, giao thức và tình huống lỗi.
- [CHOT-GITHUB-VA-CHAY.md](docs/CHOT-GITHUB-VA-CHAY.md): phạm vi source công khai và cấu hình khi bàn giao.

## 9. Giới hạn hiện tại

- Kênh TCP thi chưa có TLS; bcrypt bảo vệ hash mật khẩu trong database, không mã hóa đường truyền.
- IP, heartbeat và sự kiện focus/fullscreen chỉ là thông tin quan sát, không kết luận gian lận hoặc định danh máy vật lý.
- Chưa có quy trình cấp/đổi mật khẩu tài khoản thật hoàn chỉnh trên Client, tự động reconnect hoặc triển khai Server dự phòng.
- Engine có hỗ trợ xáo trộn theo ca; luồng mở ca trên GUI hiện truyền `shuffle=false`.
- Thống kê không suy ra vắng mặt từ roster lịch sử chưa có, không chấm lại dữ liệu legacy bằng ngân hàng hiện tại. Xuất Excel bài nộp kế thừa còn giới hạn cột `StudentID` đang chứa UID; CSV Thống kê có cấu trúc riêng.
- Chưa nghiệm thu đầy đủ Windows/HiDPI, mọi thao tác CRUD/Excel và mọi tổ hợp bộ lọc. Các thử nghiệm loopback hoặc ảnh chụp GUI không thay thế nghiệm thu LAN hai máy.

## 10. Nguồn gốc và nội dung công khai

Dự án phát triển tiếp từ [ttasc/Quizz](https://github.com/ttasc/Quizz). Mã/tài nguyên kế thừa và các thư viện giữ quyền tương ứng; repository không tự gán giấy phép MIT cho phần kế thừa. Xem [NOTICE](NOTICE).

Bản công khai chứa source, FXML/CSS, POM, migration chỉ cấu trúc, test và tài liệu. Cấu hình thật, dump dữ liệu, PIN, mật khẩu/tokens, tài khoản cấp cho sinh viên, báo cáo Word/PDF cục bộ, thư mục runtime và JAR sinh ra khi build được giữ ngoài Git.
