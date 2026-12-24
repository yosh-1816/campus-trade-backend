package com.example.campustradebackend.repository;

import com.example.campustradebackend.entity.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByOrderId(Long orderId);                        // 某订单的评价
    List<Review> findByToUserId(Long toUserId);                      // 某人收到的评价
    Review findByOrderIdAndFromUserId(Long orderId, Long fromUserId); // 防重复评价
}
