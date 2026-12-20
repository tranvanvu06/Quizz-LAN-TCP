package tools;

import java.util.regex.Pattern;

/** Recognizes only the legacy leading label; the captured question body is unchanged. */
public final class QuestionPrefix {
    private static final Pattern LEGACY = Pattern.compile(
            "\\ADEMO[ \\t]+([A-Z][A-Z0-9]*)[ \\t]+([0-9]+)[ \\t]*[—–-] (?=\\S)([^\\r\\n]+)\\z");

    private QuestionPrefix() { }

    public static String normalize(String content) {
        if (content == null) return null;
        var match = LEGACY.matcher(content);
        return match.matches()
                ? match.group(1) + match.group(2) + "- " + match.group(3)
                : content;
    }

    /** Preflight the whole import before inserts; a legacy/new label is one identity. */
    public static boolean distinctImportContents(java.util.Collection<String> existing,
                                                 java.util.Collection<String> incoming) {
        var seen = new java.util.HashSet<String>();
        for (String content : existing) seen.add(normalize(content));
        for (String content : incoming)
            if (content == null || !seen.add(normalize(content))) return false;
        return true;
    }
}
