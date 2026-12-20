# Chốt bản GitHub và chạy Quizz Server/Client

Bản này bổ sung UI Server/Thống kê và test liên quan. Client hai cột đã có từ bản `e9c51e9`. Không thay giao thức/engine chỉ để khớp tài liệu. Dữ liệu QuizzDB trên máy tác giả không nằm trong Git.

## Build và chạy

Chạy trong thư mục clone có ba module; dùng JDK 17, Maven và desktop:

```bash
mvn verify "-Dserver.jar.output=dist/QuizzServer.jar" "-Dclient.jar.output=dist/QuizzClient.jar"
```

Client (terminal riêng):

```bash
java -Xmx256m -jar QuizzClient/dist/QuizzClient.jar
```

Server trên máy đã có MySQL/schema V002 và tệp cấu hình riêng:

```bash
QUIZZ_CONFIG=/duong-dan-rieng/server.properties java -Xmx512m -jar QuizzServer/dist/QuizzServer.jar
```

PowerShell dùng `$env:QUIZZ_CONFIG='C:\duong-dan-rieng\server.properties'` trước lệnh `java`. Tệp mẫu ở `QuizzServer/config/database.properties.example`; phải tự điền thông tin của môi trường mình, không commit bản thật. Không dùng seed/migration lên DB đang vận hành để thử giao diện.

Nếu chỉ TV2 chạy Client để vào ca máy bạn: TV2 không cần MySQL; nhập IP LAN máy Server/cổng/mã ca và tài khoản đúng nhóm. Hai Client dùng hai tài khoản khác nhau. Clone không sao chép dữ liệu hoặc mật khẩu. Để TV2 tự thử Server + Client bằng DEMO tách biệt, xem [thu-hai-may-lan.md](thu-hai-may-lan.md).

## Những gì nên lên Git

Source ba module; FXML/CSS/tài nguyên; POM; migration V001/V002 chỉ cấu trúc; test/DEMO giả; NOTICE; hướng dẫn build/chạy/giao thức và học code. Báo cáo Word/PDF là tài liệu nộp riêng, không bắt buộc commit vào source.

Không đưa lên: cấu hình database thật, PIN/token/tệp mật khẩu, dump dữ liệu thật, `QuizzServerInitTableMySQL.sql` cũ, Client `utils/Constant.java`/`utils/SQLUtils.java` cũ, `.local/`, `.publish/`, IDE, target/bin/dist/JAR và backup. Các file Java kế thừa cũ đã bị loại khỏi bản public, không thêm lại chỉ vì còn xuất hiện trong IDE.

## Kiểm chứng và giới hạn

`mvn verify` mặc định chạy unit test; các test MySQL/GUI có điều kiện bị skip khi chưa bật môi trường riêng. Không bật test DB vào QuizzDB thật. Build/test đạt không đồng nghĩa đã nghiệm thu LAN hai máy, Windows hoặc mọi tổ hợp lọc Thống kê. Mật khẩu băm bcrypt không tự mã hóa TCP; chưa có TLS trên kênh thi.

Các điểm cần đọc trước vấn đáp: [HOC-CODE-DATABASE.md](HOC-CODE-DATABASE.md), [MO-CODE-KHI-VAN-DAP.md](MO-CODE-KHI-VAN-DAP.md).
