package com.example.campustradebackend.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "sys_user") // 对应你数据库里的表名
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String password;
    private String role = "USER";
    private Double creditScore = 5.0;   // 信用分，默认5分

    // ===== 账号冻结（违规账号管理）=====
    private Boolean frozen = false;         // 是否被冻结（用包装类型兼容历史数据 null）
    private String freezeReason;            // 冻结原因
    private LocalDateTime freezeTime;       // 冻结时间

    // 下面是 Getter 和 Setter 方法（可以直接用快捷键 Alt+Insert 生成，或者直接复制下面）
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Double getCreditScore() { return creditScore; }
    public void setCreditScore(Double creditScore) { this.creditScore = creditScore; }
    public Boolean getFrozen() { return frozen; }
    public void setFrozen(Boolean frozen) { this.frozen = frozen; }
    public String getFreezeReason() { return freezeReason; }
    public void setFreezeReason(String freezeReason) { this.freezeReason = freezeReason; }
    public LocalDateTime getFreezeTime() { return freezeTime; }
    public void setFreezeTime(LocalDateTime freezeTime) { this.freezeTime = freezeTime; }

}