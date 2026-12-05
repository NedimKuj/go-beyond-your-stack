package com.nedkuj.pathwise.goal;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/** What a person is working towards: a role, a new stack or a project. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
    @JsonSubTypes.Type(value = RoleGoal.class, name = "ROLE"),
    @JsonSubTypes.Type(value = StackGoal.class, name = "STACK"),
    @JsonSubTypes.Type(value = ProjectGoal.class, name = "PROJECT")
})
public sealed interface Goal permits RoleGoal, StackGoal, ProjectGoal {
}
