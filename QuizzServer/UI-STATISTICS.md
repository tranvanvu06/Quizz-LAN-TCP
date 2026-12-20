# Quizz Server — nâng cấp giao diện và Thống kê

Ngày thực hiện: 15/12/2026, Asia/Ho_Chi_Minh.
Nguồn: workspace local; branch `feature/lan-exam-development`, HEAD `331dafc7232c14f44c9d107683a1af69e4732a4e`. Working tree đã có nhiều thay đổi từ trước. Không pull/reset/commit/push; không chỉnh Client, Common, protocol, model hay engine thi.

## Thiết kế lại riêng Thống kê — 15/12/2026

Bản hiện tại chỉ thay `StatisticsPane.java`, thêm `css/statistics.css` với selector riêng và công cụ kiểm tra `StatisticsRedesignReadback`. DAO/service/CSV, sidebar, các FXML/CSS quản trị khác, Client, protocol và engine giữ nguyên so với đầu nhiệm vụ thiết kế lại.

- Tiêu đề **Thống kê kết quả thi**, tên workspace, cập nhật theo `HH:mm · dd/MM/yyyy`.
- Mặc định chỉ hiện Thời gian, Môn học, Nhóm và Áp dụng. Thời gian có tất cả/7 ngày/30 ngày/khoảng tùy chọn; hai ô ngày chỉ hiện cho khoảng tùy chọn. Ngày lọc vẫn là thời điểm nộp/chốt, đến hết ngày cuối theo giờ Việt Nam.
- **Lọc nâng cao** chứa đề/ca/sinh viên/trạng thái/điểm/ngưỡng/lưu trữ/Đặt lại. Nút có số điều kiện nâng cao đã áp dụng; chip ngắn cho từng điều kiện và nút × bỏ điều kiện. Khi bỏ chip, khôi phục bộ lọc đã áp dụng trước khi bỏ, không vô tình áp dụng các thay đổi nháp khác.
- Dòng phạm vi chỉ ghi thời gian/môn/nhóm; thay đổi nháp có thông báo chưa áp dụng. Chuyển tab giữ nguyên phạm vi, điều kiện ẩn vẫn có chip.
- Năm tab: **Tổng quan, Theo ca thi, Theo sinh viên, Theo môn học, Theo câu hỏi**. Theo sinh viên có Sinh viên/Nhóm; Theo môn học có Môn học/Đề thi. Mỗi chế độ chỉ có một bảng chính co giãn theo tab, không cuộn ngoài nhiều bảng.
- Tổng quan có bốn thẻ: Bài đã nộp, Sinh viên tham gia, Điểm trung bình, Tỷ lệ đạt. Các dòng phụ/tooltip phân biệt mẫu số; sinh viên tham gia có thể gồm lượt chưa nộp. Không thay công thức hoặc mặc định lịch sử/lưu trữ.
- Chỉ hai biểu đồ mặc định: phân bố điểm và bài nộp theo thời gian. Khi rộng đặt khoảng 60/40; khi hẹp xếp dọc. Trục số bài dùng bước nguyên; phân bố giữ bảy khoảng và khoảng trống, có tooltip số bài/tỷ lệ. Biểu đồ thời gian ghi rõ số bài có/thiếu thời điểm, không bỏ âm thầm bài cũ khỏi tổng quan.
- Chỉ số phụ và quy mô workspace chuyển vào vùng thu gọn. Biểu đồ so sánh trung bình theo nhóm/môn được mở trong chi tiết, không xếp dài dưới Tổng quan.
- Bảng mặc định sáu cột dữ liệu và nút Chi tiết, tooltip cho tên dài. Tìm kiếm ghi rõ áp dụng toàn bảng trước phân trang; chọn 20/50/100 dòng, sắp xếp toàn tập, footer hiển thị khoảng dòng/tổng số. Tìm trong bảng không thay phạm vi CSV toàn báo cáo.
- Nút Chi tiết/nhấp đúp mở dialog, giữ nguyên trang/sắp xếp bên dưới. Chi tiết ca/sinh viên/nhóm/môn/đề có lịch sử phù hợp bộ lọc; mở bài nộp vẫn dùng renderer cũ. Audit, định danh và giới hạn lịch sử nằm trong phần mở rộng. Chọn một ca ở bộ lọc để có đầy đủ audit thay vì chỉ các lần reconnect.
- Theo câu hỏi có bộ chọn Môn/Đề/Ca tại tab, liên kết hai chiều với cùng bộ lọc, không tạo ca thứ hai độc lập. Chưa chọn ca là trạng thái rỗng gọn; thiếu dữ liệu có Xem lý do. Chi tiết câu giữ nội dung, phương án, đáp án đúng của bản đề lưu cùng ca, phân bố và mẫu số. Kết quả chưa xác định vẫn tách riêng.
- Điểm hiển thị `10,00`, không ký pháp khoa học; trạng thái dịch sang tiếng Việt; thông tin kỹ thuật không nằm ở giao diện mặc định. CSV giữ đầy đủ cột gốc và thêm tên nhóm/số ca hiện trên bảng khi phù hợp; không xuất chỉ trang/tìm kiếm cục bộ.
- Tác vụ nền vẫn kiểm generation/quyền, bỏ tác vụ cũ chưa chạy; rời màn hình dọn executor và binding của bộ chọn ca trong tab. Khi tải lỗi giữ thời điểm kết quả cũ và thông báo thử lại.

