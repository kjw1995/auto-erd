package com.example.autoerd.controller;

import com.example.autoerd.enums.DatabaseType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ErdViewController {

    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("dbTypes", DatabaseType.values());
        return "index";
    }
}
