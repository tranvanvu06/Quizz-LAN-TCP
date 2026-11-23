package exam;

import java.util.*;
import java.math.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.node.*;
import model.*;
import quizz.protocol.Protocol;

/** Server-only snapshot keeps answer keys; publicView explicitly constructs a key-free DTO. */
public final class Snapshot {
    private Snapshot(){}
    public static ArrayNode create(List<Question> questions,boolean shuffle) {
        if(questions==null || questions.isEmpty() || questions.size()>200)throw new Protocol.Fault("INVALID_EXAM");
        var ordered=new ArrayList<>(questions);if(shuffle)Collections.shuffle(ordered);
        ArrayNode snapshot=Protocol.JSON.createArrayNode();Set<Integer> questionIds=new HashSet<>();
        for(Question q:ordered) {
            if(q==null || q.getQuestionId()<1 || !questionIds.add(q.getQuestionId()) || q.getContent()==null
                    || q.getAnswers()==null || q.getAnswers().size()!=4 || q.getAnswers().stream().filter(Answer::isCorrect).count()!=1)
                throw new Protocol.Fault("INVALID_EXAM");
            ObjectNode item=Protocol.object().put("questionId",q.getQuestionId()).put("content",q.getContent());ArrayNode choices=item.putArray("choices");
            Set<Integer> answerIds=new HashSet<>();var answers=new ArrayList<>(q.getAnswers());if(shuffle)Collections.shuffle(answers);
            for(Answer a:answers){if(a.getAnswerId()<1 || !answerIds.add(a.getAnswerId()) || a.getContent()==null)throw new Protocol.Fault("INVALID_EXAM");
                choices.add(Protocol.object().put("answerId",a.getAnswerId()).put("content",a.getContent()));if(a.isCorrect())item.put("correctAnswerId",a.getAnswerId());}
            snapshot.add(item);
        }return snapshot;
    }
    public static ArrayNode publicView(JsonNode snapshot){ArrayNode view=Protocol.JSON.createArrayNode();for(JsonNode q:snapshot)view.add(Protocol.object().put("questionId",q.get("questionId").asInt()).put("content",q.get("content").asText()).set("choices",q.get("choices").deepCopy()));return view;}
    public static void validateChoice(JsonNode snapshot,int question,int answer) {
        for(JsonNode q:snapshot)if(q.get("questionId").asInt()==question){
            if(answer==0)return;for(JsonNode choice:q.get("choices"))if(choice.get("answerId").asInt()==answer)return;
            throw new Protocol.Fault("INVALID_CHOICE");
        }throw new Protocol.Fault("INVALID_CHOICE");
    }
    public static BigDecimal score(JsonNode snapshot,JsonNode answers) {
        int correct=0;for(JsonNode q:snapshot)if(answers.path(q.get("questionId").asText()).asInt(-1)==q.get("correctAnswerId").asInt())correct++;
        return BigDecimal.valueOf(correct*10L).divide(BigDecimal.valueOf(snapshot.size()),2,RoundingMode.HALF_UP);
    }
    public static ObjectNode legacyAnswers(JsonNode snapshot,JsonNode answers) {
        ObjectNode result=Protocol.object();for(JsonNode q:snapshot){ArrayNode selected=result.putArray(q.get("questionId").asText());for(JsonNode a:q.get("choices"))selected.add(a.get("answerId").asInt()==answers.path(q.get("questionId").asText()).asInt(-1)?1:0);}return result;
    }
}