### Kiểm chứng lần thiết kế lại

Build/package thành công. Common 4 test đạt; Server 19 test đạt (gồm 7 test thống kê), 20 integration test mặc định skip. Không chạy lại hồi quy thi 10 test của đợt trước vì lần này không đổi engine/protocol/DAO tính điểm hoặc màn hình thi.

`StatisticsRedesignReadback` dùng SELECT trên QuizzDB, không khởi tạo ExamRuntime. Đã kiểm bốn thẻ, năm tab, bảng bảy cột, phân trang 20/50, tìm trong bảng, sắp xếp, chuyển Sinh viên/Nhóm và Môn/Đề, mở/đóng chi tiết, câu hỏi rỗng/có dữ liệu, badge/chip ca ẩn và điểm `1E+1` hiển thị `10,00`. So sánh toàn bộ kết quả service khi tải mặc định rồi thao tác/đặt lại: không đổi; COUNT/AVG/MIN/MAX SQL vẫn khớp. Hash tất cả hàng/schema trước/sau không đổi. Hash các source được bảo toàn (DAO/service/CSV, các màn quản lý, Client/Common) khớp đầu nhiệm vụ.

Ảnh JavaFX thật đã mở xem sau chạy:

- `ui-evidence/redesign-overview-1366.png`, `redesign-overview-1920.png`.
- `ui-evidence/redesign-students.png`, `redesign-detail-session.png`.
- `ui-evidence/redesign-questions-empty.png`, `redesign-questions-data.png`.

Kích thước ghi trong tên là kích thước cửa sổ yêu cầu; compositor có thể giảm vùng nội dung. Không có cảnh báo CSS mới; cảnh báo classpath JavaFX unnamed module vẫn là cấu hình có sẵn. Chưa fault-inject lỗi DB/tác vụ đua workspace, chưa thử CSV file picker bằng thao tác hệ điều hành, chưa nghiệm thu Windows/HiDPI. CSV escaping/đủ dòng vẫn được các test formatter hiện có kiểm tra. Đã xem trực tiếp các ảnh ở hai kích thước và sửa bố cục/biểu đồ/định dạng phát hiện được.

