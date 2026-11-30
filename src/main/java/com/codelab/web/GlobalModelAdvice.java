package com.codelab.web;

import com.codelab.config.CodeLabProperties;
import com.codelab.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Adds values every page needs (the signed-in user and the institution name) to every page's
 * model, so each controller does not have to.
 */
@ControllerAdvice
public class GlobalModelAdvice {

    private final CodeLabProperties properties;

    public GlobalModelAdvice(CodeLabProperties properties) {
        this.properties = properties;
    }

    @ModelAttribute("me")
    public CurrentUser me(@AuthenticationPrincipal CurrentUser me) {
        return me;
    }

    @ModelAttribute("institution")
    public String institution() {
        return properties.institution();
    }
}
