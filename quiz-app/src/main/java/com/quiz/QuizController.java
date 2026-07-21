package com.quiz;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.tika.Tika;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class QuizController {

    private final ChatClient chat;
    private final QuizRepository repo;
    private final ObjectMapper mapper = new ObjectMapper();
    private final Tika tika = new Tika();

    public QuizController(ChatClient.Builder builder, QuizRepository repo) {
        this.chat = builder.build();
        this.repo = repo;
    }

    @PostMapping("/quiz")
    public Map<String, Object> generate(@RequestParam("file") MultipartFile file,
                                        @RequestParam("difficulty") String difficulty,
                                        @RequestParam("count") int count) throws Exception {

        if (count < 10 || count > 40) throw new IllegalArgumentException("count must be between 10 and 40");
        if (!List.of("easy", "medium", "hard").contains(difficulty.toLowerCase())) {
            throw new IllegalArgumentException("difficulty must be easy, medium, or hard");
        }

        String content;
        try (InputStream is = file.getInputStream()) {
            content = tika.parseToString(is);
        }

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Could not extract any text from the uploaded file");
        }

        // cap source text so the prompt stays reasonable
        if (content.length() > 40000) content = content.substring(0, 40000);

        String prompt = buildPrompt(content, difficulty.toLowerCase(), count);
        String raw = chat.prompt(prompt).call().content();
        String json = extractJsonArray(raw);

        List<Map<String, Object>> questions = mapper.readValue(json, new TypeReference<>() {});

        if (questions.isEmpty()) throw new RuntimeException("AI returned no questions");

        Quiz quiz = new Quiz();
        quiz.setQuestionsJson(mapper.writeValueAsString(questions));
        quiz.setCreatedAt(Instant.now());
        repo.save(quiz);

        // strip answers before sending to client
        List<Map<String, Object>> forClient = new ArrayList<>();
        for (Map<String, Object> q : questions) {
            Map<String, Object> copy = new LinkedHashMap<>(q);
            copy.remove("answer");
            forClient.add(copy);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("quizId", quiz.getId());
        out.put("questions", forClient);
        return out;
    }

    @PostMapping("/quiz/{id}/submit")
    public Map<String, Object> submit(@PathVariable Long id,
                                      @RequestBody List<String> answers) throws Exception {

        Quiz quiz = repo.findById(id).orElseThrow(() -> new RuntimeException("Quiz not found"));
        List<Map<String, Object>> questions = mapper.readValue(quiz.getQuestionsJson(), new TypeReference<>() {});

        int correctCount = 0;
        List<Map<String, Object>> results = new ArrayList<>();

        for (int i = 0; i < questions.size(); i++) {
            Map<String, Object> q = questions.get(i);
            String userAnswer = i < answers.size() && answers.get(i) != null ? answers.get(i).trim() : "";
            String correctAnswer = String.valueOf(q.get("answer")).trim();
            boolean isCorrect = userAnswer.equalsIgnoreCase(correctAnswer);
            if (isCorrect) correctCount++;

            Map<String, Object> r = new LinkedHashMap<>();
            r.put("question", q.get("question"));
            r.put("type", q.get("type"));
            r.put("options", q.get("options"));
            r.put("userAnswer", userAnswer);
            r.put("correctAnswer", correctAnswer);
            r.put("correct", isCorrect);
            results.add(r);
        }

        int score = (int) Math.round(100.0 * correctCount / questions.size());
        quiz.setScore(score);
        repo.save(quiz);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("score", score);
        out.put("correctCount", correctCount);
        out.put("totalCount", questions.size());
        out.put("results", results);
        return out;
    }

    private String buildPrompt(String content, String difficulty, int count) {
        int mcq = (int) Math.round(count * 0.7);
        int tf = count - mcq;
        return """
                You are generating a quiz for a student based on the content below.
                
                Requirements:
                - Generate EXACTLY %d questions total.
                - %d must be multiple-choice (type "mcq") with EXACTLY 4 options each.
                - %d must be true/false (type "tf") with options ["True","False"].
                - Difficulty level: %s.
                - Questions must be answerable strictly from the content provided.
                - The "answer" field must match one of the "options" entries exactly (same capitalization).
                
                Output format: RAW JSON array only. No markdown fences, no preamble, no trailing text.
                
                Example item shapes:
                {"question":"What is X?","type":"mcq","options":["A","B","C","D"],"answer":"B"}
                {"question":"X is Y.","type":"tf","options":["True","False"],"answer":"True"}
                
                CONTENT:
                ---
                %s
                ---
                """.formatted(count, mcq, tf, difficulty, content);
    }

    private String extractJsonArray(String text) {
        if (text == null) return "[]";
        int start = text.indexOf('[');
        int end = text.lastIndexOf(']');
        if (start >= 0 && end > start) return text.substring(start, end + 1);
        return text;
    }

    @ExceptionHandler(Exception.class)
    public Map<String, String> handle(Exception e) {
        return Map.of("error", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
    }
}
