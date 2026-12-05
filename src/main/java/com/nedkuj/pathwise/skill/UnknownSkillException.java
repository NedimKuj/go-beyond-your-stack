package com.nedkuj.pathwise.skill;

public class UnknownSkillException extends RuntimeException {

    public UnknownSkillException(int skillId) {
        super("Unknown skill id " + skillId);
    }
}
