package com.nti.sessiongame.content;

import com.nti.sessiongame.model.ExamDiscipline;

import java.util.ArrayList;
import java.util.List;

/**
 * Простой разбор questions.json без внешних библиотек.
 */
public final class QuestionJsonParser {

    private QuestionJsonParser() {
    }

    public static List<Question> parse(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new IllegalArgumentException("JSON is empty");
        }
        String body = json.trim();
        if (!body.startsWith("[") || !body.endsWith("]")) {
            throw new IllegalArgumentException("Root must be a JSON array");
        }
        body = body.substring(1, body.length() - 1).trim();
        List<Question> result = new ArrayList<>();
        if (body.isEmpty()) {
            return result;
        }

        int index = 0;
        while (index < body.length()) {
            index = skipWs(body, index);
            if (index >= body.length()) {
                break;
            }
            if (body.charAt(index) != '{') {
                throw new IllegalArgumentException("Expected object at " + index);
            }
            int end = findMatchingBrace(body, index);
            String object = body.substring(index, end + 1);
            result.add(parseObject(object));
            index = end + 1;
            index = skipWs(body, index);
            if (index < body.length() && body.charAt(index) == ',') {
                index++;
            }
        }
        return result;
    }

    private static Question parseObject(String objectJson) {
        String id = readString(objectJson, "id");
        ExamDiscipline discipline = ExamDiscipline.valueOf(readString(objectJson, "discipline"));
        String text = readString(objectJson, "question");
        int correctIndex = Integer.parseInt(readNumber(objectJson, "correctIndex"));
        List<String> answers = readStringArray(objectJson, "answers");
        return new Question(id, discipline, text, answers, correctIndex);
    }

    private static String readString(String json, String key) {
        String pattern = "\"" + key + "\"";
        int keyPos = json.indexOf(pattern);
        if (keyPos < 0) {
            throw new IllegalArgumentException("Missing key: " + key);
        }
        int colon = json.indexOf(':', keyPos + pattern.length());
        int firstQuote = json.indexOf('"', colon + 1);
        int secondQuote = findClosingQuote(json, firstQuote + 1);
        return unescape(json.substring(firstQuote + 1, secondQuote));
    }

    private static String readNumber(String json, String key) {
        String pattern = "\"" + key + "\"";
        int keyPos = json.indexOf(pattern);
        if (keyPos < 0) {
            throw new IllegalArgumentException("Missing key: " + key);
        }
        int colon = json.indexOf(':', keyPos + pattern.length());
        int start = skipWs(json, colon + 1);
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '-')) {
            end++;
        }
        return json.substring(start, end);
    }

    private static List<String> readStringArray(String json, String key) {
        String pattern = "\"" + key + "\"";
        int keyPos = json.indexOf(pattern);
        if (keyPos < 0) {
            throw new IllegalArgumentException("Missing key: " + key);
        }
        int colon = json.indexOf(':', keyPos + pattern.length());
        int start = json.indexOf('[', colon);
        int end = findMatchingBracket(json, start);
        String arrayBody = json.substring(start + 1, end).trim();
        List<String> values = new ArrayList<>();
        if (arrayBody.isEmpty()) {
            return values;
        }
        int i = 0;
        while (i < arrayBody.length()) {
            i = skipWs(arrayBody, i);
            if (i >= arrayBody.length()) {
                break;
            }
            if (arrayBody.charAt(i) != '"') {
                throw new IllegalArgumentException("Expected string in array");
            }
            int close = findClosingQuote(arrayBody, i + 1);
            values.add(unescape(arrayBody.substring(i + 1, close)));
            i = close + 1;
            i = skipWs(arrayBody, i);
            if (i < arrayBody.length() && arrayBody.charAt(i) == ',') {
                i++;
            }
        }
        return values;
    }

    private static int findMatchingBrace(String s, int openIndex) {
        int depth = 0;
        boolean inString = false;
        for (int i = openIndex; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' && (i == 0 || s.charAt(i - 1) != '\\')) {
                inString = !inString;
            }
            if (inString) {
                continue;
            }
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        throw new IllegalArgumentException("Unbalanced braces");
    }

    private static int findMatchingBracket(String s, int openIndex) {
        int depth = 0;
        boolean inString = false;
        for (int i = openIndex; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' && (i == 0 || s.charAt(i - 1) != '\\')) {
                inString = !inString;
            }
            if (inString) {
                continue;
            }
            if (c == '[') {
                depth++;
            } else if (c == ']') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        throw new IllegalArgumentException("Unbalanced brackets");
    }

    private static int findClosingQuote(String s, int from) {
        for (int i = from; i < s.length(); i++) {
            if (s.charAt(i) == '"' && s.charAt(i - 1) != '\\') {
                return i;
            }
        }
        throw new IllegalArgumentException("Unterminated string");
    }

    private static int skipWs(String s, int index) {
        while (index < s.length() && Character.isWhitespace(s.charAt(index))) {
            index++;
        }
        return index;
    }

    private static String unescape(String value) {
        return value.replace("\\\"", "\"").replace("\\n", "\n").replace("\\\\", "\\");
    }
}
