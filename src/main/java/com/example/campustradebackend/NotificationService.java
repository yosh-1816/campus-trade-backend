package com.example.campustradebackend;

import com.example.campustradebackend.entity.Notification;
import com.example.campustradebackend.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    // 通用：给某人发一条通知
    public void send(Long receiverId, String receiverName, String type, String title, String content, Long bizId) {
        if (receiverId == null) return;   // 接收人未知则跳过
        Notification n = new Notification();
        n.setReceiverId(receiverId);
        n.setReceiverName(receiverName);
        n.setType(type);
        n.setTitle(title);
        n.setContent(content);
        n.setBizId(bizId);
        n.setRead(false);
        notificationRepository.save(n);
    }
}
