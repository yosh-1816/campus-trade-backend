package com.example.campustradebackend.repository;

import com.example.campustradebackend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    // 神奇的JPA：只要按这个格式写名字，它自动帮你写 SQL：SELECT * FROM sys_user WHERE username = ?
    Optional<User> findByUsername(String username);
}