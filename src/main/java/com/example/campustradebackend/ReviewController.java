package com.example.campustradebackend;

import com.example.campustradebackend.entity.Order;
import com.example.campustradebackend.entity.Review;
import com.example.campustradebackend.entity.User;
import com.example.campustradebackend.repository.OrderRepository;
import com.example.campustradebackend.repository.ReviewRepository;
import com.example.campustradebackend.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/review")
public class ReviewController {

    @Autowired private ReviewRepository reviewRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private UserRepository userRepository;

    // 发表评价
    @PostMapping
    public Map<String, Object> add(@RequestBody Review review, HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        review.setFromUserId(user.getId());
        review.setFromUserName(user.getUsername());
        Map<String, Object> res = new HashMap<>();
        Optional<Order> od = orderRepository.findById(review.getOrderId());
        if (od.isEmpty()) {
            res.put("code", 404); res.put("message", "订单不存在"); return res;
        }
        Order ord = od.get();
        if (!user.isAdmin()
                && !(user.getId().equals(ord.getBuyerId()) || user.getId().equals(ord.getSellerId()))) {
            res.put("code", 403); res.put("message", "无权评价他人的订单"); return res;
        }
        if (!"已完成".equals(od.get().getStatus())) {
            res.put("code", 400); res.put("message", "订单未完成，不能评价"); return res;
        }
        if (reviewRepository.findByOrderIdAndFromUserId(review.getOrderId(), review.getFromUserId()) != null) {
            res.put("code", 400); res.put("message", "你已经评价过这笔订单了"); return res;
        }
        reviewRepository.save(review);
        recalcCredit(review.getToUserId());
        res.put("code", 200); res.put("message", "评价成功");
        return res;
    }

    // 重算被评价人的信用分（所有评价星级的平均值，保留1位小数）
    private void recalcCredit(Long userId) {
        List<Review> list = reviewRepository.findByToUserId(userId);
        if (list.isEmpty()) return;
        double avg = list.stream().filter(r -> r.getRating() != null)
                .mapToInt(Review::getRating).average().orElse(5.0);
        Optional<User> u = userRepository.findById(userId);
        if (u.isPresent()) {
            User user = u.get();
            user.setCreditScore(Math.round(avg * 10) / 10.0);
            userRepository.save(user);
        }
    }

    // 查某订单的评价
    @GetMapping("/order/{orderId}")
    public List<Review> byOrder(@PathVariable Long orderId, HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        Optional<Order> od = orderRepository.findById(orderId);
        if (od.isPresent() && !user.isAdmin()
                && !(user.getId().equals(od.get().getBuyerId())
                     || user.getId().equals(od.get().getSellerId()))) {
            throw new AuthException(403, "无权查看该订单的评价");
        }
        return reviewRepository.findByOrderId(orderId);
    }

    // 查某用户收到的评价
    @GetMapping("/user/{userId}")
    public List<Review> byUser(@PathVariable Long userId) {
        return reviewRepository.findByToUserId(userId);
    }

    // 检查当前用户是否已评价某订单
    @GetMapping("/check")
    public Map<String, Object> check(@RequestParam Long orderId, @RequestParam Long fromUserId,
                                     HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        Map<String, Object> res = new HashMap<>();
        res.put("rated", reviewRepository.findByOrderIdAndFromUserId(orderId, user.getId()) != null);
        return res;
    }
}
