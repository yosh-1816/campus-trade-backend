package com.example.campustradebackend.repository;

import com.example.campustradebackend.entity.Report;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReportRepository extends JpaRepository<Report, Long> {

    // 按状态查（待处理/已处理）
    List<Report> findByStatus(String status);

    // 某个商品的举报记录
    List<Report> findByGoodsId(Long goodsId);
}
