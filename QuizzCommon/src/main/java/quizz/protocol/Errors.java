package quizz.protocol;

import java.util.Map;
public final class Errors {
 private Errors(){}
 private static final Map<String,String> TEXT=Map.ofEntries(
  Map.entry("PROCTOR_NAME_REQUIRED","Nhập tên người coi thi (1–48 ký tự) để ghi nhật ký; quyền vẫn được kiểm tra bằng PIN workspace."),
  Map.entry("AUTH_FAILED","Mã sinh viên/mật khẩu không đúng hoặc sinh viên không thuộc nhóm dự thi. Liên hệ giám thị để cấp tài khoản."),
  Map.entry("ALREADY_ONLINE","Tài khoản đang có một kết nối hoạt động trong ca này. Đóng phiên cũ hoặc chờ Server xác nhận mất liên lạc rồi đăng nhập lại."),
  Map.entry("BAD_TOKEN","Phiên không còn hợp lệ. Xác thực lại để đọc bài đã lưu."),Map.entry("NOT_OWNER","Yêu cầu không thuộc lượt thi của bạn."),
  Map.entry("HOST_MISMATCH","Cổng này đang phục vụ ca khác. Kiểm tra HostExamID trên Server; không khôi phục bài theo riêng IP/cổng."),
  Map.entry("SUSPENDED","Lượt thi đã bị đình chỉ. Liên hệ giám thị; đáp án đã lưu vẫn được giữ."),
  Map.entry("DEADLINE_PASSED","Đã hết hạn làm bài. Chỉ các đáp án Server chấp nhận trước hạn được tính."),
  Map.entry("ATTEMPT_FINAL","Bài đã chốt; không thể thay đổi đáp án. Đọc lại trạng thái/kết quả từ Server."),
  Map.entry("NOT_STARTED","Ca đang ở phòng chờ. Giám thị chưa bắt đầu tính giờ."),Map.entry("SESSION_ENDED","Ca đã kết thúc; không tạo lượt mới."),
  Map.entry("REVISION_CONFLICT","Revision đã cũ hoặc không đúng thứ tự. Đọc lại đáp án Server trước khi gửi tiếp."),
  Map.entry("REQUEST_ID_REUSED","Mã yêu cầu đã được dùng cho nội dung khác."),Map.entry("DB_UNAVAILABLE","Database chưa sẵn sàng; chưa xác nhận lưu thay đổi này."),
  Map.entry("INVALID_EXAM","Đề phải có 1–200 câu; mỗi câu có 4 lựa chọn ID khác nhau và đúng một đáp án đúng."),
  Map.entry("INVALID_CHOICE","Câu hỏi/lựa chọn không thuộc snapshot của ca."),Map.entry("FORBIDDEN","Cần mở khóa đúng workspace để thực hiện thao tác giám thị."),
  Map.entry("REASON_REQUIRED","Nhập lý do từ 1 đến 500 ký tự."),Map.entry("SERVER_ALREADY_RUNNING","Một Server khác đang quản lý database này."),
  Map.entry("BAD_STATE","Thao tác không phù hợp trạng thái ca/bài hiện tại."),Map.entry("INVALID_PASSWORD","Mật khẩu cần ít nhất 8 ký tự và không quá 72 byte UTF-8."),
  Map.entry("BAD_SCHEMA","Thông điệp không đúng schema giao thức."),Map.entry("UNKNOWN_TYPE","Loại thông điệp không được hỗ trợ; TCP Client không có lệnh giám thị."),
  Map.entry("VERSION_MISMATCH","Client và Server phải dùng cùng protocolVersion=2."),Map.entry("SERVER_CLOSED","Server đã dừng. Xác thực lại sau khi giám thị mở lại cổng."),Map.entry("NOT_FOUND","Không tìm thấy ca/lượt thi trong database."));
 public static String message(String code){return TEXT.getOrDefault(code,"Thông điệp/kết nối không hợp lệ. Kiểm tra phiên bản và liên hệ giám thị.");}
}
