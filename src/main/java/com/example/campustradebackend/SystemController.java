package com.example.campustradebackend;

import com.example.campustradebackend.entity.OperationLog;
import com.example.campustradebackend.repository.OperationLogRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/system")
public class SystemController {

    @Autowired
    private OperationLogRepository logRepository;

    // 记录操作日志（管理员）
    @PostMapping("/log")
    public Map<String, Object> addLog(@RequestBody OperationLog log, HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        Map<String, Object> res = new HashMap<>();
        log.setId(null);
        logRepository.save(log);
        res.put("code", 200);
        res.put("message", "记录成功");
        return res;
    }

    // 查询全部日志（管理员）
    @GetMapping("/logs")
    public List<OperationLog> listLogs(HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        return logRepository.findAll();
    }

    // 查某个用户的日志（管理员）
    @GetMapping("/logs/{userId}")
    public List<OperationLog> byUser(@PathVariable Long userId, HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        return logRepository.findByUserId(userId);
    }
}
