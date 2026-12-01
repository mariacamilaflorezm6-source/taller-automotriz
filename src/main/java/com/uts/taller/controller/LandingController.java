package com.uts.taller.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Página de aterrizaje pública (no requiere sesión). */
@Controller
public class LandingController {

    @GetMapping("/")
    public String landing() {
        return "landing";
    }
}
