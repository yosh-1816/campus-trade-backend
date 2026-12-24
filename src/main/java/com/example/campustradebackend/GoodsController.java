package com.example.campustradebackend;

import com.example.campustradebackend.entity.Goods;
import com.example.campustradebackend.entity.Order;
import com.example.campustradebackend.repository.GoodsRepository;
import com.example.campustradebackend.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.servlet.http.HttpServletRequest;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/goods")
public class GoodsController {

    @Autowired
    private GoodsRepository goodsRepository;

    @Autowired
    private SensitiveWordService sensitiveWordService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private FrozenUserGuard frozenGuard;

    @Autowired
    private OrderRepository orderRepository;

    // 读取当前会话用户（未登录返回 null）
    private AuthService.SessionUser sessionOf(HttpServletRequest request) {
        Object attr = request.getAttribute(AuthInterceptor.ATTR_USER);
        return attr instanceof AuthService.SessionUser user ? user : null;
    }

    // 归属校验：管理员放行；普通用户必须是该商品的发布者（卖家）
    private String checkOwner(Goods g, Long userId, String role) {
        if ("ADMIN".equalsIgnoreCase(role)) return null;
        if (userId == null) return "无法确认当前用户身份，请重新登录";
        if (userId.equals(g.getSellerId())) return null;
        return "无权操作他人的商品";
    }

    // ===== 商品可见性规则 =====
    // 管理员：看全部（含待审核/草稿/审核未通过，用于审核）
    // 普通用户：只看"公开状态"(在售/已下架/已售出)，或自己发布的商品（含待审核/草稿，用于管理）
    // 未登录(userId=null)：只看公开状态
    // 归属判断用 sellerId + sellerName 双校验，防止历史 userId 复用串数据；昵称空的历史数据仅凭 ID
    private Predicate visibleGoods(Root<Goods> root, CriteriaBuilder cb,
                                   Long userId, String userName, String role) {
        if ("ADMIN".equalsIgnoreCase(role)) return cb.conjunction();

        // 公开状态：所有人可见
        Predicate publicStatus = root.get("status").in("在售", "已下架", "已售出");

        // 自己发布的商品：sellerId 匹配，且 sellerName 匹配（昵称空则仅凭 ID）
        Predicate mine;
        if (userId == null) {
            mine = cb.disjunction();
        } else {
            Predicate idMatch = cb.equal(root.get("sellerId"), userId);
            Predicate nameEmpty = cb.or(cb.isNull(root.get("sellerName")), cb.equal(root.get("sellerName"), ""));
            Predicate nameMatch = (userName != null && !userName.trim().isEmpty())
                    ? cb.equal(root.get("sellerName"), userName) : nameEmpty;
            mine = cb.and(idMatch, cb.or(nameEmpty, nameMatch));
        }
        return cb.or(publicStatus, mine);
    }

    // 发布商品：非草稿一律进入待审核
    @PostMapping
    public Map<String, Object> publish(@RequestBody Goods goods, HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        goods.setSellerId(user.getId());
        goods.setSellerName(user.getUsername());
        Map<String, Object> res = new HashMap<>();
        String hit = sensitiveWordService.firstHit(goods.getTitle(), goods.getDescription());
        if (hit != null) {
            res.put("code", 400);
            res.put("message", "商品标题或描述包含敏感词「" + hit + "」，请修改后再发布");
            return res;
        }
        String blocked = frozenGuard.check(goods.getSellerId());
        if (blocked != null) {
            res.put("code", 403);
            res.put("message", blocked);
            return res;
        }
        goods.setId(null);
        boolean isDraft = "草稿".equals(goods.getStatus());
        goods.setStatus(isDraft ? "草稿" : "待审核");
        // 发布即重置审核记录
        goods.setAuditorName(null);
        goods.setAuditReason(null);
        goods.setAuditTime(null);
        Goods saved = goodsRepository.save(goods);
        res.put("code", 200);
        res.put("message", isDraft ? "草稿已保存" : "发布成功，商品已进入审核，请等待管理员审核");
        res.put("data", saved);
        return res;
    }

