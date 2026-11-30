package com.sarkarihub.web.admin;

import java.util.stream.Collectors;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Small helpers shared by the admin controllers. */
final class AdminSupport {
    private AdminSupport() {}

    static void flashErrors(RedirectAttributes ra, BindingResult br) {
        ra.addFlashAttribute("error", br.getAllErrors().stream()
            .map(e -> e.getDefaultMessage()).collect(Collectors.joining("; ")));
    }
}
