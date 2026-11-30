package com.loreapp.loreapp.service;

/** An error to show to the person: a code of messages*.properties and the values that go in it. */
public class ApiException extends RuntimeException {

    private final String code;
    private final transient Object[] args;

    public ApiException(String code, Object... args) {
        super(code);
        this.code = code;
        this.args = args;
    }

    public ApiException(String code, Throwable cause) {
        super(code, cause);
        this.code = code;
        this.args = new Object[0];
    }

    public String getCode() { return code; }
    public Object[] getArgs() { return args; }
}
