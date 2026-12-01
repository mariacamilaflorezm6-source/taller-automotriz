package com.uts.taller.controller;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginController {

    private final boolean demo;

    public LoginController(Environment entorno) {
        // Los atajos con usuario y clave solo existen en dev y neon (donde corre el DataSeeder).
        this.demo = entorno.acceptsProfiles(Profiles.of("dev", "neon"));
    }

    @GetMapping("/login")
    public String login(Model model) {
        model.addAttribute("demo", demo);
        return "login";
    }
}
