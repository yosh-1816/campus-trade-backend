package com.example.campustradebackend.repository;

import com.example.campustradebackend.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    // 某人的通知（按时间倒序）
    List<Notification> findByReceiverIdOrderByCreateTimeDesc(Long receiverId);

    // 某人的未读通知
    List<Notification> findByReceiverIdAndReadFalseOrderByCreateTimeDesc(Long receiverId);

    // 未读数量
    long countByReceiverIdAndReadFalse(Long receiverId);
}
