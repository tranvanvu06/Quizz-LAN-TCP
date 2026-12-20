package data;

import java.util.HashSet;
import model.Answer;
import model.Question;

/** Keeps stable answer identities while binding every choice to its saved question. */
public final class QuestionAnswers {
    private QuestionAnswers() { }

    public static void bind(Question question) {
        if (question.getQuestionId() < 1 || question.getAnswers() == null)
            throw new IllegalArgumentException("Saved question and answers required");
        var used = new HashSet<Integer>();
        for (Answer answer : question.getAnswers())
            if (answer.getAnswerId() > 0 && !used.add(answer.getAnswerId()))
                throw new IllegalArgumentException("Duplicate answer identity");
        int next = 1;
        for (Answer answer : question.getAnswers()) {
            if (answer.getAnswerId() < 1) {
                while (used.contains(next)) next++;
                answer.setAnswerId(next);
                used.add(next++);
            }
            answer.setQuestionId(question.getQuestionId());
        }
    }
}
