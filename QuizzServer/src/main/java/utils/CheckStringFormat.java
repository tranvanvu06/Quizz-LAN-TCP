package utils;

import java.util.regex.Pattern;

public class CheckStringFormat {
    public static boolean isCorrectFormat(String str) {
        String regex = "^(?:ST\\d{3}|DEMO\\d{6})$";
        return Pattern.matches(regex, str);
    }

}
