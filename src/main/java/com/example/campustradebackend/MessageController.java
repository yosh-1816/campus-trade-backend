package com.example.campustradebackend;

import com.example.campustradebackend.entity.Goods;
import com.example.campustradebackend.entity.Message;
import com.example.campustradebackend.repository.GoodsRepository;
import com.example.campustradebackend.repository.MessageRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/message")
public class MessageController {

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private GoodsRepository goodsRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private SensitiveWordService sensitiveWordService;

    @Autowired
    private FrozenUserGuard frozenGuard;

    // 身份是否同一人：ID 必须匹配，昵称都非空时必须一致（防历史 userId 复用）；昵称任一为空则仅凭 ID
    private boolean sameUser(Long idA, String nameA, Long idB, String nameB) {
        if (idA == null || idB == null || !idA.equals(idB)) return false;
        boolean aEmpty = nameA == null || nameA.trim().isEmpty();
        boolean bEmpty = nameB == null || nameB.trim().isEmpty();
        if (aEmpty || bEmpty) return true;
        return nameA.equals(nameB);
    }

    // 留言可见性：管理员全部；提问人本人或卖家本人可见；其他人不可见
    private boolean canSee(Message m, Long userId, String userName, String role) {
        if ("ADMIN".equalsIgnoreCase(role)) return true;
        if (userId == null) return false;
        return sameUser(userId, userName, m.getFromUserId(), m.getFromUserName())
                || sameUser(userId, userName, m.getToUserId(), m.getToUserName());
    }

    // 能否回复：只有卖家本人或管理员
    private boolean canReply(Message m, Long userId, String userName, String role) {
        if ("ADMIN".equalsIgnoreCase(role)) return true;
        if (userId == null) return false;
        return sameUser(userId, userName, m.getToUserId(), m.getToUserName());
    }

    // 买家留言提问
    @PostMapping
    public Map<String, Object> ask(@RequestBody Message message, HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        message.setFromUserId(user.getId());
        message.setFromUserName(user.getUsername());
        Map<String, Object> res = new HashMap<>();
        String hit = sensitiveWordService.firstHit(message.getContent());
        if (hit != null) {
            res.put("code", 400);
            res.put("message", "留言内容包含敏感词「" + hit + "」，请修改后再发送");
            return res;
        }
        String blocked = frozenGuard.check(message.getFromUserId());
        if (blocked != null) {
            res.put("code", 403);
            res.put("message", blocked);
            return res;
        }
        Optional<Goods> goodsOpt = goodsRepository.findById(message.getGoodsId());
        if (goodsOpt.isEmpty()) {
            res.put("code", 404);
            res.put("message", "商品不存在");
            return res;
        }
        Goods goods = goodsOpt.get();
        message.setId(null);
        message.setGoodsTitle(goods.getTitle());
        message.setToUserId(goods.getSellerId());
        message.setToUserName(goods.getSellerName());
        Message saved = messageRepository.save(message);

        // 通知卖家：有新留言
        notificationService.send(goods.getSellerId(), goods.getSellerName(), "MESSAGE",
                "新留言提醒",
                message.getFromUserName() + " 对你的「" + goods.getTitle() + "」留言："
                        + (message.getContent() != null && message.getContent().length() > 30
                           ? message.getContent().substring(0, 30) + "..." : message.getContent()),
                saved.getId());

        res.put("code", 200);
        res.put("message", "留言成功");
        res.put("data", saved);
        return res;
    }

