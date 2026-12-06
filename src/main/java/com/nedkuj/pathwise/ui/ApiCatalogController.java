package com.nedkuj.pathwise.ui;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The API catalog: every JSON endpoint grouped by what it is for, with what it takes, what it
 * returns and a "try it" form. Swagger UI renders springdoc's OpenAPI description in the app's look.
 */
@Controller
@Hidden
class ApiCatalogController {

    @GetMapping("/api")
    String catalog() {
        return "api-catalog";
    }
}
