# Database và migration Quizz v2

Các file SQL công khai chỉ chứa cấu trúc/marker phiên bản, không chứa hồ sơ sinh viên, PIN hoặc mật khẩu thật.

- `QuizzServer/src/main/resources/db/migration/V001__legacy_schema.sql`: 8 bảng ban đầu cho **database mới hoàn toàn trống**.
- `QuizzServer/src/main/resources/db/migration/V002__server_authoritative_exams.sql`: 7 bảng bổ sung cho v2, không DROP/reset hoặc chuyển đổi hàng dữ liệu cũ.
- `tools.Phase2Migration --check`: kiểm tra điều kiện schema v2 cần cho ứng dụng; `tools.V002SchemaCheck` kiểm tra metadata PK/FK/UNIQUE/cột đầy đủ hơn.

## Database mới

DBA tạo database riêng, tài khoản riêng và cấp quyền thích hợp. Tên trong ví dụ là cấu hình mẫu, không phải tài khoản đã được tạo sẵn. Không lưu mật khẩu vào script, URL JDBC, command line hoặc Git.

Sau khi xác nhận database `QuizzDB` mới và trống, từ thư mục gốc:

```bash
mysql --host=127.0.0.1 --port=3306 --user=quizz_app --password QuizzDB \
  < QuizzServer/src/main/resources/db/migration/V001__legacy_schema.sql
mysql --host=127.0.0.1 --port=3306 --user=quizz_app --password QuizzDB \
  < QuizzServer/src/main/resources/db/migration/V002__server_authoritative_exams.sql
```

`--password` không có giá trị yêu cầu nhập tại terminal. Nếu dùng database khác, thay tên và cấu hình Server tương ứng. V001 không có `CREATE DATABASE`, `USE`, `DROP` hoặc `INSERT`; không áp dụng lên database có sẵn bảng.

Sau build và tạo file cấu hình riêng theo README:

```bash
env -u QUIZZ_DB_URL -u QUIZZ_DB_USER -u QUIZZ_DB_PASSWORD \
  QUIZZ_CONFIG="$PWD/QuizzServer/config/database.properties" \
  java -cp QuizzServer/bin/QuizzServer.jar tools.Phase2Migration --check
```

## Nâng cấp database v1 có dữ liệu

1. Xác định endpoint/catalog và tài khoản hiệu lực; kiểm kê 8 bảng cũ, PK/FK, số hàng và quan hệ thực tế. Kiểm tra ca đang hoạt động, lên lịch bảo trì; không tự đóng ca để migration.
2. Tạo backup mới ngoài Git, thư mục quyền 700/file 600 và phục hồi kiểm chứng vào database `QuizzCopy_*` riêng. Tài khoản thử chỉ được ghi trên bản sao.
3. Chỉ trên bản sao, chọn file cấu hình copy và chạy:

   ```bash
   env -u QUIZZ_DB_URL -u QUIZZ_DB_USER -u QUIZZ_DB_PASSWORD \
     QUIZZ_CONFIG=/duong-dan-rieng/database-copy.properties \
     java -cp QuizzServer/bin/QuizzServer.jar tools.Phase2Migration --apply-test
   ```

   Runner chỉ nhận `QuizzTest_*`/`QuizzCopy_*`, từ chối QuizzDB. Khi đủ 7 bảng và marker Version=2, runner không chạy lại SQL; khi chỉ có một phần bảng, dừng để rà soát. Không bỏ guard.
4. Kiểm tra đầy đủ kiểu dữ liệu, PK/FK/UNIQUE và marker bằng `V002SchemaCheck`; đối chiếu dữ liệu 8 bảng trước/sau, chạy lại runner để kiểm tra nhận diện đã áp dụng. `--check` đơn lẻ không thay việc đối chiếu schema đầy đủ.
5. Kiểm chứng GUI/lưu đáp án/reconnect/deadline/nộp/kết quả trên bản sao, gồm lịch sử v1.
6. Chỉ sau khi người vận hành chấp thuận kế hoạch và backup phục hồi đã được xác minh, DBA mới áp dụng **V002 duy nhất** lên database thật trong thời gian bảo trì và kiểm tra lại. Không chạy V001 hoặc seed để nâng cấp.

MySQL DDL có implicit commit: lỗi giữa chừng có thể để lại schema một phần. Dừng ghi và kiểm tra; không DROP/repair tự động, không restore đè database đang dùng. Phương án phục hồi phải được duyệt, thường phục hồi backup sang catalog riêng và chuyển cấu hình sau khi đối chiếu.

`tools.DeployProductionV2` là tiện ích triển khai có endpoint/maintenance/evidence guard dành cho quy trình riêng; cần bằng chứng backup/restore, schema chuẩn và đối chiếu dữ liệu. Đây không phải lệnh cài đặt tự động cho mọi bản clone; không tạo file bằng chứng giả để vượt kiểm tra.

## Dữ liệu và tài khoản

Không có tài khoản thật trong Git. `StudentCredentials` không được tự backfill mật khẩu cho sinh viên cũ; không seed lại hoặc đổi tên nhóm/môn để khớp công cụ DEMO.

Các công cụ `DemoScopeTool`/`ProvisionDemoAccounts --scope ... --dry-run` kiểm tra allowlist workspace–GroupID–UID–StudentID và dấu hiệu hồ sơ giả trên bản sao/test trước khi cấp. Mode apply giữ hash đã có và chỉ ghi mật khẩu mới vào file riêng quyền 600 ngoài Git. Không sử dụng chúng để cấp hồ sơ thật hoặc reset mật khẩu nhằm lấy lại file bị mất. Xem code guard trước khi sử dụng.

## Bảng v2 và tương thích

| Bảng | Vai trò |
|---|---|
| QuizzSchemaVersion | Marker phiên bản 2 |
| StudentCredentials | UID và bcrypt hash tài khoản thi |
| ExamSessions | Ca, workspace, port, WAITING/RUNNING/FINISHED/CLOSED, startedAt/deadline, snapshot |
| ExamAttempts | Một lượt UID/ca, đáp án, revision, trạng thái, kết quả và liên kết SubmissionID |
| AttemptRequests | Khóa idempotency cho yêu cầu lưu đáp án |
| ExamConnections | Phiên kết nối, IP socket, thời điểm liên lạc/ngắt |
| ExamAudit | Sự kiện ca/lượt và cửa sổ, thời điểm Client khai báo và Server nhận riêng |

Các timestamp BIGINT dùng UTC epoch milliseconds. Chốt kết quả ghi `Submissions` và `ExamAttempts` trong cùng transaction. FK mới chặn xóa bài nộp v2 đang được lượt tham chiếu.

HostExams và Submissions v1 giữ làm lịch sử; không tự dựng thời gian v2, mở lại bài v1 hoặc chấm lại. Mở ca v2 mới từ đề hợp lệ. Mất socket không tự khóa/chốt bài; deadline và quy tắc đình chỉ/cho tiếp tục vẫn do Server quyết định.