    // 卖家回复留言
    @PatchMapping("/{id}/reply")
    public Map<String, Object> reply(@PathVariable Long id, @RequestParam String reply,
                                     @RequestParam(required = false) Long userId,
                                     @RequestParam(required = false) String userName,
                                     @RequestParam(required = false, defaultValue = "USER") String role,
                                     HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        userId = user.getId();
        userName = user.getUsername();
        role = user.getRole();
        Map<String, Object> res = new HashMap<>();
        String hit = sensitiveWordService.firstHit(reply);
        if (hit != null) {
            res.put("code", 400);
            res.put("message", "回复内容包含敏感词「" + hit + "」，请修改后再发送");
            return res;
        }
        Optional<Message> old = messageRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "留言不存在");
            return res;
        }
        Message m = old.get();
        // 只有卖家本人（或管理员）可以回复
        if (!canReply(m, userId, userName, role)) {
            res.put("code", 403);
            res.put("message", "只有该留言的卖家本人可以回复");
            return res;
        }
        String blocked = frozenGuard.check(m.getToUserId());
        if (blocked != null) {
            res.put("code", 403);
            res.put("message", blocked);
            return res;
        }
        m.setReply(reply);
        messageRepository.save(m);

        // 通知提问买家：卖家已回复
        notificationService.send(m.getFromUserId(), m.getFromUserName(), "REPLY",
                "卖家回复提醒",
                "卖家回复了你对「" + m.getGoodsTitle() + "」的留言："
                        + (reply != null && reply.length() > 30 ? reply.substring(0, 30) + "..." : reply),
                m.getId());

        res.put("code", 200);
        res.put("message", "回复成功");
        return res;
    }

    // 某商品的留言：只有管理员、与该商品留言相关的提问人/卖家可见
    @GetMapping("/goods/{goodsId}")
    public List<Message> byGoods(@PathVariable Long goodsId,
                                 @RequestParam(required = false) Long userId,
                                 @RequestParam(required = false) String userName,
                                 @RequestParam(required = false, defaultValue = "USER") String role,
                                 HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        return messageRepository.findByGoodsId(goodsId).stream()
                .filter(m -> canSee(m, user.getId(), user.getUsername(), user.getRole()))
                .collect(java.util.stream.Collectors.toList());
    }

    // 我发出的提问：普通用户只能查自己，管理员可查任意人
    @GetMapping("/from/{targetUserId}")
    public List<Message> byFromUser(@PathVariable Long targetUserId,
                                    @RequestParam(required = false) Long userId,
                                    @RequestParam(required = false, defaultValue = "USER") String role,
                                    HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, targetUserId);
        return messageRepository.findByFromUserId(targetUserId);
    }

    // 我收到的提问（卖家）：普通用户只能查自己，管理员可查任意人
    @GetMapping("/to/{targetUserId}")
    public List<Message> byToUser(@PathVariable Long targetUserId,
                                  @RequestParam(required = false) Long userId,
                                  @RequestParam(required = false, defaultValue = "USER") String role,
                                  HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, targetUserId);
        return messageRepository.findByToUserId(targetUserId);
    }

    // 留言列表：管理员看全部；普通用户只看自己提问的或自己作为卖家的
    @GetMapping
    public List<Message> listAll(@RequestParam(required = false) Long userId,
                                 @RequestParam(required = false) String userName,
                                 @RequestParam(required = false, defaultValue = "USER") String role,
                                 HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        List<Message> all = messageRepository.findAll();
        if (user.isAdmin()) return all;
        return all.stream().filter(m -> canSee(m, user.getId(), user.getUsername(), user.getRole()))
                .collect(java.util.stream.Collectors.toList());
    }

    // 删除留言：提问人本人、卖家本人或管理员
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id,
                                      @RequestParam(required = false) Long userId,
                                      @RequestParam(required = false) String userName,
                                      @RequestParam(required = false, defaultValue = "USER") String role,
                                      HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        userId = user.getId();
        userName = user.getUsername();
        role = user.getRole();
        Map<String, Object> res = new HashMap<>();
        Optional<Message> old = messageRepository.findById(id);
        if (old.isEmpty()) {
            res.put("code", 404);
            res.put("message", "留言不存在");
            return res;
        }
        if (!canSee(old.get(), userId, userName, role)) {
            res.put("code", 403);
            res.put("message", "无权删除他人的留言");
            return res;
        }
        messageRepository.deleteById(id);
        res.put("code", 200);
        res.put("message", "删除成功");
        return res;
    }
}
