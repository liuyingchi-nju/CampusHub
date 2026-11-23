package com.example.backend.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.example.backend.entity.Message;

/**
 * 消息数据访问接口。
 */
public interface MessageRepository extends JpaRepository<Message, Long> {

    Page<Message> findAllByConversation_IdOrderByCreatedAtDescIdDesc(Long conversationId, Pageable pageable);

    Optional<Message> findByIdAndConversation_Id(Long messageId, Long conversationId);
}
