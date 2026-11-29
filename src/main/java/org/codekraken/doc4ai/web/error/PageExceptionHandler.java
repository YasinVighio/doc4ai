package org.codekraken.doc4ai.web.error;

import org.codekraken.doc4ai.web.dto.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.ModelAndView;

import lombok.extern.slf4j.Slf4j;

/** Shows the error page with the right status for exceptions raised by the Thymeleaf pages. */
@Slf4j
@ControllerAdvice(basePackages = "org.codekraken.doc4ai.web.page")
class PageExceptionHandler {

    @ExceptionHandler(Exception.class)
    ModelAndView handle(Exception exception) {
        ApiError error = ErrorMapper.map(exception);
        if (HttpStatus.INTERNAL_SERVER_ERROR.value() == error.status()) {
            log.error("Unexpected error on a page", exception);
        }

        ModelAndView page = new ModelAndView("error");
        page.setStatus(HttpStatus.valueOf(error.status()));
        page.addObject("error", error);
        return page;
    }
}
