package com.codelab.service;

/**
 * A rule was broken in a way the user can fix, e.g. "The deadline has passed" or "That join code
 * does not exist". The message is written for the person using the site and is shown to them.
 */
public class CodeLabException extends RuntimeException {

    public CodeLabException(String message) {
        super(message);
    }
}
