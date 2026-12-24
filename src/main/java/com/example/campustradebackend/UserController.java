package com.example.campustradebackend;

import com.example.campustradebackend.entity.Favorite;
import com.example.campustradebackend.entity.Goods;
import com.example.campustradebackend.entity.Order;
import com.example.campustradebackend.entity.Review;
import com.example.campustradebackend.entity.User;
import com.example.campustradebackend.repository.FavoriteRepository;
import com.example.campustradebackend.repository.GoodsRepository;
import com.example.campustradebackend.repository.OrderRepository;
import com.example.campustradebackend.repository.ReviewRepository;
import com.example.campustradebackend.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/user")
public class UserController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private GoodsRepository goodsRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private AuthService authService;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private FavoriteRepository favoriteRepository;

    // 注册接口
    @PostMapping("/register")
    public String register(@RequestBody User user) {
        if (userRepository.findByUsername(user.getUsername()).isPresent()) {
            return "注册失败：用户名已存在！";
        }
        userRepository.save(user);
        return "注册成功！";
    }

    // 登录接口
    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody User user) {
        Map<String, Object> response = new HashMap<>();
        var dbUser = userRepository.findByUsername(user.getUsername());

        if (dbUser.isPresent() && dbUser.get().getPassword().equals(user.getPassword())) {
            if (Boolean.TRUE.equals(dbUser.get().getFrozen())) {
                response.put("code", 403);
                response.put("message", "账号已被冻结，无法登录"
                        + (dbUser.get().getFreezeReason() != null && !dbUser.get().getFreezeReason().trim().isEmpty()
                           ? "（原因：" + dbUser.get().getFreezeReason() + "）" : "")
                        + "，请联系管理员");
                return response;
            }
            response.put("code", 200);
            response.put("message", "登录成功！");
            response.put("userId", dbUser.get().getId());
            response.put("creditScore", dbUser.get().getCreditScore());
            String role = (dbUser.get().getRole() == null || dbUser.get().getRole().isEmpty())
                    ? "USER" : dbUser.get().getRole();
            response.put("role", role);
            // 后端签发会话 token，后续接口凭 token 识别身份，不信任前端传来的 role
            response.put("token", authService.login(dbUser.get().getId(), dbUser.get().getUsername(), role));
        } else {
            response.put("code", 400);
            response.put("message", "用户名或密码错误！");
        }
        return response;
    }
    // 退出登录：注销后端会话
    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletRequest request) {
        String token = request.getHeader(AuthInterceptor.TOKEN_HEADER);
        if (token == null || token.isBlank()) token = request.getParameter("token");
        authService.logout(token);
        Map<String, Object> res = new HashMap<>();
        res.put("code", 200);
        res.put("message", "已退出登录");
        return res;
    }

    // 用户总数（首页统计，公开）
    @GetMapping("/count")
    public Map<String, Object> count() {
        Map<String, Object> res = new HashMap<>();
        res.put("count", userRepository.count());
        return res;
    }

    // 查询所有用户（管理用）
    @GetMapping("/list")
    public java.util.List<User> listAll(HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        return userRepository.findAll();
    }

    // 按 id 查用户：本人或管理员可看（信用分展示需要）
    @GetMapping("/{id}")
    public User detail(@PathVariable Long id, HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, id);
        return userRepository.findById(id).orElse(null);
    }

    // 查询交易对方信用分：仅需登录，不返回密码等完整用户信息
    @GetMapping("/{id}/credit")
    public Map<String, Object> credit(@PathVariable Long id, HttpServletRequest request) {
        AuthGuard.require(request);
        Map<String, Object> response = new HashMap<>();
        return userRepository.findById(id).map(user -> {
            response.put("id", user.getId());
            response.put("creditScore", user.getCreditScore() == null ? 5.0 : user.getCreditScore());
            return response;
        }).orElseGet(() -> {
            response.put("code", 404);
            response.put("message", "用户不存在");
            return response;
        });
    }

    // 修改用户信息（含角色）
    @PutMapping("/{id}")
    public java.util.Map<String, Object> update(@PathVariable Long id, @RequestBody User input,
                                                HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        java.util.Map<String, Object> res = new java.util.HashMap<>();
        var old = userRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "用户不存在");
            return res;
        }
        User u = old.get();
        if (input.getUsername() != null) u.setUsername(input.getUsername());
        if (input.getPassword() != null) u.setPassword(input.getPassword());
        if (input.getRole() != null) u.setRole(input.getRole());
        userRepository.save(u);
        res.put("code", 200);
        res.put("message", "修改成功");
        return res;
    }

    // 管理员冻结 / 解冻账号：冻结时自动下架该用户在售商品
    @PatchMapping("/{id}/freeze")
    public Map<String, Object> freeze(@PathVariable Long id,
                                      @RequestParam boolean frozen,
                                      @RequestParam(required = false, defaultValue = "") String reason,
                                      @RequestParam(required = false, defaultValue = "") String role,
                                      @RequestParam(required = false, defaultValue = "管理员") String operatorName,
                                      HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        Map<String, Object> res = new HashMap<>();
        Optional<User> old = userRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "用户不存在");
            return res;
        }
        User u = old.get();
        if ("ADMIN".equals(u.getRole())) {
            res.put("code", 400);
            res.put("message", "不能冻结管理员账号");
            return res;
        }
        int unlisted = 0;
        if (frozen) {
            u.setFrozen(true);
            u.setFreezeReason(reason == null || reason.trim().isEmpty() ? "违反平台规定" : reason.trim());
            u.setFreezeTime(LocalDateTime.now());
            // 冻结后其商品立即停止售卖（下架而非删除，便于后续申诉恢复）
            List<Goods> onSale = goodsRepository.findBySellerId(id);
            for (Goods g : onSale) {
                if ("在售".equals(g.getStatus())) {
                    g.setStatus("已下架");
                    goodsRepository.save(g);
                    unlisted++;
                }
            }
            notificationService.send(id, u.getUsername(), "SYSTEM",
                    "账号冻结通知",
                    "你的账号已被冻结：" + u.getFreezeReason() + "。如有疑问请联系管理员。",
                    id);
        } else {
            u.setFrozen(false);
            u.setFreezeReason(null);
            u.setFreezeTime(null);
            notificationService.send(id, u.getUsername(), "SYSTEM",
                    "账号解冻通知",
                    "你的账号已恢复正常，可以继续使用。商品如需售卖请重新上架。",
                    id);
        }
        userRepository.save(u);
        res.put("code", 200);
        res.put("message", frozen
                ? "账号已冻结" + (unlisted > 0 ? "，已自动下架 " + unlisted + " 件在售商品" : "")
                : "账号已解冻");
        res.put("data", u);
        return res;
    }

    // 管理员查看用户发布记录（商品）
    @GetMapping("/{id}/posts")
    public Map<String, Object> posts(@PathVariable Long id,
                                     @RequestParam(required = false, defaultValue = "") String role,
                                     HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        Map<String, Object> res = new HashMap<>();
        Optional<User> u = userRepository.findById(id);
        if (u.isEmpty()) {
            res.put("code", 404);
            res.put("message", "用户不存在");
            return res;
        }
        List<Goods> posts = new ArrayList<>(goodsRepository.findBySellerId(id));
        posts.sort(Comparator.comparing(Goods::getId, Comparator.nullsLast(Comparator.reverseOrder())));
        res.put("code", 200);
        res.put("data", posts);
        res.put("total", posts.size());
        res.put("username", u.get().getUsername());
        return res;
    }

    // 删除用户（关联保护：存在订单/商品/评价/收藏时禁止删除，避免孤儿数据）
    @DeleteMapping("/{id}")
    public java.util.Map<String, Object> delete(@PathVariable Long id, HttpServletRequest request) {
        AuthGuard.requireAdmin(request);
        java.util.Map<String, Object> res = new java.util.HashMap<>();

        List<String> relations = new ArrayList<>();
        int orderCount = orderRepository.findByBuyerIdOrSellerId(id, id).size();
        if (orderCount > 0) relations.add(orderCount + " 条订单");
        int goodsCount = goodsRepository.findBySellerId(id).size();
        if (goodsCount > 0) relations.add(goodsCount + " 件商品");
        int favoriteCount = favoriteRepository.findByUserId(id).size();
        if (favoriteCount > 0) relations.add(favoriteCount + " 条收藏");
        long reviewCount = reviewRepository.findAll().stream()
                .filter(r -> id.equals(r.getFromUserId()) || id.equals(r.getToUserId())).count();
        if (reviewCount > 0) relations.add(reviewCount + " 条评价");

        if (!relations.isEmpty()) {
            res.put("code", 400);
            res.put("message", "该用户存在关联数据（" + String.join("、", relations)
                    + "），禁止删除；请先处理相关数据");
            return res;
        }

        userRepository.deleteById(id);
        res.put("code", 200);
        res.put("message", "删除成功");
        return res;
    }

}