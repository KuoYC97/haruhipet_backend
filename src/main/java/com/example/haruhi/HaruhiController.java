package com.example.haruhi;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HaruhiController {

    @GetMapping("/")
    public String home() {
        return "Hello, Haruhi! 伺服器已成功啟動。";
    }
}