JAR mới ở `dist/QuizzServer.jar`; không tự dừng tiến trình hay đổi cấu hình. Lệnh chạy bên dưới vẫn áp dụng. Các mục tiếp theo ghi nguồn dữ liệu/công thức và lịch sử đợt nâng cấp Server ban đầu; bố cục hiện tại được mô tả tại mục này.

## Chạy bản mới

JAR bàn giao riêng: `QuizzServer/dist/QuizzServer.jar`. Không ghi đè `QuizzServer/bin/QuizzServer.jar` và không tự dừng tiến trình Server đang dùng.

Khi đã bảo đảm không có ca đang phục vụ, đóng Server cũ bình thường rồi chạy từ thư mục project:

```bash
QUIZZ_CONFIG=/home/tranvanvu/Projects/Quizz/QuizzServer/config/database.properties \
java -Xmx512m -jar /home/tranvanvu/Projects/Quizz/QuizzServer/dist/QuizzServer.jar
```

Mở khóa workspace bằng thông tin hiện có; chọn **Thống kê** ở sidebar. Không cần seed/migration/reset. Không mở đồng thời hai runtime quản lý cùng QuizzDB.

Build riêng Server và Common (không build Client):

```bash
mvn -pl QuizzServer -am package \
  -Dserver.jar.output=/home/tranvanvu/Projects/Quizz/QuizzServer/dist/QuizzServer.jar
```

POM Server thêm tùy chọn đường xuất để không đè JAR đang chạy; mặc định build không chỉ định vẫn giữ vị trí bin cũ.

## Các màn hình và tài nguyên

- Khung quản trị: sidebar navy, SVG cùng kiểu nét, trạng thái đang chọn có vạch và nền; thông tin hệ thống thu gọn; workspace và khóa tách riêng.
- Chọn workspace: dùng bộ màu, font và controls chung.
- Nhóm/sinh viên và môn/câu hỏi: card trắng, badge hoạt động/lưu trữ, nút Chi tiết chính, số thành viên/câu từ AdminData; lưới FlowPane tự xuống hàng. Thanh tìm tên/mã và tổng phạm vi danh sách đang hoạt động. Không thêm bộ lọc/khôi phục lưu trữ mới cho các danh mục cũ.
- Chi tiết nhóm/sinh viên, môn, câu hỏi: bảng/ô nhập/nút theo theme; sửa vị trí breadcrumb; dialog câu hỏi vẫn giữ model, checkbox và handler lưu, bốn phương án/cuộn/footer.
- Đề, tạo/sửa đề, bài nộp: giữ các FXML/controller và thao tác cũ, áp dụng theme bảng/nút/dialog. Không thay validation, snapshot, ca hoặc điểm.
- Theo dõi ca: các controls do ExamSessionPane tạo dùng theme chung; không thay engine/runtime/deadline.
- Alert/dialog JavaFX: AdminTheme gắn stylesheet vào cửa sổ; với xác nhận YES/CANCEL, Enter mặc định hủy, không vô tình xác nhận thao tác nguy hiểm.
- Thống kê: bố cục tinh gọn, bốn chỉ số, hai biểu đồ, năm tab và chi tiết theo yêu cầu; phân trang 20/50/100 dòng như mục thiết kế lại phía trên.

File chính:

- `src/main/resources/css/style.css` — theme dùng chung và sửa declaration CSS cũ thiếu tiền tố JavaFX.
- `src/main/resources/ui/screencontainer.fxml`, `controllers/Screencontainer_controller.java` — khung, điều hướng, vòng đời thống kê.
- FXML `student-management`, `subject-management`, `exam-management`, `group-detail+search-result`, `subject-detail+search-result`, `workspace-management` — giữ ID/event, sửa phần trình bày.
- `components/{Group_card,Subject_card,Exam_card,CatalogToolbar}.java` — card và tìm kiếm danh mục; số liệu đọc cache có nguồn DB.
- `utils/AdminTheme.java`, `app/Main.java` — theme các cửa sổ và kích thước tối thiểu 1100×650.
- `statistics/{StatisticsDAO,StatisticsService,StatisticsPane,StatisticsCsv}.java` — đọc, phân tích, giao diện, CSV.
- `controllers/Exam_controller.showStatisticsSubmission` — mở renderer bài nộp hiện có, kiểm workspace/capability trước khi hiển thị. Nhấp đúp dòng có SubmissionID trong bảng lượt.

