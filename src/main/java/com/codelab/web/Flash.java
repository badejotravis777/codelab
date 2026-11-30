package com.codelab.web;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * One-time messages ("Course created", "The deadline has passed") shown at the top of the next page.
 * "Flash" attributes survive exactly one redirect, then disappear.
 */
final class Flash {

    private Flash() {
    }

    static void success(RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute("flashSuccess", message);
    }

    static void error(RedirectAttributes redirect, String message) {
        redirect.addFlashAttribute("flashError", message);
    }
}
