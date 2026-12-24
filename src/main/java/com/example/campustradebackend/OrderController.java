package com.example.campustradebackend;

import com.example.campustradebackend.entity.Goods;
import com.example.campustradebackend.entity.Order;
import com.example.campustradebackend.repository.GoodsRepository;
import com.example.campustradebackend.repository.OrderRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import java.util.*;

@RestController
@RequestMapping("/api/order")
public class OrderController {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private GoodsRepository goodsRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private FrozenUserGuard frozenGuard;

    // 下单（防超卖：事务 + 悲观锁）
    @Transactional
    @PostMapping
    public Map<String, Object> create(@RequestBody Order order, HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        // 买家身份以会话为准，防止伪造 buyerId / buyerName
        order.setBuyerId(user.getId());
        order.setBuyerName(user.getUsername());

        Map<String, Object> res = new HashMap<>();

        // 0. 冻结账号禁止下单（买家）
        String blocked = frozenGuard.check(order.getBuyerId());
        if (blocked != null) {
            res.put("code", 403);
            res.put("message", blocked);
            return res;
        }

        // 1. 悲观锁锁定商品行：同一商品的下单请求在此串行排队，避免并发超卖
        Optional<Goods> goodsOpt = goodsRepository.findByIdForUpdate(order.getGoodsId());
        if (goodsOpt.isEmpty()) {
            res.put("code", 404);
            res.put("message", "商品不存在");
            return res;
        }
        Goods goods = goodsOpt.get();

        // 1.5 冻结账号禁止出售（卖家）
        String sellerBlocked = frozenGuard.check(goods.getSellerId());
        if (sellerBlocked != null) {
            res.put("code", 403);
            res.put("message", "该商品发布者账号已被冻结，无法下单");
            return res;
        }

        // 1.6 禁止购买自己发布的商品（买家 ID+昵称 与卖家双校验，防历史 userId 复用误判）
        if (isSameUser(order.getBuyerId(), order.getBuyerName(), goods.getSellerId(), goods.getSellerName())) {
            res.put("code", 400);
            res.put("message", "不能购买自己发布的商品");
            return res;
        }

        // 2. 锁内校验库存状态：只有"在售"才允许下单
        if (!"在售".equals(goods.getStatus())) {
            res.put("code", 400);
            res.put("message", "商品已下架或已售出，无法下单");
            return res;
        }

        // 3. 二次校验：该商品是否已有有效订单（待付款/已付款/待收货/已完成/待退款）
        //    防止历史脏数据或手工改状态导致一件多卖
        List<Order> existOrders = orderRepository.findByGoodsId(order.getGoodsId());
        for (Order ex : existOrders) {
            String st = ex.getStatus();
            if (!"已取消".equals(st) && !"已退款".equals(st)) {
                res.put("code", 400);
                res.put("message", "该商品已被占用，请勿重复下单");
                return res;
            }
        }

        // 4. 创建订单
        order.setId(null);
        order.setGoodsTitle(goods.getTitle());
        order.setPrice(goods.getPrice());
        order.setSellerId(goods.getSellerId());
        order.setSellerName(goods.getSellerName());
        order.setStatus("待付款");
        Order saved = orderRepository.save(order);

        // 5. 扣减库存：商品标记为"已售出"（同一事务内，与订单创建原子提交）
        goods.setStatus("已售出");
        goodsRepository.save(goods);

        // 6. 通知卖家：有新订单
        notificationService.send(goods.getSellerId(), goods.getSellerName(), "ORDER",
                "新订单提醒",
                order.getBuyerName() + " 购买了你的「" + goods.getTitle() + "」，请及时处理",
                saved.getId());

        res.put("code", 200);
        res.put("message", "下单成功");
        res.put("data", saved);
        return res;
    }

