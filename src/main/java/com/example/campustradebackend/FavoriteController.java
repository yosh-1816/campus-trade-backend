package com.example.campustradebackend;

import com.example.campustradebackend.entity.Favorite;
import com.example.campustradebackend.entity.Goods;
import com.example.campustradebackend.repository.FavoriteRepository;
import com.example.campustradebackend.repository.GoodsRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/favorite")
public class FavoriteController {

    @Autowired
    private FavoriteRepository favoriteRepository;

    @Autowired
    private GoodsRepository goodsRepository;

    // 收藏商品：使用会话身份，不信任请求体里的 userId
    @PostMapping
    public Map<String, Object> add(@RequestBody Favorite favorite, HttpServletRequest request) {
        AuthService.SessionUser user = AuthGuard.require(request);
        favorite.setUserId(user.getId());
        favorite.setUserName(user.getUsername());

        Map<String, Object> res = new HashMap<>();
        Optional<Favorite> exist = favoriteRepository
                .findByUserIdAndGoodsId(favorite.getUserId(), favorite.getGoodsId());
        if (exist.isPresent()) {
            res.put("code", 400);
            res.put("message", "已经收藏过了");
            return res;
        }
        Optional<Goods> g = goodsRepository.findById(favorite.getGoodsId());
        if (g.isPresent()) {
            favorite.setGoodsTitle(g.get().getTitle());
            favorite.setGoodsImage(g.get().getImageUrl());
        }
        favorite.setId(null);
        favoriteRepository.save(favorite);
        res.put("code", 200);
        res.put("message", "收藏成功");
        return res;
    }

    // 取消收藏
    @DeleteMapping("/{userId}/{goodsId}")
    public Map<String, Object> remove(@PathVariable Long userId, @PathVariable Long goodsId,
                                      HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, userId);
        Map<String, Object> res = new HashMap<>();
        Optional<Favorite> f = favoriteRepository.findByUserIdAndGoodsId(userId, goodsId);
        if (f.isPresent()) {
            favoriteRepository.deleteById(f.get().getId());
        }
        res.put("code", 200);
        res.put("message", "已取消收藏");
        return res;
    }

    // 我的收藏列表
    @GetMapping("/user/{userId}")
    public List<Favorite> byUser(@PathVariable Long userId, HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, userId);
        return favoriteRepository.findByUserId(userId);
    }

    // 是否已收藏
    @GetMapping("/check")
    public Map<String, Object> check(@RequestParam Long userId, @RequestParam Long goodsId,
                                     HttpServletRequest request) {
        AuthGuard.requireSelfOrAdmin(request, userId);
        Map<String, Object> res = new HashMap<>();
        boolean favorited = favoriteRepository
                .findByUserIdAndGoodsId(userId, goodsId).isPresent();
        res.put("favorited", favorited);
        return res;
    }
}
