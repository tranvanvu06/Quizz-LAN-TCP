# TV2 clone và thử Quizz v2 trên hai máy

**Client mới:** nếu TV2 chỉ cần Client giao diện hai cột, dùng [clone/build Client mới](CHAY-CLIENT-MOI.md); không cần MySQL hoặc build Server. Các lệnh build toàn project bên dưới vẫn tạo Client mới tại `bin`.

Hai lượt độc lập: (A) TV2 chạy Server + Client trên máy của mình với dữ liệu giả mới; (B) máy A chạy một Server và một Client, máy B chỉ chạy Client thứ hai, cùng vào một ca trên A. Hai Client dùng **hai tài khoản khác nhau thuộc cùng nhóm**.

## 1. Clone và build trên mỗi máy

Yêu cầu: Git, JDK 17 (có `java` và `javac`), Maven; desktop có thư viện đồ họa JavaFX. Máy chạy DEMO tự động cần Python 3, MySQL 8 với `mysqld`, `mysql`, `mysqladmin` trong PATH. Script DEMO hiện dùng Unix socket và được thiết kế cho Ubuntu/Linux; không chạy bằng quyền root, không tự cài công cụ.

```bash
git clone https://github.com/tranvanvu06/Quizz-LAN-TCP.git
cd Quizz-LAN-TCP
git log -1 --oneline
java -version
mvn -version
mvn verify
```

Nếu đã clone, lưu/commit thay đổi riêng trước, rồi `git pull --ff-only origin main`; nếu báo phân kỳ thì dừng để tích hợp, không reset. Build từ thư mục chứa cả ba module. Không sao chép `target/` hay JAR build từ hệ điều hành khác: JavaFX đóng gói thư viện native theo máy build.

Hai JAR sau build:

- `QuizzServer/bin/QuizzServer.jar`
- `QuizzClient/bin/QuizzClient.jar`

`mvn verify` mặc định chạy test không cần database; các test MySQL/GUI được bỏ qua nếu chưa bật môi trường riêng. Không đặt biến test trỏ vào database đang dùng. Build đạt chưa phải GUI/LAN đạt.

## 2. Lượt A — TV2 thử một máy bằng DEMO riêng (Ubuntu)

Không cần file cấu hình hoặc dump từ máy A. Kiểm tra công cụ và tài nguyên trước:

```bash
command -v java javac mvn python3 mysqld mysql mysqladmin
free -h
df -h .
mkdir -p "$HOME/QuizzDemoRuns"
chmod 700 "$HOME/QuizzDemoRuns"
python3 scripts/verify-stage2.py --demo --online --bounded-memory \
  --directory "$HOME/QuizzDemoRuns"
```

Script build tuần tự rồi tạo instance MySQL mới chỉ nghe loopback, schema `QuizzTest_*`, dữ liệu 3 nhóm/30 sinh viên, 3 môn/60 câu/6 đề và tài khoản giả; mở Server + Client bình thường. Không kết nối QuizzDB đang có. Không chạy đồng thời nhiều lượt script/Maven. Chế độ `--demo` build với `-DskipTests`, không phải suite nghiệm thu tự động.

Terminal báo đường dẫn thư mục riêng của lượt chạy. Mở **tại máy**, không chia sẻ lên GitHub:

- `workspace-access.txt`: workspace DHSG và PIN của **lượt DEMO đó**.
- `demo-accounts.csv`: các cột StudentID, GroupName, Password.
- `server.properties`: cấu hình MySQL của instance mới; không cần sửa cấu hình thật.
- `reactor-build.log`, `demo-prepare.log`, `QuizzServer-demo.log`, `QuizzClient-demo.log`: xem riêng nếu có lỗi.

Giữ terminal này mở; **không nhấn Enter/Ctrl+C** trong lúc thi. Thao tác đó dừng cả hai ứng dụng và MySQL DEMO; dữ liệu được giữ trên đĩa nhưng không tự chạy lại bằng script. Mỗi lần gọi script tạo một môi trường mới, không phục hồi lượt cũ. Không mở thêm Server bằng `run-server.sh` trong lượt này vì script đó chọn cấu hình cục bộ khác.