    // 我买到的
    @GetMapping("/buyer/{buyerId}")
    public List<Order> byBuyer(@PathVariable Long buyerId, HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, buyerId);
        return orderRepository.findByBuyerId(buyerId);
    }

    // 我卖出的
    @GetMapping("/seller/{sellerId}")
    public List<Order> bySeller(@PathVariable Long sellerId, HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, sellerId);
        return orderRepository.findBySellerId(sellerId);
    }

    // 订单列表：管理员看全部，普通用户只看与自己相关的（我买的 或 我卖的）
    @GetMapping
    public List<Order> listAll(@RequestParam(required = false) Long userId,
                               @RequestParam(required = false) String userName,
                               @RequestParam(required = false, defaultValue = "USER") String role,
                               HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        // 身份与角色完全以会话为准，忽略请求参数，防止改 role=ADMIN 看全站订单
        userId = user.getId();
        userName = user.getUsername();
        role = user.getRole();
        if (user.isAdmin()) {
            return orderRepository.findAll();
        }
        if (userId == null) {
            return java.util.Collections.emptyList();
        }
        List<Order> mine = new ArrayList<>();
        for (Order o : orderRepository.findByBuyerIdOrSellerId(userId, userId)) {
            if (belongsTo(o, userId, userName)) mine.add(o);
        }
        return mine;
    }

    // 归属判断：ID 必须匹配，且订单里记录的用户名也要与当前用户一致。
    // 防止历史账号删除后其 userId 被新用户复用，导致旧订单串给新用户。
    // 兼容历史脏数据：订单里名字为空时，仅凭 ID 判断（老数据未记录昵称）。
    private boolean belongsTo(Order o, Long userId, String userName) {
        if (userId == null) return false;
        boolean idMatch = userId.equals(o.getBuyerId()) || userId.equals(o.getSellerId());
        if (!idMatch) return false;
        boolean buyerSide = userId.equals(o.getBuyerId());
        String recordedName = buyerSide ? o.getBuyerName() : o.getSellerName();
        if (recordedName == null || recordedName.trim().isEmpty()) return true;  // 老数据无昵称，仅凭 ID
        return userName != null && userName.equals(recordedName);
    }

    // 判断两个身份是否同一人：ID 必须匹配，且昵称冲突时以昵称不同为准（防历史 userId 复用）
    // 昵称任一为空则仅凭 ID 判断（兼容未记录昵称的老数据）
    private boolean isSameUser(Long idA, String nameA, Long idB, String nameB) {
        if (idA == null || idB == null || !idA.equals(idB)) return false;
        boolean aEmpty = nameA == null || nameA.trim().isEmpty();
        boolean bEmpty = nameB == null || nameB.trim().isEmpty();
        if (aEmpty || bEmpty) return true;              // 老数据无昵称，仅凭 ID
        return nameA.equals(nameB);                       // 都有昵称时必须一致
    }

    // 归属校验：管理员放行；普通用户必须是订单的买家或卖家（ID+用户名双重校验）
    private String checkOwner(Order o, Long userId, String userName, String role) {
        if ("ADMIN".equalsIgnoreCase(role)) return null;
        if (userId == null) return "无法确认当前用户身份，请重新登录";
        if (belongsTo(o, userId, userName)) return null;
        return "无权操作他人的订单";
    }

    // 订单详情
    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable Long id, HttpServletRequest request) {
        Map<String, Object> res = new HashMap<>();
        Optional<Order> order = orderRepository.findById(id);
        if (order.isEmpty()) {
            res.put("code", 404);
            res.put("message", "订单不存在");
            return res;
        }
        AuthService.SessionUser user = AuthGuard.require(request);
        String denied = checkOwner(order.get(), user.getId(), user.getUsername(), user.getRole());
        if (denied != null) {
            res.put("code", 403);
            res.put("message", denied);
            return res;
        }
        res.put("code", 200);
        res.put("data", order.get());
        return res;
    }

    // 模拟支付：待付款 → 已付款（模拟收银台确认，不涉及真实资金）
    @Transactional
    @PostMapping("/{id}/pay")
    public Map<String, Object> pay(@PathVariable Long id,
                                   @RequestParam(required = false, defaultValue = "微信支付") String payMethod,
                                   @RequestParam(required = false) Long buyerId,
                                   @RequestParam(required = false) String buyerName,
                                   HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        buyerId = user.getId();
        buyerName = user.getUsername();
        Map<String, Object> res = new HashMap<>();

        // 锁定订单行，防止并发重复支付
        Optional<Order> old = orderRepository.findByIdForUpdate(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "订单不存在");
            return res;
        }
        Order o = old.get();

        boolean canPay = buyerId != null && buyerId.equals(o.getBuyerId())
                && (o.getBuyerName() == null || o.getBuyerName().trim().isEmpty()
                    || (buyerName != null && buyerName.equals(o.getBuyerName())));
        if (buyerId != null && !canPay) {
            res.put("code", 403);
            res.put("message", "只能支付自己的订单");
            return res;
        }
        String blocked = frozenGuard.check(o.getBuyerId());
        if (blocked != null) {
            res.put("code", 403);
            res.put("message", blocked);
            return res;
        }
        if (!"待付款".equals(o.getStatus())) {
            res.put("code", 400);
            res.put("message", "订单已支付或当前状态不能支付");
            return res;
        }

        String method = (payMethod == null || payMethod.trim().isEmpty()) ? "微信支付" : payMethod.trim();
        String payNo = "MY" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        o.setStatus("已付款");
        o.setPayMethod(method);
        o.setPayNo(payNo);
        o.setPayTime(LocalDateTime.now());
        orderRepository.save(o);

        // 通知卖家：买家已付款
        notificationService.send(o.getSellerId(), o.getSellerName(), "PAY",
                "买家已付款",
                o.getBuyerName() + " 已通过" + method + "支付「" + o.getGoodsTitle() + "」，请及时处理",
                o.getId());

        res.put("code", 200);
        res.put("message", "支付成功（模拟支付，未产生真实扣款）");
        res.put("data", o);
        return res;
    }

    // 合法状态流转白名单：键为当前状态，值为允许流转到的下一状态
    // 待付款→已付款 只能走 /pay；取消走 DELETE；退款走 /refund + /audit，均不经此接口
    private static final Map<String, Set<String>> ALLOWED_TRANSITIONS = new HashMap<>();
    static {
        ALLOWED_TRANSITIONS.put("已付款", Set.of("待收货"));   // 发货
        ALLOWED_TRANSITIONS.put("待收货", Set.of("已完成"));   // 确认收货
    }
    // 终态：不允许再流转（退款/取消均通过各自独立接口处理）
    private static final Set<String> TERMINAL_STATUS = Set.of("已完成", "已退款", "已取消", "待退款");

    // 状态流转：待付款 → 已付款 → 待收货 → 已完成 / 已取消
    @PatchMapping("/{id}/status")
    public Map<String, Object> changeStatus(@PathVariable Long id, @RequestParam String status,
                                            @RequestParam(required = false) Long userId,
                                            @RequestParam(required = false) String userName,
                                            @RequestParam(required = false, defaultValue = "USER") String role,
                                            HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        userId = user.getId();
        userName = user.getUsername();
        role = user.getRole();
        Map<String, Object> res = new HashMap<>();
        Optional<Order> old = orderRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "订单不存在");
            return res;
        }
        Order o = old.get();
        String denied = checkOwner(o, userId, userName, role);
        if (denied != null) {
            res.put("code", 403);
            res.put("message", denied);
            return res;
        }
        String cur = o.getStatus();
        // 状态机校验：只接受白名单内的一步流转，禁止跳跃、回退与终态流转
        if (TERMINAL_STATUS.contains(cur)) {
            res.put("code", 400);
            res.put("message", "订单已处于「" + cur + "」状态，不能再修改");
            return res;
        }
        Set<String> allowed = ALLOWED_TRANSITIONS.get(cur);
        if (allowed == null || !allowed.contains(status)) {
            res.put("code", 400);
            res.put("message", "非法状态流转：「" + cur + "」不能直接变更为「" + status + "」");
            return res;
        }
        boolean admin = "ADMIN".equalsIgnoreCase(role);
        // 发货：已付款 → 待收货，只有卖家可以操作
        if ("已付款".equals(cur) && "待收货".equals(status)) {
            boolean isSeller = userId != null && userId.equals(o.getSellerId())
                    && (o.getSellerName() == null || o.getSellerName().trim().isEmpty()
                        || (userName != null && userName.equals(o.getSellerName())));
            if (!admin && !isSeller) {
                res.put("code", 403);
                res.put("message", "只有卖家可以发货");
                return res;
            }
        }
        // 确认收货：待收货 → 已完成，只有买家可以操作
        if ("待收货".equals(cur) && "已完成".equals(status)) {
            boolean isBuyer = userId != null && userId.equals(o.getBuyerId())
                    && (o.getBuyerName() == null || o.getBuyerName().trim().isEmpty()
                        || (userName != null && userName.equals(o.getBuyerName())));
            if (!admin && !isBuyer) {
                res.put("code", 403);
                res.put("message", "只有买家可以确认收货");
                return res;
            }
        }
        o.setStatus(status);
        orderRepository.save(o);
        res.put("code", 200);
        res.put("message", "订单状态已更新");
        return res;
    }

    // 释放库存：若某商品已无有效订单占用，则把它从"已售出"恢复为"在售"
    private void releaseStock(Long goodsId) {
        if (goodsId == null) return;
        Optional<Goods> goodsOpt = goodsRepository.findById(goodsId);
        if (goodsOpt.isEmpty()) return;
        Goods goods = goodsOpt.get();
        if (!"已售出".equals(goods.getStatus())) return;   // 只释放被售出的
        List<Order> orders = orderRepository.findByGoodsId(goodsId);
        boolean occupied = false;
        for (Order o : orders) {
            String st = o.getStatus();
            if (!"已取消".equals(st) && !"已退款".equals(st)) {
                occupied = true;   // 仍有有效订单占用
                break;
            }
        }
        if (!occupied) {
            goods.setStatus("在售");
            goodsRepository.save(goods);
        }
    }

    // 取消订单（释放库存）
    @Transactional
    @DeleteMapping("/{id}")
    public Map<String, Object> cancel(@PathVariable Long id,
                                      @RequestParam(required = false) Long userId,
                                      @RequestParam(required = false) String userName,
                                      @RequestParam(required = false, defaultValue = "USER") String role,
                                      HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        userId = user.getId();
        userName = user.getUsername();
        role = user.getRole();
        Map<String, Object> res = new HashMap<>();
        Optional<Order> old = orderRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "订单不存在");
            return res;
        }
        String denied = checkOwner(old.get(), userId, userName, role);
        if (denied != null) {
            res.put("code", 403);
            res.put("message", denied);
            return res;
        }
        Long goodsId = old.get().getGoodsId();
        orderRepository.deleteById(id);
        releaseStock(goodsId);   // 删除后若无其他有效订单，商品恢复在售
        res.put("code", 200);
        res.put("message", "订单已删除");
        return res;
    }

    // 申请退款（买家）
    @PostMapping("/{id}/refund")
    public Map<String, Object> applyRefund(@PathVariable Long id,
                                           @RequestParam String reason,
                                           @RequestParam(required = false) Long userId,
                                           @RequestParam(required = false) String userName,
                                           @RequestParam(required = false, defaultValue = "USER") String role,
                                           HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        userId = user.getId();
        userName = user.getUsername();
        role = user.getRole();
        Map<String, Object> res = new HashMap<>();
        Optional<Order> old = orderRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "订单不存在");
            return res;
        }
        Order o = old.get();
        String denied = checkOwner(o, userId, userName, role);
        if (denied != null) {
            res.put("code", 403);
            res.put("message", denied);
            return res;
        }
        if (!"已付款".equals(o.getStatus()) && !"待收货".equals(o.getStatus())
                && !"已完成".equals(o.getStatus())) {
            res.put("code", 400);
            res.put("message", "当前状态不能申请退款");
            return res;
        }
        o.setPreRefundStatus(o.getStatus());   // 记住原状态，拒绝时恢复
        o.setStatus("待退款");
        o.setRefundReason(reason);
        o.setRefundTime(LocalDateTime.now());
        o.setHandleResult(null);
        orderRepository.save(o);
        res.put("code", 200);
        res.put("message", "退款申请已提交，等待卖家审核");
        return res;
    }

    // 审核退款（卖家）
    @Transactional
    @PostMapping("/{id}/audit")
    public Map<String, Object> auditRefund(@PathVariable Long id,
                                           @RequestParam boolean approve,
                                           @RequestParam(required = false) String handleResult,
                                           @RequestParam(required = false) Long userId,
                                           @RequestParam(required = false) String userName,
                                           @RequestParam(required = false, defaultValue = "USER") String role,
                                           HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        userId = user.getId();
        userName = user.getUsername();
        role = user.getRole();
        Map<String, Object> res = new HashMap<>();
        Optional<Order> old = orderRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "订单不存在");
            return res;
        }
        Order o = old.get();
        String denied = checkOwner(o, userId, userName, role);
        if (denied != null) {
            res.put("code", 403);
            res.put("message", denied);
            return res;
        }
        if (!"待退款".equals(o.getStatus())) {
            res.put("code", 400);
            res.put("message", "该订单不在退款审核中");
            return res;
        }
        o.setHandleResult(handleResult);
        if (approve) {
            o.setStatus("已退款");
            orderRepository.save(o);
            releaseStock(o.getGoodsId());   // 退货入库：商品恢复在售，可重新交易
        } else {
            o.setStatus(o.getPreRefundStatus() != null ? o.getPreRefundStatus() : "已完成");
            orderRepository.save(o);
        }
        res.put("code", 200);
        res.put("message", approve ? "已同意退款" : "已拒绝退款");
        return res;
    }
}
