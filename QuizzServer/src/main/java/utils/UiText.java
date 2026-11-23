package utils;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
public final class UiText {
    private static final Map<String,String> TEXT=load();
    private UiText() { }
    private static Map<String,String> load() {
        try(var stream=UiText.class.getResourceAsStream("/ui-text-vi.json");var reader=new InputStreamReader(stream,StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader,new TypeToken<Map<String,String>>(){}.getType());
        } catch(Exception e) { return Map.of(); }
    }
    public static String text(String value) {
        if(value==null)return "";
        if(TEXT.containsKey(value))return TEXT.get(value);
        return value.replace("Please enter ","Vui lòng nhập ").replace("Please choose ","Vui lòng chọn ")
                .replace("Please select ","Vui lòng chọn ").replace(" successfully"," thành công")
                .replace(" failed"," không thành công").replace(" is too long"," vượt quá độ dài cho phép")
                .replace("first name","tên").replace("last name","họ và tên đệm").replace("group name","tên nhóm")
                .replace("subject name","tên môn").replace("exam name","tên đề").replace("student ID","mã sinh viên")
                .replace("keyword","từ khóa").replace(" is empty"," đang trống").replace(" does not match"," chưa khớp")
                .replace("Student ID #","Mã sinh viên #").replace(" existed in the group, please try again"," đã có trong nhóm")
                .replace("To confirm, type ","Để xác nhận, nhập ").replace(" in the box below"," vào ô bên dưới");
    }
}
