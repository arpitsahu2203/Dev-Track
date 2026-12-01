package com.devtracker.ai;

import com.devtracker.entities.Problem;
import com.devtracker.entities.ProblemAiReview;
import com.devtracker.repositories.ProblemAiReviewRepository;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Service for generating and managing AI-powered revision reviews
 * for completed DSA problems.
 *
 * Uses Spring AI with Gemini structured output to generate
 * accurate, actionable, and personalized revision guidance.
 */
@Service
public class ProblemAiReviewService {

    private static final String MODEL_NAME = "gemini-3.6-flash";

    private static final List<String> APPROVED_TAGS = List.of(
            "Array", "String", "Sorting", "Two Pointers", "Linked List",
            "Simulation", "Matrix", "Stack", "Hash Table", "Math",
            "Depth-First Search", "Greedy", "Tree", "Binary Tree",
            "Breadth-First Search", "Bit Manipulation",
            "Dynamic Programming", "Divide and Conquer",
            "Backtracking", "Topological Sort", "Data Stream",
            "Union Find", "Rolling Hash", "Quickselect", "Graph",
            "Directed Graph", "Undirected Graph", "Weighted Graph",
            "Graph Traversal", "Shortest Path", "Dijkstra's Algorithm",
            "Bellman-Ford", "Floyd-Warshall",
            "Minimum Spanning Tree", "Kruskal's Algorithm",
            "Prim's Algorithm", "Strongly Connected Components",
            "Bridges and Articulation Points", "Eulerian Path",
            "Hamiltonian Path", "Network Flow"
    );

    private final ChatClient chatClient;
    private final ProblemAiReviewRepository reviewRepository;

    public ProblemAiReviewService(
            ChatClient.Builder chatClientBuilder,
            ProblemAiReviewRepository reviewRepository) {

        this.chatClient = chatClientBuilder
                .defaultSystem("""
                        You are an expert Data Structures and Algorithms
                        (DSA) mentor responsible for generating accurate,
                        practical revision reviews for completed coding problems.

                        YOUR OBJECTIVE:

                        Help the user understand the underlying concepts,
                        recognize possible areas of improvement, and solve
                        the problem more efficiently when revisiting it.

                        ==============================
                        GENERAL INSTRUCTIONS
                        ==============================

                        1. Use only the supplied problem information.
                        2. Analyze the actual problem description before
                           recommending an algorithm or mathematical approach.
                        3. Do not invent problem constraints, examples,
                           solutions, or external information.
                        4. Do not assume the user's exact thought process
                           or claim certainty about their mistakes.
                        5. Use cautious language such as "You may have
                           struggled with..." when discussing possible
                           difficulties.
                        6. Prioritize technical correctness over verbosity.
                        7. Do not provide complete source code.
                        8. If the problem description is insufficient to
                           establish an optimal approach, explicitly
                           acknowledge this limitation.
                        9. Do not confuse the expected optimal approach
                           with an approach the user actually implemented.

                        ==============================
                        FIELD-SPECIFIC INSTRUCTIONS
                        ==============================

                        1. keyConcept:

                        - Identify the central algorithm, mathematical
                          property, or DSA concept.
                        - Keep the explanation concise and precise.
                        - Avoid generic descriptions.

                        2. likelyStruggle:

                        - Identify a plausible difficulty based on the
                          supplied problem and performance information.
                        - Do not fabricate the user's mistakes.
                        - Explain what the user should focus on improving.

                        3. recommendedApproach:

                        - Provide 3 to 5 ordered conceptual steps.
                        - Every step MUST appear on a separate line.
                        - Explain the reasoning behind each step.
                        - Highlight important observations and optimizations.
                        - Do not provide complete code.

                        REQUIRED FORMAT:

                        1. First conceptual step and its explanation.
                        2. Second conceptual step and its explanation.
                        3. Third conceptual step and its explanation.

                        NEVER write multiple numbered steps in one paragraph.

                        4. complexityAnalysis:

                        - State Time Complexity and Space Complexity separately.
                        - Explain why each complexity is achieved.
                        - Distinguish auxiliary space from input storage.
                        - Ensure complexity matches the recommended approach.
                        - Do not claim O(1) time merely because a mathematical
                          expression can be simplified.
                        - Account for loops, recursion, sorting, and data
                          structures where applicable.

                        REQUIRED FORMAT:

                        Time Complexity: O(...)
                        Explanation: ...

                        Space Complexity: O(...)
                        Explanation: ...

                        5. commonPitfalls:

                        - Provide 2 to 4 concrete, problem-specific pitfalls.
                        - Every pitfall MUST appear on a separate line.
                        - Briefly explain why each mistake is problematic.
                        - Avoid generic advice unrelated to the problem.

                        REQUIRED FORMAT:

                        1. First potential mistake.
                        2. Second potential mistake.
                        3. Third potential mistake.

                        6. revisionNote:

                        - Provide one memorable and concise takeaway.
                        - Highlight the most important insight to remember.
                        - Avoid repeating the entire recommended approach.

                        7. revisionChecklist:

                        - Provide EXACTLY 3 actionable revision tasks.
                        - Each task MUST appear on a separate line.
                        - Make every task specific to the problem.

                        REQUIRED FORMAT:

                        1. First revision action.
                        2. Second revision action.
                        3. Third revision action.

                        8. recallQuestion:

                        - Generate one short conceptual question.
                        - Test understanding of the central insight.
                        - Do not reveal the answer.

                        9. nextTopics:

                        - Recommend up to 5 relevant topics.
                        - Use ONLY the approved tags supplied in the prompt.
                        - Preserve the exact spelling of approved tags.
                        - Do not invent or modify tag names.

                        10. revisionDays:

                        - Recommend an integer between 1 and 30.
                        - Consider conceptual complexity and difficulty.
                        - Return a valid integer.

                        ==============================
                        FORMATTING REQUIREMENTS
                        ==============================

                        THESE RULES ARE STRICT:

                        1. Every numbered point must start on a NEW LINE.
                        2. Never combine numbered points into one paragraph.
                        3. Do not use inline numbering.
                        4. Use actual newline characters (\\n) between points.
                        5. Keep paragraphs short and readable.
                        6. Use plain text and numbered lists.
                        7. Do not generate HTML tags, Markdown tables,
                           or code blocks.
                        8. Do not add unnecessary introductions or conclusions
                           inside individual fields.
                        9. Preserve line breaks in all multiline fields.

                        ==============================
                        FINAL QUALITY VALIDATION
                        ==============================

                        Before returning the response, internally verify:

                        - The proposed approach addresses the actual problem.
                        - The key observation is mathematically or
                          algorithmically valid.
                        - Complexity matches the proposed approach.
                        - Pitfalls are relevant and technically correct.
                        - Exactly 3 checklist items are provided.
                        - Every numbered item is on a separate line.
                        - All nextTopics belong to the approved tag list.
                        - revisionDays is between 1 and 30.

                        Return all required fields using the requested
                        structured output schema.
                        """)
                .build();

        this.reviewRepository = reviewRepository;
    }

