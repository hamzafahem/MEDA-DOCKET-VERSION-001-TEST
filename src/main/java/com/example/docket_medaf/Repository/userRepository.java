package com.example.docket_medaf.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.docket_medaf.Entity.User;

public interface userRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);

}
