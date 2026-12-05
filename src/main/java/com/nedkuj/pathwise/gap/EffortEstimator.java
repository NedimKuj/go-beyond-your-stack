package com.nedkuj.pathwise.gap;

import com.nedkuj.pathwise.skill.Level;
import com.nedkuj.pathwise.skill.Skill;
import org.springframework.stereotype.Component;

/**
 * Estimates the hours to move a skill between two levels. Experienced developers pick up new
 * skills faster, so overall years of experience shorten every estimate a little.
 */
@Component
public class EffortEstimator {

    public int hours(Skill skill, Level from, Level to, int yearsOfExperience) {
        int units = from.effortUnitsTo(to);
        if (units == 0) {
            return 0;
        }
        return Math.max(1, (int) Math.round(skill.baseHours() * units * experienceFactor(yearsOfExperience)));
    }

    static double experienceFactor(int yearsOfExperience) {
        if (yearsOfExperience >= 5) {
            return 0.8;
        }
        if (yearsOfExperience >= 2) {
            return 0.9;
        }
        return 1.0;
    }
}