## Nguồn và công thức

StatisticsDAO kiểm WorkspaceAuthority trước/sau tải. Mọi truy vấn đều có điều kiện workspace tại SQL hoặc JOIN với workspace; không lọc quyền chỉ trên UI. Dùng SELECT/prepared statement, read-only transaction ngắn REPEATABLE_READ, không FOR UPDATE. Commit giao dịch đọc không ghi dữ liệu nghiệp vụ. Connection/Statement/ResultSet đều được đóng.

Các truy vấn danh mục lấy nhóm, sinh viên, môn, ID câu/đề; không tải đáp án ngân hàng để thống kê. Ca lấy HostExams/ExamSessions và cấu hình hiện có. Chỉ tải JSON snapshot cho một ca được chọn. Audit mặc định chỉ tải RECONNECT, chọn ca mới tải đầy đủ audit ca đó. Không polling thống kê; chỉ tải khi mở/Áp dụng/Tải lại.

Điểm v2 lấy `ExamAttempts.Score`, khóa lượt `AttemptID`; submission liên kết qua `SubmissionID`. Bài nộp legacy chưa liên kết lượt được đọc từ `Submissions`, chống trùng bằng NOT EXISTS theo SubmissionID. **Bài nộp cũ không có khóa lượt được đếm riêng, không suy diễn thành lượt v2.** Người là UID duy nhất, không theo IP. Không JOIN một-nhiều audit/answers vào mẫu điểm.

- V2 dùng thang 10 theo engine; legacy chỉ nhập mẫu điểm /10 khi HostExams.MaxScore=10. Không tự chuẩn hóa thang khác.
- Điểm 0 hợp lệ, null không thành 0. Ngoài [0,10]/không xác định thang được báo riêng, không ép về biên.
- Trung bình/trung vị/min/max trên mẫu điểm hợp lệ, không làm tròn trước tổng hợp. Trung vị chẵn là trung bình hai số giữa. Chỉ làm tròn khi hiển thị.
- Không có ngưỡng đạt chính thức trong schema: “Ngưỡng phân tích” mặc định 5/10, không ghi lại DB. Tỷ lệ đạt = số điểm ≥ ngưỡng / mẫu điểm hợp lệ; mẫu 0 hiển thị “—”.
- Khoảng điểm: [0,2), [2,4), [4,5), [5,6.5), [6.5,8), [8,9), [9,10].
- Quy mô workspace độc lập bộ lọc hoạt động, có số đang hoạt động/lưu trữ. Khi thu hẹp bộ lọc, bảng tổng hợp nhóm/sinh viên/môn/đề chỉ còn những mục có bản ghi phù hợp; danh mục hiện tại vẫn được ghi rõ khác lịch sử.
- Bộ lọc ngày là **FinalizedAt/thời điểm chốt**, UTC+7, đến hết ngày cuối; không phải ngày mở ca. Legacy không có timestamp nộp bị loại khi áp bộ lọc ngày, không đoán từ TimeTaken.
- StartedAt/DeadlineAt/JoinedAt/FinalizedAt v2 là epoch ms, hiển thị Asia/Ho_Chi_Minh. `HostExams.StartDateTime` là DATETIME không chứa múi giờ lịch sử: hiển thị gốc với cảnh báo, không giả chuyển UTC+7.
- Khoảng từ max(JoinedAt, StartedAt) đến FinalizedAt chỉ là khoảng thời gian, không phải thời gian thao tác hay thời gian online.
- Nhóm lúc thi lấy GroupID của HostExams; tên nhóm hiển thị là tên hiện tại. Nhóm hiện tại của sinh viên được ghi riêng; không có lịch sử tên/roster thành viên lúc mở ca. Không tính vắng/tỷ lệ tham gia.
- Không suy TCP online từ ca trong DB, LastSeen hoặc IP. Không xếp hạng khác đề, không kết luận tiến bộ từ điểm các đề khác nhau.

