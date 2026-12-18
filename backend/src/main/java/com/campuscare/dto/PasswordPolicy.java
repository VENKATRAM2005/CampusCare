package com.campuscare.dto;

public final class PasswordPolicy {

    public static final String REGEX = "^(?=.*[A-Za-z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,100}$";
    public static final String MESSAGE =
            "Password must be at least 8 characters and include a letter, a digit, and a symbol";

    private PasswordPolicy() {
    }
}
