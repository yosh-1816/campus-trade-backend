package com.example.campustradebackend; // 注意看这行是不是跟你左目录的包名一模一样

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TestController {
    @GetMapping("/hello")
    public String hello() {
        return "Hello World! 我的后端跑起来啦！";
    }
}