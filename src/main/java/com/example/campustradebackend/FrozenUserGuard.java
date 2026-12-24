package com.example.campustradebackend;

import com.example.campustradebackend.entity.User;
import com.example.campustradebackend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 账号冻结统一校验：被冻结的用户不能登录，也不能执行发布商品、下单、留言、回复等写操作。
 */
@Service
public class FrozenUserGuard {

    @Autowired
    private UserRepository userRepository;

    /** 被冻结时返回提示文案，正常返回 null */
    public String check(Long userId) {
        if (userId == null) return null;
        var opt = userRepository.findById(userId);
        if (opt.isEmpty()) return null;
        User u = opt.get();
        if (Boolean.TRUE.equals(u.getFrozen())) {
            String reason = u.getFreezeReason();
            return "账号已被冻结，无法执行此操作"
                    + (reason != null && !reason.trim().isEmpty() ? "（原因：" + reason + "）" : "")
                    + "，请联系管理员";
        }
        return null;
    }

    public boolean isFrozen(Long userId) {
        return check(userId) != null;
    }
}
