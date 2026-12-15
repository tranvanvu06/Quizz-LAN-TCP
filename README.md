# Quizz LAN TCP — phiên bản v2

Đề tài: **Xây dựng hệ thống thi trắc nghiệm qua mạng LAN dựa trên mô hình Client–Server sử dụng giao thức TCP**.

Ứng dụng desktop JavaFX gồm Server dành cho giám thị và Client dành cho sinh viên. Đây là bản phát triển tiếp từ [ttasc/Quizz](https://github.com/ttasc/Quizz), giữ lại mô hình quản lý dữ liệu và tài nguyên giao diện gốc. Xem [NOTICE](NOTICE) về nguồn gốc và quyền sử dụng; repository không tự gán giấy phép MIT cho mã nguồn kế thừa.

## Client giao diện mới — 15/12/2026

Thành viên 2 xem [hướng dẫn clone/build Client mới cho Ubuntu và Windows](docs/CHAY-CLIENT-MOI.md). Có giao diện thi hai cột, lưới câu đã trả lời/chưa trả lời, tiến độ và trạng thái lưu theo xác nhận Server.

```bash
git clone https://github.com/tranvanvu06/Quizz-LAN-TCP.git
cd Quizz-LAN-TCP
mvn -pl QuizzClient -am verify "-Dclient.jar.output=dist/QuizzClient.jar"
java -Xmx256m -jar QuizzClient/dist/QuizzClient.jar
```

Client không cần MySQL. Nhập IP LAN, cổng, mã ca và tài khoản được máy Server cấp; hai Client dùng hai tài khoản khác nhau trong cùng nhóm. [Hướng dẫn UI](QuizzClient/UI-CLIENT.md) · [Ảnh và kết quả kiểm thử](QuizzClient/ui-evidence/README.md).

## Công nghệ và cấu trúc

- Java 17, Maven, JavaFX 21; MySQL 8 và JDBC ở Server.
- TCP v2: khung độ dài 4 byte + JSON UTF-8, dùng chung qua `QuizzCommon`.
- bcrypt cho mật khẩu tài khoản thi; Jackson/Gson, Apache POI cho các chức năng dữ liệu hiện có.

```text
QuizzCommon/   Giao thức, framing, kiểm tra thông điệp và mã lỗi
QuizzServer/   JavaFX giám thị, DAO, MySQL, điều phối ca và chấm điểm
QuizzClient/   JavaFX sinh viên, TCP, khôi phục bài và nhật ký cửa sổ
scripts/       Chạy ứng dụng và kiểm chứng trên database thử riêng
docs/          Giao thức, hướng dẫn migration và kiểm thử
```

## Chức năng hiện có

- Quản lý workspace bằng PIN, nhóm/sinh viên, môn/ngân hàng câu hỏi, đề và lịch sử bài nộp theo ca.
- Tạo đề bằng danh sách câu đã chọn, lọc theo môn; lưu trữ nhóm/môn và chặn sử dụng lại đối tượng đã lưu trữ cho nghiệp vụ mới. Tên và lịch sử cũ vẫn truy xuất được.
- Tạo ca v2, mở cổng TCP, phòng chờ và bắt đầu giờ chung. Server hiển thị HostExamID, địa chỉ/cổng và trạng thái thực tế.
- Xác thực mã sinh viên + mật khẩu tài khoản thi, kiểm tra đúng nhóm; kiểm soát phiên đang hoạt động và khôi phục cùng lượt khi kết nối lại.
- Lưu từng đáp án có revision/ACK sau commit; retry và nộp lặp không tạo kết quả trùng. Deadline, snapshot và chấm điểm do Server quyết định.
- Giám thị xem IP lấy từ socket, trạng thái/heartbeat và sự kiện cửa sổ; đình chỉ/cho tiếp tục theo điều kiện hiện có. Đình chỉ quá hạn chưa chấm được hiển thị riêng.
- Lưu ca/lượt/đáp án/kết quả trong MySQL; Server có cơ chế phục hồi trạng thái sau khởi động lại. Bài nộp v1 vẫn được giữ làm lịch sử.

Client không cần cấu hình hoặc kết nối MySQL trong luồng thi. PIN workspace, mật khẩu MySQL và mật khẩu tài khoản thi là ba loại khác nhau. **Không có tài khoản hay mật khẩu thật/mặc định kèm repository.**

## Build

**Gửi cho thành viên 2:** làm theo [hướng dẫn clone, thử một máy và hai Client cùng ca qua LAN](docs/thu-hai-may-lan.md). Có lệnh Ubuntu/Windows cho Client và cách dùng DEMO riêng, không cần dữ liệu hay mật khẩu từ máy chủ để build.

Yêu cầu JDK 17, Maven và môi trường desktop hỗ trợ JavaFX. Trên Ubuntu cần thư viện GTK/đồ họa của JavaFX; kiểm thử database cần sẵn các công cụ MySQL, không được script tự cài.

```bash
git clone https://github.com/tranvanvu06/Quizz-LAN-TCP.git
cd Quizz-LAN-TCP
mvn verify
```

Reactor build theo thứ tự Common → Client → Server. Các test cần database/GUI chỉ chạy khi được bật đúng cấu hình riêng; build thành công không đồng nghĩa đã kiểm chứng GUI/LAN.

JAR được tạo tại `QuizzServer/bin/QuizzServer.jar` và `QuizzClient/bin/QuizzClient.jar`. Sản phẩm build không được lưu trong Git.

## Cấu hình và khởi tạo database riêng

1. Tự chuẩn bị MySQL 8, database và tài khoản chỉ có quyền cần thiết trên database đó. Mẫu dùng `QuizzDB` và `quizz_app`; bạn phải tự đặt mật khẩu, không dùng thông tin từ một máy khác.
2. Sao chép cấu hình mẫu và điền thông tin **tại máy của bạn**:

   ```bash
   cp QuizzServer/config/database.properties.example QuizzServer/config/database.properties
   chmod 600 QuizzServer/config/database.properties
   ```

3. Với database **mới và hoàn toàn trống**, áp dụng V001 rồi V002 theo [hướng dẫn migration](docs/migration-v2.md). Database đã có dữ liệu v1 phải backup/restore kiểm chứng trước, bỏ qua V001; không chạy lại SQL khởi tạo để nâng cấp. Database v2 đầy đủ chỉ cần kiểm tra, không migration lại.
4. Không commit cấu hình thật, dump, tài khoản thi hoặc nhật ký runtime. `.gitignore` không thay thế việc rà soát staged files và lịch sử Git.

Các khóa là `db.url`, `db.user`, `db.password`. Thứ tự ghi đè: system property `quizz.db.*` → biến `QUIZZ_DB_*` → file → giá trị mặc định. Chọn file bằng `-Dquizz.config=...` hoặc `QUIZZ_CONFIG`; khi chạy từ thư mục gốc phải chỉ rõ file Server như bên dưới. Không đặt mật khẩu vào command line.

## Chạy Server và Client

Từ thư mục gốc, dùng hai terminal:

```bash
# Server: dùng đúng file cấu hình riêng, loại bỏ biến JDBC ghi đè ngoài ý muốn.
env -u QUIZZ_DB_URL -u QUIZZ_DB_USER -u QUIZZ_DB_PASSWORD \
  QUIZZ_CONFIG="$PWD/QuizzServer/config/database.properties" \
  java -jar QuizzServer/bin/QuizzServer.jar
```

```bash
# Client không cần credential MySQL.
java -jar QuizzClient/bin/QuizzClient.jar
```

Có thể dùng `bash scripts/run-server.sh` và `bash scripts/run-client.sh`; các script chọn cấu hình Server cục bộ và bỏ biến Java/JDBC có thể ghi đè.

Luồng thao tác:

1. Trên Server, đối chiếu nhãn database/schema; chọn workspace, nhập tên giám thị và PIN do đơn vị sử dụng tự đặt.
2. Tạo nhóm/sinh viên, môn/câu hỏi. Tạo đề: chọn môn → chọn câu → **Thêm vào đề** → kiểm tra danh sách/số câu → lưu đề. Mỗi câu v2 cần 4 lựa chọn và đúng 1 đáp án đúng.
3. Tại chi tiết đề, chọn nhóm và thời lượng, mở ca/cổng TCP còn trống. Ghi nhận **HostExamID**, IP và cổng từ Server; chưa bấm bắt đầu giờ nếu sinh viên chưa sẵn sàng.
4. Trên Client, nhập StudentID và mật khẩu tài khoản thi đã cấp cho đúng sinh viên/nhóm, IP/cổng và HostExamID. Cùng máy dùng `127.0.0.1`; khác máy dùng IP LAN đúng interface, cấu hình firewall tại đơn vị nếu cần.
5. Sinh viên xác thực vào phòng chờ; giám thị bấm **Bắt đầu tính giờ**. Chọn đáp án và theo dõi xác nhận lưu; nộp bài và đợi Server xác nhận.
6. Trên Server xem danh sách ca/bài nộp của đúng HostExamID. Khi nối lại, dùng cùng ca/tài khoản để khôi phục đáp án đã ACK và deadline cũ.

GUI chưa có chức năng cấp tài khoản thật đại trà. Các công cụ cấp hiện có kiểm tra chặt phạm vi DEMO; không thay guard để cấp mật khẩu cho hồ sơ thật. Muốn thử đầy đủ bằng dữ liệu giả, dùng chế độ demo riêng bên dưới.

## Demo và kiểm thử tách biệt

Đọc [docs/testing.md](docs/testing.md) trước khi chạy. Nếu máy đã có `mysqld`, `mysql`, `mysqladmin`, Maven và DISPLAY:

```bash
# Demo tương tác trên một MySQL/schema mới riêng, không dùng QuizzDB đang có.
python3 scripts/verify-stage2.py --demo --online --bounded-memory
```

Script tạo dữ liệu giả liên kết, cấu hình và tài khoản riêng ngoài Git, chỉ báo đường dẫn các file riêng tư; mở hai ứng dụng đến khi bạn nhấn Enter/Ctrl+C. Không sử dụng credential từ database đang vận hành. Không chia sẻ file mật khẩu hoặc PIN tạo ra.

Xem [giao thức v2](docs/protocol-v2.md), [migration](docs/migration-v2.md) và [cách kiểm thử](docs/testing.md).

## Giới hạn

TCP hiện chưa có TLS. Chỉ dùng trong mạng được kiểm soát; bcrypt bảo vệ hash lưu trong database, không mã hóa đường truyền. IP, heartbeat và sự kiện mất focus không chứng minh danh tính máy vật lý hoặc hành vi gian lận; ứng dụng không điều khiển hệ điều hành hay giám sát màn hình từ xa. Chưa có quy trình quản lý tài khoản thật hoàn chỉnh hoặc duyệt/chặn Client Agent theo định danh cài đặt.

Các tiện ích triển khai/vệ sinh dữ liệu có guard riêng và cần được đọc trước khi sử dụng; không chạy chúng như bước khởi động mặc định. SQL/dữ liệu cá nhân, backup và báo cáo của môi trường triển khai cũ không nằm trong bản xuất bản này.

### Nghiệm thu báo cáo (DEMO tách biệt)

Giới hạn mặc định là 64 reader trên mỗi listener TCP, không phải tổng số luồng JVM. Có thể đặt `-Dquizz.socket.maxReaders=24` trước `-jar` để thử ngưỡng 24; chỉ chấp nhận số nguyên 1–64. Không cần sửa cấu hình JDBC thật.

Sau `mvn -DskipTests package`, chạy `python3 scripts/report/run-report-acceptance.py --output /duong/dan/rieng/thu-muc-moi`. Công cụ tạo MySQL/schema DEMO mới bên ngoài repository, thử 20/24 phiên TCP và Client thứ 25, nộp lặp, rồi chờ deadline thật 60 giây cho ACTIVE offline và SUSPENDED. Không đọc cấu hình QuizzDB; không trỏ phép thử vào dữ liệu thật. Chỉ chia sẻ thư mục `evidence/`, không chia sẻ cấu hình, credential hoặc data directory được tạo riêng. Thử trên một máy không chứng minh LAN hai máy.
