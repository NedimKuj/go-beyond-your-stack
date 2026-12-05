package com.nedkuj.pathwise.goal;

public class UnknownRoleException extends RuntimeException {

    public UnknownRoleException(String roleId) {
        super("Unknown role '" + roleId + "'");
    }
}
