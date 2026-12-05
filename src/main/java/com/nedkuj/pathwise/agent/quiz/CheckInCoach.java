package com.nedkuj.pathwise.agent.quiz;

import com.nedkuj.pathwise.agent.FailureDrill;
import com.nedkuj.pathwise.agent.LlmGateway;
import com.nedkuj.pathwise.agent.LlmOutcome;
import com.nedkuj.pathwise.path.LearningPathService;
import com.nedkuj.pathwise.resource.LessonPlans;
import com.nedkuj.pathwise.skill.SkillGraph;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * The check-in before a step is marked done: three questions, then grades. Claude writes the
 * questions and grades the answers against key points it set; when it can't, questions come from
 * the step's lesson plan and answers are graded by the key words they mention. Two right answers
 * out of three (a partly right one counts half) mark the step done.
 */
@Service
public class CheckInCoach {

    static final double PASS_MARK = 2.0;

    private final LlmGateway llm;
    private final LearningPathService paths;
    private final LessonPlans lessons;
    private final SkillGraph graph;
    private final QuizStore quizzes;

    CheckInCoach(LlmGateway llm, LearningPathService paths, LessonPlans lessons, SkillGraph graph, QuizStore quizzes) {
        this.llm = llm;
        this.paths = paths;
        this.lessons = lessons;
        this.graph = graph;
        this.quizzes = quizzes;
    }

    /**
     * @throws com.nedkuj.pathwise.path.StepNotFoundException if the step is not on the path or already done
     * @throws com.nedkuj.pathwise.path.PrerequisitesNotDoneException if the step can't be done yet
     */
    public Quiz start(UUID profileId, int skillId, FailureDrill drill) {
        var step = paths.stepReadyToComplete(profileId, skillId);
        var plan = lessons.forSkill(skillId);
        var outcome = llm.ask(new QuestionsTask(step, plan), drill);
        var questions = switch (outcome) {
            case LlmOutcome.Answered<List<QuizQuestion>> answered -> answered.value();
            case LlmOutcome.FellBack<List<QuizQuestion>> fellBack -> LessonPlanQuiz.questions(step, plan);
        };
        var id = quizzes.put(profileId, skillId, questions);
        return new Quiz(id, step.skill(), questions.stream().map(QuizQuestion::text).toList(), outcome.provenance());
    }

    /**
     * Grades the answers; a pass marks the step done.
     *
     * @throws QuizNotFoundException if the quiz is unknown, answered already or expired
     */
    public QuizResult answer(UUID profileId, UUID quizId, List<String> answers, FailureDrill drill) {
        var quiz = quizzes.take(profileId, quizId).orElseThrow(() -> new QuizNotFoundException(quizId));
        var skill = graph.get(quiz.skillId()).ref();
        var outcome = llm.ask(new GradingTask(skill.name(), quiz.questions(), answers), drill);
        var verdicts = switch (outcome) {
            case LlmOutcome.Answered<List<Verdicted>> answered -> answered.value();
            case LlmOutcome.FellBack<List<Verdicted>> fellBack -> fallbackGrades(quiz.questions(), answers);
        };

        var graded = new ArrayList<GradedAnswer>();
        for (int i = 0; i < quiz.questions().size(); i++) {
            var answer = i < answers.size() ? answers.get(i).strip() : "";
            graded.add(new GradedAnswer(quiz.questions().get(i).text(), answer,
                    verdicts.get(i).verdict(), verdicts.get(i).feedback()));
        }
        double score = graded.stream().mapToDouble(answer -> answer.verdict().points()).sum();
        boolean passed = score >= PASS_MARK;
        var progress = passed ? paths.completeStep(profileId, quiz.skillId()) : null;
        return new QuizResult(skill, score, graded.size(), passed, graded, progress, outcome.provenance());
    }

    private static List<Verdicted> fallbackGrades(List<QuizQuestion> questions, List<String> answers) {
        var verdicts = new ArrayList<Verdicted>();
        for (int i = 0; i < questions.size(); i++) {
            verdicts.add(LessonPlanQuiz.grade(questions.get(i), i < answers.size() ? answers.get(i) : ""));
        }
        return verdicts;
    }
}