Thao tác:

1. Server: kiểm tra nhãn database là `QuizzTest_*`, Schema V002; chọn DHSG, nhập PIN từ file riêng và tên giám thị.
2. **Đề thi → Bỏ bộ lọc → DEMO - Lập trình mạng - Đề 01 → Chi tiết → Mở ca cho đề này**.
3. Chọn **DEMO - Nhóm 01**, thời lượng 10 phút, cổng TCP còn trống (ví dụ `2001`) → **Mở ca thi — bắt đầu lắng nghe**. Ghi HostExamID thực tế; ca phải WAITING.
4. Client: StudentID `DEMO000001`, mật khẩu cùng dòng trong CSV; IP `127.0.0.1`, cổng đã mở, HostExamID vừa ghi → xác nhận thông báo → **Đăng nhập / Tiếp tục bài**.
5. Khi vào phòng chờ, Server **Bắt đầu tính giờ**. Chọn đáp án, chờ **Đã lưu trên Server**, nộp và chờ kết quả.
6. Server: **Chi tiết đề → Xem bài nộp theo ca → đúng Ca #ID → Chi tiết bài nộp**. Đối chiếu sinh viên và điểm.

## 3. Lượt B — hai Client cùng một Server trên LAN

Máy A là máy chủ; B là máy TV2. Có thể dùng một môi trường DEMO mới theo mục 2 trên A để thử an toàn. Nếu A chủ động dùng QuizzDB hiện có thì dùng cấu hình và tài khoản đã cấp **của A**, không migration/seed/cấp lại; nhóm và ID có thể khác DEMO mới. Với QuizzDB: `bash scripts/run-server.sh` và terminal khác `bash scripts/run-client.sh`. Đối chiếu nhãn QuizzDB/V002 trên Server trước khi mở ca.

Trình tự:

1. Cả hai máy cùng mạng LAN, cùng phiên bản commit. B dừng lượt DEMO độc lập của mình sau khi hoàn tất mục 2; trong lượt B chỉ cần mở Client.
2. Trên A, chọn đề và nhóm có **cả hai sinh viên thử**, tạo **một ca mới** đủ thời gian, cổng TCP còn trống, giữ WAITING. Không dùng ca CLOSED/hết hạn hoặc ID trong ảnh báo cáo cũ.
3. Ghi IP LAN trên màn hình Server, TCP port, HostExamID và nhóm. Đối chiếu interface Wi-Fi/Ethernet đang cùng mạng; tránh VPN/Docker. Không dùng `127.0.0.1` trên B để kết nối A.
4. Client A dùng tài khoản thứ nhất, IP `127.0.0.1`; Client B dùng tài khoản thứ hai, **IP LAN của A**. Hai Client nhập cùng cổng và HostExamID. Chuyển riêng đúng một credential thử cho TV2; không gửi toàn bộ file tài khoản, PIN, cấu hình MySQL hoặc dump.
5. Với DEMO mới nhóm 01 có thể dùng `DEMO000001` trên A, `DEMO000002` trên B; mật khẩu lấy theo từng dòng CSV của A. Với QuizzDB hiện có phải chọn hai mã thực tế trong cùng nhóm được mở ca. Không dùng cùng một tài khoản trên hai Client vì cơ chế phiên sẽ từ chối phiên trùng.
6. Server phải hiện **hai dòng sinh viên**, Client đều ở phòng chờ. Sau đó mới **Bắt đầu tính giờ**.
7. Mỗi Client chọn đáp án khác nhau, chờ ACK. Trên B đóng/mở Client và đăng nhập lại cùng ca/tài khoản: phải khôi phục cùng lượt, đáp án đã ACK và deadline cũ. Thời gian không dừng khi offline.
8. Hai Client nộp. Server lọc đúng ca, kiểm tra hai bài thuộc hai sinh viên và chi tiết đáp án/điểm. Khi xong mới đóng ca/chốt bài và ngừng cổng.

