package com.campusya.controller;

import com.campusya.dto.home.HomeResponseDto;
import com.campusya.service.HomeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/home")
public class HomeController {

    private final HomeService homeService;

    @GetMapping
    public ResponseEntity<HomeResponseDto> getHomeInfo() {
        HomeResponseDto response = homeService.getHomeInfo();
        return ResponseEntity.ok(response);
    }
}