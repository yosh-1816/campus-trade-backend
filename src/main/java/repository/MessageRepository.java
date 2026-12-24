package com.example.campustradebackend.repository;

import com.example.campustradebackend.entity.Message;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MessageRepository extends JpaRepository<Message, Long> {

    // 某个商品的留言（商品详情页显示）
    List<Message> findByGoodsId(Long goodsId);

    // 我发出的提问
    List<Message> findByFromUserId(Long fromUserId);

    // 我收到的提问（卖家查看）
    List<Message> findByToUserId(Long toUserId);
}
