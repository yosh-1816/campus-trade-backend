package com.example.campustradebackend.repository;

import com.example.campustradebackend.entity.Favorite;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    // 我的收藏列表
    List<Favorite> findByUserId(Long userId);

    // 判断某用户是否已收藏某商品
    Optional<Favorite> findByUserIdAndGoodsId(Long userId, Long goodsId);
}