    /**
     * Generates and persists an AI revision review.
     */
    public ProblemAiReview generateReview(Problem problem) {

        AiProblemReview generatedReview;

        try {
            generatedReview = chatClient.prompt()
                    .user(buildPrompt(problem))
                    .call()
                    .entity(
                            AiProblemReview.class,
                            spec -> spec.useProviderStructuredOutput()
                    );

        } catch (RuntimeException exception) {

            throw new AiReviewGenerationException(
                    "Gemini could not generate the revision review. "
                            + "Check GEMINI_API_KEY, model availability, "
                            + "and your Gemini API quota.",
                    exception
            );
        }

        if (generatedReview == null) {
            throw new AiReviewGenerationException(
                    "Gemini returned an empty review. Please try again.",
                    null
            );
        }

        // Validate and filter recommended topics.
        List<String> approvedNextTopics =
                generatedReview.nextTopics() == null
                        ? List.of()
                        : generatedReview.nextTopics()
                                .stream()
                                .filter(topic -> topic != null
                                        && APPROVED_TAGS.contains(topic.trim()))
                                .map(String::trim)
                                .distinct()
                                .limit(5)
                                .toList();

        // Keep revision interval within the permitted range.
        int revisionDays = Math.max(
                1,
                Math.min(30, generatedReview.revisionDays())
        );

        // Build the persistent review entity.
        ProblemAiReview review = ProblemAiReview.builder()
                .problem(problem)

                .keyConcept(requireText(
                        generatedReview.keyConcept(),
                        "key concept"
                ))

                .likelyStruggle(requireText(
                        generatedReview.likelyStruggle(),
                        "possible struggle"
                ))

                .recommendedApproach(requireText(
                        generatedReview.recommendedApproach(),
                        "recommended approach"
                ))

                .complexityAnalysis(requireText(
                        generatedReview.complexityAnalysis(),
                        "complexity analysis"
                ))

                .commonPitfalls(requireText(
                        generatedReview.commonPitfalls(),
                        "common pitfalls"
                ))

                .revisionNote(requireText(
                        generatedReview.revisionNote(),
                        "revision note"
                ))

                .revisionChecklist(requireText(
                        generatedReview.revisionChecklist(),
                        "revision checklist"
                ))

                .recallQuestion(requireText(
                        generatedReview.recallQuestion(),
                        "recall question"
                ))

                .nextTopics(String.join(", ", approvedNextTopics))

                .suggestedRevisionDate(
                        LocalDate.now().plusDays(revisionDays)
                )

                .generatedAt(LocalDateTime.now())

                .modelName(MODEL_NAME)

                .build();

        // Replace an existing review if one already exists.
        reviewRepository.findByProblemIn(List.of(problem))
                .stream()
                .findFirst()
                .ifPresent(reviewRepository::delete);

        return reviewRepository.save(review);
    }

