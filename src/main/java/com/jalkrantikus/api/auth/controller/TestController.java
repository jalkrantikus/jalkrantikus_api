package com.jalkrantikus.api.auth.controller;

import com.jalkrantikus.api.auth.dto.AuthDtos;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/test")
public class TestController {

    @GetMapping("/hello")
    public String send() {
        return "hello";
    }
}