## Phân tích câu hỏi

Chọn một ca và Áp dụng. Dùng chính JSON ExamSessions.Snapshot, không lấy đáp án ngân hàng hiện tại. Mẫu là SUBMITTED/EXPIRED có SubmissionID trong ca, chịu các bộ lọc đã áp dụng.

Cùng ca v2 dùng chung snapshot: mỗi lượt trong mẫu được giao mỗi câu. Phân loại không chồng: đúng, sai, bỏ trống, chưa xác định (ID/JSON không hợp lệ hoặc thiếu khóa). Mẫu số tỷ lệ đúng là toàn bộ lượt được giao trong mẫu; bảng ghi n và tử/mẫu. Phân bố lựa chọn ghi ID, nội dung, số chọn/n và phần trăm. Không coi “không được giao” là bỏ trống; lượt ca khác không vào mẫu.

Engine hiện tại chỉ cho ca v2 có bốn lựa chọn/một đáp án đúng. Không áp dụng quy tắc chấm một đáp án cho lịch sử nhiều đáp án: legacy hoặc thiếu snapshot v2 hiện báo chưa đủ dữ liệu; chưa hiện thực phân tích legacy nhiều đáp án. Không thay điểm hoặc chấm điểm một phần.

Tổng hợp môn/đề có thể bao gồm nhiều snapshot, được ghi chú ngay tab; để phân tích cùng phiên bản phải chọn một ca. Không gộp câu giữa các ca trong bảng phân tích câu hỏi.

## Bộ lọc, tác vụ nền và CSV

Bộ lọc đang chỉnh khác bộ lọc đã áp dụng; kết quả cũ không giả là kết quả bộ lọc mới. Môn đổi thì cập nhật tập đề/ca hợp lệ, đề đổi cập nhật ca. Dùng cờ khi nạp combobox để tránh listener xóa lựa chọn trong lúc phục hồi bộ lọc.

DAO chạy trên executor của màn hình, render về JavaFX. Mỗi lần tải có generation; kết quả cũ không ghi đè tải mới, callback kiểm quyền lại. Rời màn hình đóng executor và bỏ kết quả muộn. Nếu tải lỗi giữ dữ liệu cũ có thời điểm tải thành công, nút Tải lại vẫn dùng được.

CSV chọn loại báo cáo và nơi lưu, UTF-8 BOM, quote/escape dấu phẩy/nháy/xuống dòng, chống formula injection. Xuất toàn bộ dòng của bộ lọc đã áp dụng, không chỉ trang 100 dòng hiện tại. File `.metadata.txt` đi kèm ghi workspace/bộ lọc/ngưỡng/múi giờ/thời điểm. Không xuất credentials hoặc cấu hình. StudentID là văn bản trong CSV; khi mở spreadsheet cần nhập cột dưới dạng Text để không mất số 0 do phần mềm tự đoán kiểu. Không dùng công thức Excel để ép mã.

## Kiểm tra và bằng chứng

Build/test nền trước sửa: Common + Server thành công, Server 12 test chạy/20 skip, Common 4 test chạy. Không coi test skip là đạt.

Sau sửa: Common 4 test đạt; Server 19 test chạy đạt, 20 integration test mặc định skip. Trong đó 7 test StatisticsServiceTest kiểm zero/null/ngoài thang, trung vị chẵn/lẻ, biên histogram, ngày UTC+7/toàn ngày cuối, công thức CSV, xuất 205 dòng, guard quyền null, bộ lọc sai, và phân loại câu theo snapshot không chồng/trộn ca.