    // 管理员审核商品：approve=true 通过上架，=false 驳回
    @PatchMapping("/{id}/audit")
    public Map<String, Object> audit(@PathVariable Long id,
                                     @RequestParam boolean approve,
                                     @RequestParam(required = false, defaultValue = "管理员") String auditorName,
                                     @RequestParam(required = false, defaultValue = "") String reason,
                                     @RequestParam(required = false, defaultValue = "") String role,
                                     HttpServletRequest request) {
        AuthService.SessionUser admin = AuthGuard.requireAdmin(request);
        auditorName = admin.getUsername();
        Map<String, Object> res = new HashMap<>();
        Optional<Goods> old = goodsRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "商品不存在");
            return res;
        }
        Goods g = old.get();
        if (!"待审核".equals(g.getStatus())) {
            res.put("code", 400);
            res.put("message", "该商品当前状态为「" + g.getStatus() + "」，不是待审核状态");
            return res;
        }
        g.setStatus(approve ? "在售" : "审核未通过");
        g.setAuditorName(auditorName);
        g.setAuditReason(approve ? "" : reason);
        g.setAuditTime(LocalDateTime.now());
        goodsRepository.save(g);

        // 通知卖家审核结果
        notificationService.send(g.getSellerId(), g.getSellerName(), "AUDIT",
                approve ? "商品审核通过" : "商品审核未通过",
                approve ? "你发布的「" + g.getTitle() + "」已审核通过，现已上架"
                        : "你发布的「" + g.getTitle() + "」未通过审核" + (reason == null || reason.isEmpty() ? "" : "，原因：" + reason),
                g.getId());

        res.put("code", 200);
        res.put("message", approve ? "审核通过，商品已上架" : "已驳回该商品");
        res.put("data", g);
        return res;
    }

    // 查询商品列表：按身份过滤可见范围
    @GetMapping
    public List<Goods> listAll(@RequestParam(required = false) Long userId,
                               @RequestParam(required = false) String userName,
                               @RequestParam(required = false, defaultValue = "USER") String role,
                               HttpServletRequest request) {
        AuthService.SessionUser s = sessionOf(request);
        final Long fUserId = s != null ? s.getId() : userId;
        final String fUserName = s != null ? s.getUsername() : userName;
        final String fRole = s != null ? s.getRole() : role;
        Specification<Goods> spec = (root, query, cb) -> visibleGoods(root, cb, fUserId, fUserName, fRole);
        return goodsRepository.findAll(spec, Sort.by("id").descending());
    }

    // 标题模糊搜索
    @GetMapping("/search")
    public List<Goods> search(@RequestParam String keyword,
                              @RequestParam(required = false) Long userId,
                              @RequestParam(required = false) String userName,
                              @RequestParam(required = false, defaultValue = "USER") String role,
                              HttpServletRequest request) {
        AuthService.SessionUser s = sessionOf(request);
        final Long fUserId = s != null ? s.getId() : userId;
        final String fUserName = s != null ? s.getUsername() : userName;
        final String fRole = s != null ? s.getRole() : role;
        Specification<Goods> spec = (root, query, cb) -> cb.and(
                visibleGoods(root, cb, fUserId, fUserName, fRole),
                cb.like(root.get("title"), "%" + keyword.trim() + "%"));
        return goodsRepository.findAll(spec, Sort.by("id").descending());
    }

    // 按分类筛选
    @GetMapping("/category")
    public List<Goods> byCategory(@RequestParam String category,
                                  @RequestParam(required = false) Long userId,
                                  @RequestParam(required = false) String userName,
                                  @RequestParam(required = false, defaultValue = "USER") String role,
                                  HttpServletRequest request) {
        AuthService.SessionUser s = sessionOf(request);
        final Long fUserId = s != null ? s.getId() : userId;
        final String fUserName = s != null ? s.getUsername() : userName;
        final String fRole = s != null ? s.getRole() : role;
        Specification<Goods> spec = (root, query, cb) -> cb.and(
                visibleGoods(root, cb, fUserId, fUserName, fRole),
                cb.equal(root.get("category"), category));
        return goodsRepository.findAll(spec, Sort.by("id").descending());
    }

    // 查某个卖家的商品
    @GetMapping("/seller/{sellerId}")
    public List<Goods> bySeller(@PathVariable Long sellerId,
                                @RequestParam(required = false) Long userId,
                                @RequestParam(required = false) String userName,
                                @RequestParam(required = false, defaultValue = "USER") String role,
                                HttpServletRequest request) {
        AuthService.SessionUser s = sessionOf(request);
        final Long fUserId = s != null ? s.getId() : userId;
        final String fUserName = s != null ? s.getUsername() : userName;
        final String fRole = s != null ? s.getRole() : role;
        Specification<Goods> spec = (root, query, cb) -> cb.and(
                visibleGoods(root, cb, fUserId, fUserName, fRole),
                cb.equal(root.get("sellerId"), sellerId));
        return goodsRepository.findAll(spec, Sort.by("id").descending());
    }

    // 分页 + 条件筛选（统一接口，含草稿箱）+ 可见性过滤
    @GetMapping("/page")
    public Map<String, Object> page(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) String userName,
            @RequestParam(required = false, defaultValue = "USER") String role,
            HttpServletRequest request) {
        Map<String, Object> res = new HashMap<>();
        AuthService.SessionUser s = sessionOf(request);
        final Long fUserId = s != null ? s.getId() : userId;
        final String fUserName = s != null ? s.getUsername() : userName;
        final String fRole = s != null ? s.getRole() : role;

        Pageable pageable = PageRequest.of(Math.max(page - 1, 0), size, Sort.by("id").descending());

        final String fStatus = status;
        final String fKeyword = keyword;
        final String fCategory = category;
        Specification<Goods> spec = (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            // 可见性：管理员全部；普通用户仅公开状态或自己发布的
            and.add(visibleGoods(root, cb, fUserId, fUserName, fRole));
            boolean hasStatus = fStatus != null && !fStatus.trim().isEmpty();
            boolean hasKey = fKeyword != null && !fKeyword.trim().isEmpty();
            boolean hasCat = fCategory != null && !fCategory.trim().isEmpty();
            if (hasStatus) {
                and.add(cb.equal(root.get("status"), fStatus));
            } else if (hasKey) {
                and.add(cb.like(root.get("title"), "%" + fKeyword.trim() + "%"));
            } else if (hasCat) {
                and.add(cb.equal(root.get("category"), fCategory));
            }
            return cb.and(and.toArray(new Predicate[0]));
        };
        Page<Goods> pageData = goodsRepository.findAll(spec, pageable);

        res.put("code", 200);
        res.put("data", pageData.getContent());
        res.put("total", pageData.getTotalElements());
        res.put("pages", pageData.getTotalPages());
        res.put("pageNum", pageData.getNumber() + 1);
        res.put("pageSize", pageData.getSize());
        return res;
    }


    // 商品详情
    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable Long id, HttpServletRequest request) {
        Map<String, Object> res = new HashMap<>();
        Optional<Goods> goods = goodsRepository.findById(id);
        if (goods.isEmpty()) {
            res.put("code", 404);
            res.put("message", "商品不存在");
            return res;
        }
        Goods g = goods.get();
        // 待审核 / 草稿 / 审核未通过的商品，只有发布者本人或管理员能看详情
        String st = g.getStatus();
        if ("待审核".equals(st) || "草稿".equals(st) || "审核未通过".equals(st)) {
            AuthService.SessionUser user = AuthGuard.require(request);
            if (!user.isAdmin()
                    && !(user.getId().equals(g.getSellerId())
                         && user.getUsername().equals(g.getSellerName()))) {
                res.put("code", 403);
                res.put("message", "无权查看该商品");
                return res;
            }
        }
        res.put("code", 200);
        res.put("data", g);
        return res;
    }

    // 编辑商品
    @PutMapping("/{id}")
    public Map<String, Object> update(@PathVariable Long id, @RequestBody Goods input,
                                      @RequestParam(required = false) Long userId,
                                      @RequestParam(required = false, defaultValue = "USER") String role,
                                      HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        userId = user.getId();
        role = user.getRole();
        Map<String, Object> res = new HashMap<>();
        Optional<Goods> old = goodsRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "商品不存在");
            return res;
        }
        String denied = checkOwner(old.get(), userId, role);
        if (denied != null) {
            res.put("code", 403);
            res.put("message", denied);
            return res;
        }
        String hit = sensitiveWordService.firstHit(input.getTitle(), input.getDescription());
        if (hit != null) {
            res.put("code", 400);
            res.put("message", "商品标题或描述包含敏感词「" + hit + "」，请修改后再保存");
            return res;
        }
        String blocked = frozenGuard.check(old.get().getSellerId());
        if (blocked != null) {
            res.put("code", 403);
            res.put("message", blocked);
            return res;
        }
        Goods g = old.get();
        g.setTitle(input.getTitle());
        g.setDescription(input.getDescription());
        g.setPrice(input.getPrice());
        g.setCategory(input.getCategory());
        g.setImageUrl(input.getImageUrl());
        // 审核未通过的商品修改后自动回到待审核，重新排队审核
        if ("审核未通过".equals(g.getStatus())) {
            g.setStatus("待审核");
            g.setAuditReason(null);
            g.setAuditTime(null);
            g.setAuditorName(null);
        }
        goodsRepository.save(g);
        res.put("code", 200);
        res.put("message", "修改成功");
        return res;
    }

    // 草稿提交审核 / 审核未通过后重新提交
    @PatchMapping("/{id}/submit")
    public Map<String, Object> submitForAudit(@PathVariable Long id,
                                              @RequestParam(required = false) Long userId,
                                              @RequestParam(required = false, defaultValue = "USER") String role,
                                              HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        userId = user.getId();
        role = user.getRole();
        Map<String, Object> res = new HashMap<>();
        Optional<Goods> old = goodsRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "商品不存在");
            return res;
        }
        String denied = checkOwner(old.get(), userId, role);
        if (denied != null) {
            res.put("code", 403);
            res.put("message", denied);
            return res;
        }
        String blocked = frozenGuard.check(old.get().getSellerId());
        if (blocked != null) {
            res.put("code", 403);
            res.put("message", blocked);
            return res;
        }
        Goods g = old.get();
        if (!"草稿".equals(g.getStatus()) && !"审核未通过".equals(g.getStatus())) {
            res.put("code", 400);
            res.put("message", "只有草稿或审核未通过的商品可以提交审核");
            return res;
        }
        g.setStatus("待审核");
        g.setAuditorName(null);
        g.setAuditReason(null);
        g.setAuditTime(null);
        goodsRepository.save(g);
        res.put("code", 200);
        res.put("message", "已提交审核，请等待管理员审核");
        return res;
    }

    // 下架 / 改状态
    @PatchMapping("/{id}/status")
    public Map<String, Object> changeStatus(@PathVariable Long id, @RequestParam String status,
                                            @RequestParam(required = false) Long userId,
                                            @RequestParam(required = false, defaultValue = "USER") String role,
                                            HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        userId = user.getId();
        role = user.getRole();
        Map<String, Object> res = new HashMap<>();
        Optional<Goods> old = goodsRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "商品不存在");
            return res;
        }
        String denied = checkOwner(old.get(), userId, role);
        if (denied != null) {
            res.put("code", 403);
            res.put("message", denied);
            return res;
        }
        String blocked = frozenGuard.check(old.get().getSellerId());
        if (blocked != null) {
            res.put("code", 403);
            res.put("message", blocked);
            return res;
        }
        Goods g = old.get();
        // 防止绕过审核：待审核/审核未通过的商品不能直接通过"上架"改为在售
        if ("在售".equals(status) && ("待审核".equals(g.getStatus()) || "审核未通过".equals(g.getStatus()))) {
            res.put("code", 400);
            res.put("message", "商品需通过管理员审核后才能上架");
            return res;
        }
        g.setStatus(status);
        goodsRepository.save(g);
        res.put("code", 200);
        res.put("message", "状态已更新");
        return res;
    }

    // 删除商品
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id,
                                      @RequestParam(required = false) Long userId,
                                      @RequestParam(required = false, defaultValue = "USER") String role,
                                      HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        userId = user.getId();
        role = user.getRole();
        Map<String, Object> res = new HashMap<>();
        Optional<Goods> old = goodsRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "商品不存在");
            return res;
        }
        String denied = checkOwner(old.get(), userId, role);
        if (denied != null) {
            res.put("code", 403);
            res.put("message", denied);
            return res;
        }
        // 关联保护：该商品若仍被有效订单占用，禁止删除，避免订单指向不存在的商品
        for (Order o : orderRepository.findByGoodsId(id)) {
            if (!"已取消".equals(o.getStatus()) && !"已退款".equals(o.getStatus())) {
                res.put("code", 400);
                res.put("message", "该商品存在进行中的订单，不能删除；请先取消或完成相关订单");
                return res;
            }
        }
        goodsRepository.deleteById(id);
        res.put("code", 200);
        res.put("message", "删除成功");
        return res;
    }
}
