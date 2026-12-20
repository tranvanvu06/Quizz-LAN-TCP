package tools;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuestionPrefixTest {
    @Test void importPreflightRejectsLegacyCopiesAndDuplicatesWithinTheFile() {
        assertFalse(QuestionPrefix.distinctImportContents(java.util.List.of("NET01- Câu hỏi?"),
                java.util.List.of("DEMO NET 01 — Câu hỏi?")));
        assertFalse(QuestionPrefix.distinctImportContents(java.util.List.of(),
                java.util.List.of("DEMO DB 02 — Câu hỏi?", "DB02- Câu hỏi?")));
        assertTrue(QuestionPrefix.distinctImportContents(java.util.List.of("NET01- Câu hỏi?"),
                java.util.List.of("DEMO NET 02 — Câu khác?")));
    }
    @Test void preservesBodyAndOrdinalForDifferentCodesAndSeparators() {
        for(String separator : new String[]{"—", "–", "-"}) {
            String body="Trong Java, readObject() giữ chữ DEMO và dấu tiếng Việt?";
            assertEquals("JAVA002- "+body,QuestionPrefix.normalize("DEMO JAVA 002 "+separator+" "+body));
            assertEquals("DB01- "+body,QuestionPrefix.normalize("DEMO DB 01 "+separator+" "+body));
        }
    }
    @Test void idempotentAndLeavesAmbiguousOrUnrelatedContentUnchanged() {
        String normalized=QuestionPrefix.normalize("DEMO NET 01 — TCP cung cấp gì?");
        assertEquals("NET01- TCP cung cấp gì?",normalized);
        assertEquals(normalized,QuestionPrefix.normalize(normalized));
        for(String value:new String[]{"Nội dung DEMO NET 01 — TCP?", "DEMO NET — Thiếu số?", "DEMO NET 01 — ", "DEMO NET 01 —  Không đoán khoảng trắng", "DEMO1 NET 01 — TCP?", "DEMO NET 01 Nội dung"})
            assertEquals(value,QuestionPrefix.normalize(value));
    }
}
