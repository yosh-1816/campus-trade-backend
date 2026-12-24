package com.example.campustradebackend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "trade_order")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long goodsId;
    private String goodsTitle;
    private Double price;

    private Long buyerId;
    private String buyerName;
    private Long sellerId;
    private String sellerName;

    // 状态: 待付款 / 已付款 / 待收货 / 已完成 / 已取消 / 待退款 / 已退款
    private String status = "待付款";

    @Column(updatable = false)
    private LocalDateTime createTime = LocalDateTime.now();
    // ===== 退款相关 =====
    private String refundReason;        // 退款原因
    private LocalDateTime refundTime;   // 申请退款时间
    private String handleResult;        // 卖家审核说明
    private String preRefundStatus;     // 申请退款前的状态（审核拒绝时恢复）

    // ===== 模拟支付 =====
    private String payMethod;           // 支付方式：微信支付 / 支付宝 / 校园卡
    private String payNo;               // 模拟交易流水号
    private LocalDateTime payTime;      // 支付时间

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getGoodsId() { return goodsId; }
    public void setGoodsId(Long goodsId) { this.goodsId = goodsId; }
    public String getGoodsTitle() { return goodsTitle; }
    public void setGoodsTitle(String goodsTitle) { this.goodsTitle = goodsTitle; }
    public Double getPrice() { return price; }
    public void setPrice(Double price) { this.price = price; }
    public Long getBuyerId() { return buyerId; }
    public void setBuyerId(Long buyerId) { this.buyerId = buyerId; }
    public String getBuyerName() { return buyerName; }
    public void setBuyerName(String buyerName) { this.buyerName = buyerName; }
    public Long getSellerId() { return sellerId; }
    public void setSellerId(Long sellerId) { this.sellerId = sellerId; }
    public String getSellerName() { return sellerName; }
    public void setSellerName(String sellerName) { this.sellerName = sellerName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDateTime getCreateTime() { return createTime; }
    public String getRefundReason() { return refundReason; }
    public void setRefundReason(String refundReason) { this.refundReason = refundReason; }
    public LocalDateTime getRefundTime() { return refundTime; }
    public void setRefundTime(LocalDateTime refundTime) { this.refundTime = refundTime; }
    public String getHandleResult() { return handleResult; }
    public void setHandleResult(String handleResult) { this.handleResult = handleResult; }
    public String getPreRefundStatus() { return preRefundStatus; }
    public void setPreRefundStatus(String preRefundStatus) { this.preRefundStatus = preRefundStatus; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getPayMethod() { return payMethod; }
    public void setPayMethod(String payMethod) { this.payMethod = payMethod; }
    public String getPayNo() { return payNo; }
    public void setPayNo(String payNo) { this.payNo = payNo; }
    public LocalDateTime getPayTime() { return payTime; }
    public void setPayTime(LocalDateTime payTime) { this.payTime = payTime; }
}
