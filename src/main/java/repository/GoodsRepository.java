package com.example.campustradebackend.repository;

import com.example.campustradebackend.entity.Goods;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface GoodsRepository extends JpaRepository<Goods, Long>, JpaSpecificationExecutor<Goods> {

    List<Goods> findBySellerId(Long sellerId);

    List<Goods> findByStatus(String status);

    List<Goods> findByCategory(String category);
    // ===== 分页查询 =====
    Page<Goods> findAll(Pageable pageable);

    Page<Goods> findByStatus(String status, Pageable pageable);

    Page<Goods> findByTitleContaining(String keyword, Pageable pageable);

    Page<Goods> findByCategory(String category, Pageable pageable);


    List<Goods> findByTitleContaining(String keyword);

    List<Goods> findByCategoryAndStatus(String category, String status);

    // ===== 防超卖：悲观锁查询（SELECT ... FOR UPDATE），事务内锁定商品行 =====
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from Goods g where g.id = :id")
    Optional<Goods> findByIdForUpdate(@Param("id") Long id);
}
