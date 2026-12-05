package com.nedkuj.pathwise.agent.eval;

import com.nedkuj.pathwise.agent.InvalidLlmOutputException;
import com.nedkuj.pathwise.agent.LlmTask;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Wraps a task to count the answers its checks see and reject, so an eval can tell how often the
 * model invented or broke something even when a retry or the backup saved the answer.
 */
final class CountingTask<A, R> implements LlmTask<A, R> {

    private final LlmTask<A, R> task;
    private final AtomicInteger checked = new AtomicInteger();
    private final AtomicInteger rejected = new AtomicInteger();

    CountingTask(LlmTask<A, R> task) {
        this.task = task;
    }

    int checked() {
        return checked.get();
    }

    int rejected() {
        return rejected.get();
    }

    @Override
    public R check(A answer) {
        checked.incrementAndGet();
        try {
            return task.check(answer);
        } catch (InvalidLlmOutputException e) {
            rejected.incrementAndGet();
            throw e;
        }
    }

    @Override
    public String name() {
        return task.name();
    }

    @Override
    public Class<A> answerType() {
        return task.answerType();
    }

    @Override
    public String instructions() {
        return task.instructions();
    }

    @Override
    public String input() {
        return task.input();
    }

    @Override
    public String inventedAnswer() {
        return task.inventedAnswer();
    }

    @Override
    public String fallbackNote() {
        return task.fallbackNote();
    }
}
