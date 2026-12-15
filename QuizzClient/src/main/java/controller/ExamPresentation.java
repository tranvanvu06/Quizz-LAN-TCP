package controller;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;

/** UI selections only. The service remains the authority for revision, retries and submission. */
final class ExamPresentation {
    private final Map<Integer,Integer> choices = new HashMap<>();
    private final Map<Integer,Long> unconfirmed = new HashMap<>();
    private final Set<Integer> failed = new HashSet<>();
    private long sequence;

    void accept(JsonNode answers) {
        choices.keySet().removeIf(id -> !unconfirmed.containsKey(id));
        answers.fields().forEachRemaining(e -> {
            int id = Integer.parseInt(e.getKey());
            if (!unconfirmed.containsKey(id) && e.getValue().isIntegralNumber()) choices.put(id,e.getValue().asInt());
        });
    }
    long choose(int id,Integer answer) {
        if(answer == null) choices.remove(id); else choices.put(id,answer);
        failed.remove(id); unconfirmed.put(id,++sequence); return sequence;
    }
    void complete(int id,long seq,boolean success,JsonNode canonical) {
        if(Objects.equals(unconfirmed.get(id),seq)) {
            if(success) { unconfirmed.remove(id); failed.remove(id); }
            else failed.add(id);
        }
        accept(canonical);
    }
    Integer choice(int id) { return choices.get(id); }
    int answered(JsonNode questions) { int n=0; for(JsonNode q:questions) if(choice(q.path("questionId").asInt())!=null)n++; return n; }
    boolean unconfirmed() { return !unconfirmed.isEmpty(); }
    boolean failed() { return !failed.isEmpty(); }
}
