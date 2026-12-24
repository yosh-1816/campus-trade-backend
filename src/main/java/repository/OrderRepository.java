package com.example.campustradebackend.repository;

import com.example.campustradebackend.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    // 我作为买家下的单
    List<Order> findByBuyerId(Long buyerId);

    // 我作为卖家收到的单
    List<Order> findBySellerId(Long sellerId);

    // 与我相关的所有订单（我买的 或 我卖的）
    List<Order> findByBuyerIdOrSellerId(Long buyerId, Long sellerId);

    // 按状态筛选（待付款/已付款/待收货/已完成/已取消）
    List<Order> findByStatus(String status);

    // 查某个商品的订单
    List<Order> findByGoodsId(Long goodsId);

    // 支付时锁定订单行，防止重复支付
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);
}
