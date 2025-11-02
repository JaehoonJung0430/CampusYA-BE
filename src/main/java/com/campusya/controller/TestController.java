package com.campusya.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TestController {

    @GetMapping("/")
    public String healthCheck() {
        return "CampusYa Backend is Running! Swagger is at /swagger-ui/index.html";
    }
}