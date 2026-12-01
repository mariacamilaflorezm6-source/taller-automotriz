package com.uts.taller.config;

import com.uts.taller.domain.ReglaNegocioException;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Único punto donde se muestran los errores de regla de negocio. */
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ReglaNegocioException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public String reglaNegocio(ReglaNegocioException ex, Model model) {
        model.addAttribute("mensaje", ex.getMessage());
        return "error/regla";
    }
}