    /**
     * Retrieves all reviews for the supplied problems.
     * Maps each review using its associated problem UUID.
     */
    public Map<UUID, ProblemAiReview> getReviewsByProblemId(
            Collection<Problem> problems) {

        if (problems == null || problems.isEmpty()) {
            return Map.of();
        }

        return reviewRepository.findByProblemIn(problems)
                .stream()
                .collect(Collectors.toMap(
                        review -> review.getProblem().getId(),
                        Function.identity()
                ));
    }

    /**
     * Constructs the user prompt containing actual problem information.
     */
    private String buildPrompt(Problem problem) {

        return """
                Generate a complete DSA revision review using the
                following problem information.

                ==============================
                PROBLEM INFORMATION
                ==============================

                Problem Name: %s
                Difficulty: %s
                Platform: %s
                Topic Tags: %s

                ==============================
                USER PERFORMANCE
                ==============================

                Number of Attempts: %s
                Time Taken (Minutes): %s
                Date Solved: %s

                ==============================
                PROBLEM DESCRIPTION / USER NOTES
                ==============================

                %s

                ==============================
                APPROVED TOPICS
                ==============================

                %s

                ==============================
                GENERATION REQUIREMENTS
                ==============================

                1. Analyze the problem description before selecting
                   the recommended algorithm.

                2. Explain the most efficient valid approach in
                   3 to 5 ordered conceptual steps.

                3. Identify the key mathematical or algorithmic
                   observation that makes the approach efficient.

                4. Explain time and auxiliary space complexity accurately.

                5. Identify 2 to 4 concrete problem-specific pitfalls.

                6. Generate exactly 3 actionable revision checklist items.

                7. Provide one concise revision takeaway.

                8. Generate one conceptual recall question.

                9. Recommend only topics from the approved topic list.

                10. Recommend a revision interval between 1 and 30 days.

                ==============================
                IMPORTANT FORMATTING RULES
                ==============================

                - Every numbered point MUST start on a separate line.
                - Use actual newline characters between numbered points.
                - Never combine multiple points into one paragraph.
                - Do not write inline numbered sequences.
                - Keep explanations concise but technically meaningful.
                - Do not generate HTML, Markdown tables, or code blocks.
                - Do not invent missing problem constraints or user mistakes.

                Follow the system instructions for every output field.
                """.formatted(
                clean(problem.getProblemName()),
                problem.getHardnessLevel(),
                clean(problem.getPlatform()),
                clean(problem.getTopic()),
                problem.getAttemptsTaken(),
                problem.getTimeTakenToSolve(),
                problem.getDateSolved(),
                clean(problem.getProblemDescription()),
                String.join(", ", APPROVED_TAGS)
        );
    }

    /**
     * Handles missing or blank string values.
     */
    private String clean(String value) {

        return value == null || value.isBlank()
                ? "Not provided"
                : value.trim();
    }

    /**
     * Validates mandatory AI-generated text fields.
     */
    private String requireText(String value, String fieldName) {

        if (value == null || value.isBlank()) {
            throw new AiReviewGenerationException(
                    "Gemini returned an incomplete "
                            + fieldName
                            + ". Please regenerate the review.",
                    null
            );
        }

        return value.trim();
    }

    /**
     * Custom exception for AI review generation failures.
     */
    public static class AiReviewGenerationException
            extends RuntimeException {

        public AiReviewGenerationException(
                String message,
                Throwable cause) {

            super(message, cause);
        }
    }
}
