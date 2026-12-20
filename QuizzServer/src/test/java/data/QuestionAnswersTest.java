package data;

import model.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuestionAnswersTest {
    @Test void preservesExistingIdsAndAssignsDistinctIdsOnlyToNewChoices() {
        var answers=new ArrayList<>(List.of(new Answer(11,77,"A",true),new Answer(0,0,"B",false),new Answer(22,77,"C",false),new Answer(0,0,"D",false)));
        var question=new Question(77,8,"Chapter",1,"Question",answers,false);
        QuestionAnswers.bind(question);
        assertEquals(List.of(11,1,22,2),answers.stream().map(Answer::getAnswerId).toList());
        assertTrue(answers.stream().allMatch(a->a.getQuestionId()==77));
        QuestionAnswers.bind(question);
        assertEquals(List.of(11,1,22,2),answers.stream().map(Answer::getAnswerId).toList());
    }
    @Test void refusesDuplicatePositiveIds() {
        var question=new Question(77,8,"Chapter",1,"Question",new ArrayList<>(List.of(new Answer(1,77,"A",true),new Answer(1,77,"B",false))),false);
        assertThrows(IllegalArgumentException.class,()->QuestionAnswers.bind(question));
    }
}
