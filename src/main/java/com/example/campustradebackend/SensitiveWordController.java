package com.example.campustradebackend;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 敏感词相关接口：文本检测（公开）、词库查看与维护（仅管理员）。
 */
@RestController
@RequestMapping("/api/sensitive")
public class SensitiveWordController {

    @Autowired
    private SensitiveWordService sensitiveWordService;

    // 检测文本是否含敏感词
    @PostMapping("/check")
    public Map<String, Object> check(@RequestBody Map<String, String> body) {
        Map<String, Object> res = new HashMap<>();
        String text = body.get("text");
        Set<String> hits = sensitiveWordService.check(text);
        res.put("code", 200);
        res.put("hit", !hits.isEmpty());
        res.put("words", hits);
        return res;
    }

    // 查看词库（仅管理员）
    @GetMapping("/words")
    public Map<String, Object> words(HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        Map<String, Object> res = new HashMap<>();
        res.put("code", 200);
        res.put("data", sensitiveWordService.listWords());
        res.put("total", sensitiveWordService.size());
        return res;
    }

    // 新增敏感词（仅管理员）
    @PostMapping("/words")
    public Map<String, Object> addWord(@RequestParam String word, HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        Map<String, Object> res = new HashMap<>();
        boolean ok = sensitiveWordService.add(word);
        res.put("code", ok ? 200 : 400);
        res.put("message", ok ? "新增成功" : "敏感词不能为空");
        return res;
    }
}