### Chỉ mở Client trên B

Ubuntu, từ thư mục repo đã build:

```bash
bash scripts/run-client.sh
```

Windows PowerShell, sau khi cài sẵn Git/JDK 17/Maven và build **trên Windows**:

```powershell
git clone https://github.com/tranvanvu06/Quizz-LAN-TCP.git
cd Quizz-LAN-TCP
mvn verify
java -Xmx256m -jar QuizzClient/bin/QuizzClient.jar
```

Client B không cần MySQL, cấu hình database hay PIN workspace. Nếu TV2 dùng Windows và muốn chạy cả Server độc lập, xem [migration](migration-v2.md) để chuẩn bị MySQL/schema riêng và cấu hình mẫu; việc tạo dữ liệu/tài khoản DEMO tự động bằng Unix socket ở mục 2 chưa hỗ trợ/kiểm chứng Windows. Không lấy QuizzDB/dump thật của A để thay bước chuẩn bị đó.

## 4. Kết nối và xử lý lỗi

Trên A, sau khi mở ca, kiểm tra cổng ví dụ 2001:

```bash
ss -ltn 'sport = :2001'
```

Trên B Windows: `Test-NetConnection <IP-LAN-A> -Port 2001`. Trên B Ubuntu, nếu có `nc`: `nc -vz <IP-LAN-A> 2001`. Chỉ kiểm tra sau khi listener mở; ping được không chứng minh TCP vào được. MySQL ở cổng khác và **không cần mở cổng 3306 cho B**. Nếu firewall chặn, người quản trị chỉ cho phép đúng TCP port/subnet LAN cần thử; không tắt toàn bộ firewall. Wi-Fi khách/AP isolation có thể chặn hai máy truy cập nhau.

| Hiện tượng | Kiểm tra |
|---|---|
| Timeout/refused | A đã mở ca/listener chưa, đúng IP LAN/cổng không, firewall, VPN và Wi-Fi isolation. |
| Sai ca hoặc không khôi phục | Dùng HostExamID của ca hiện tại trên A, không dùng ExamID hay ID ở lượt thử cũ. |
| Sai mã/mật khẩu/nhóm | Dùng StudentID và mật khẩu cùng bản ghi do A cấp, thuộc đúng nhóm ca; không dùng UID/PIN/MySQL password. |
| Phiên đang hoạt động | Hai Client đang dùng cùng tài khoản; chọn hai sinh viên khác nhau. |
| Không thấy dữ liệu | Kiểm tra nhãn database, workspace và bỏ bộ lọc; clone code không sao chép dữ liệu của máy A. |
| JavaFX/GTK/DISPLAY lỗi | Chạy trong phiên desktop với JDK/phụ thuộc native phù hợp. Ghi lỗi đã che bí mật; không coi build đạt là GUI đạt. |

## 5. Ghi bằng chứng để kết luận

Ghi ngày giờ, hệ điều hành, commit mỗi máy, IP A/B, TCP port, HostExamID, hai StudentID DEMO, hai AttemptID; kết quả từng bước: phòng chờ → bắt đầu chung → ACK → khôi phục → nộp → hai bài đúng ca. Chụp bảng Server có hai sinh viên/IP và hai Client; che mật khẩu/PIN/token, không chụp file tài khoản. IP/heartbeat/sự kiện cửa sổ chỉ là dữ liệu quan sát, không chứng minh máy vật lý hoặc gian lận.

Trạng thái chuẩn bị tài liệu: **chưa có bằng chứng mới của lượt LAN hai máy**. Chỉ đánh dấu đạt sau khi A và B thực sự hoàn thành. TCP v2 chưa có TLS; dùng mạng thử được kiểm soát và dữ liệu giả.
