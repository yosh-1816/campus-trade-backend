package com.example.campustradebackend;

import com.example.campustradebackend.entity.Notification;
import com.example.campustradebackend.repository.NotificationRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/notification")
public class NotificationController {

    @Autowired
    private NotificationRepository notificationRepository;

    // 我的通知列表
    @GetMapping("/{userId}")
    public List<Notification> byUser(@PathVariable Long userId, HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, userId);
        return notificationRepository.findByReceiverIdOrderByCreateTimeDesc(userId);
    }

    // 我的未读通知
    @GetMapping("/unread/{userId}")
    public List<Notification> unread(@PathVariable Long userId, HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, userId);
        return notificationRepository.findByReceiverIdAndReadFalseOrderByCreateTimeDesc(userId);
    }

    // 未读数量
    @GetMapping("/unread/count/{userId}")
    public Map<String, Object> unreadCount(@PathVariable Long userId, HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, userId);
        Map<String, Object> res = new HashMap<>();
        res.put("count", notificationRepository.countByReceiverIdAndReadFalse(userId));
        return res;
    }

    // 单条标记已读：只能操作自己的通知
    @PatchMapping("/{id}/read")
    public Map<String, Object> markRead(@PathVariable Long id, HttpServletRequest request) {
        Map<String, Object> res = new HashMap<>();
        Optional<Notification> n = notificationRepository.findById(id);
        if (n.isEmpty()) {
            res.put("code", 404);
            res.put("message", "通知不存在");
            return res;
        }
        AuthGuard.requireSelfOrAdmin(request, n.get().getReceiverId());
        Notification note = n.get();
        note.setRead(true);
        notificationRepository.save(note);
        res.put("code", 200);
        res.put("message", "已标记为已读");
        return res;
    }

    // 全部标记已读
    @PostMapping("/read-all/{userId}")
    public Map<String, Object> markAllRead(@PathVariable Long userId, HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, userId);
        Map<String, Object> res = new HashMap<>();
        List<Notification> list = notificationRepository.findByReceiverIdAndReadFalseOrderByCreateTimeDesc(userId);
        for (Notification n : list) {
            n.setRead(true);
        }
        notificationRepository.saveAll(list);
        res.put("code", 200);
        res.put("message", "已全部标记为已读");
        res.put("count", list.size());
        return res;
    }

    // 删除通知：只能删除自己的通知
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id, HttpServletRequest request) {
        Map<String, Object> res = new HashMap<>();
        Optional<Notification> n = notificationRepository.findById(id);
        if (n.isEmpty()) {
            res.put("code", 404);
            res.put("message", "通知不存在");
            return res;
        }
        AuthGuard.requireSelfOrAdmin(request, n.get().getReceiverId());
        notificationRepository.deleteById(id);
        res.put("code", 200);
        res.put("message", "删除成功");
        return res;
    }
}
