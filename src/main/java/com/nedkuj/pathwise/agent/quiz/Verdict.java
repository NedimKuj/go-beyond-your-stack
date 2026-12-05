package com.nedkuj.pathwise.agent.quiz;

/** How well one answer covers what the question asked for. */
public enum Verdict {
    CORRECT(1.0),
    PARTLY(0.5),
    MISSED(0.0);

    private final double points;

    Verdict(double points) {
        this.points = points;
    }

    public double points() {
        return points;
    }
}