Hồi quy riêng trên MySQL tạm mới: 10 test đạt, 0 skip, gồm EngineIntegrationTest (6), NetworkV2Test (2), ProcessRecoveryTest (1), ServerV2GuiTest (1). Script `src/test/scripts/verify-ui-isolated.py` không sử dụng QuizzDB; MySQL tạm dừng sạch bằng mysqladmin. Client nguyên bản được dùng trong test TCP; không sửa/build Client trong script này. Bằng chứng tóm tắt ở `ui-evidence/isolated-result.json`; log riêng tại thư mục tạm được ghi trong JSON (không có password trong summary).

Kiểm tra GUI bằng `statistics.AdminUiReadback`:

- Chạy JAR mới với cờ readback riêng, chỉ đọc QuizzDB; không gọi app.Main/ExamRuntime.get.
- Load FXML workspace, nhóm, môn, chi tiết nhóm, chi tiết môn/dialog bốn lựa chọn, đề; load shell/sidebar và năm tab thống kê.
- Chụp ở cấu hình cửa sổ 1366×768, 1920×1080. Ảnh là snapshot JavaFX thật, không mockup; chrome/window manager có thể làm vùng nội dung nhỏ hơn kích thước cửa sổ yêu cầu.
- Không bấm lưu/xóa/mở ca/đình chỉ trên DB thật.
- SQL độc lập COUNT/AVG/MIN/MAX đối chiếu mẫu điểm: n=12, mean=5.833333, min=0, max=10 tại thời điểm kiểm tra. Các số này là dữ liệu lúc kiểm tra, không hardcode vào sản phẩm.
- Hash mọi hàng và metadata schema trước/sau khớp; không khởi tạo runtime thi trong công cụ kiểm tra.
- Không thấy cảnh báo CSS mới trong log. Cảnh báo classpath JavaFX “unnamed module” có từ cấu hình trước, không phải lỗi CSS.

Ảnh: `ui-evidence/shell-btn_student_screen.png`, `shell-btn_subject_screen.png`, `shell-btn_exam_screen.png`, `shell-btn_statistics_screen.png`, `statistics-tab-0.png` … `statistics-tab-4.png`, `statistics-1366.png`, `statistics-1920.png` và các ảnh chi tiết FXML. Thư mục ảnh/dist được ignore Git vì có thể chứa nội dung hồ sơ quản trị.

## Phạm vi chưa nghiệm thu đầy đủ

- Không thử mọi thao tác CRUD/nhập/xuất/validation cũ ở mọi trạng thái; giữ handler và theme nhưng không khẳng định mọi nhánh đều được chạy. GUI hồi quy riêng đã đạt một luồng đầy đủ, không thay thế toàn bộ nghiệm thu thủ công.
- Chưa thực hiện fault injection DB/đua đổi workspace/bộ lọc cưỡng bức hoặc kiểm thử tải thống kê lớn. Generation/quyền/cleanup đã đọc và có trong code; không tuyên bố không còn lỗi/rò rỉ.
- Chưa tự động kiểm pixel/overflow mọi dialog ở hai kích thước, chưa nghiệm thu Windows/HiDPI hay mọi tổ hợp bàn phím. Đã xem ảnh các màn chính và câu hỏi, có ảnh hai kích thước.
- Chưa phân tích lịch sử legacy nhiều đáp án; thiếu lịch sử roster/timezone DATETIME không được suy ra số gần đúng. Không tính vắng hoặc online từ thông tin thiếu.
- CSV formatter/đủ dòng đã test; chưa tự bấm hộp chọn lưu của hệ điều hành và mở file bằng Excel trên mọi nền tảng.
- Không thay JAR của tiến trình đang chạy và không tự ngắt ca để trình diễn. Dùng dist sau khi người vận hành đóng bản cũ an toàn.
