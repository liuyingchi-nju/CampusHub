package com.example.backend.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.Conversation;

import jakarta.persistence.LockModeType;

/**
 * 会话数据访问接口。
 */
public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByConversationKey(String conversationKey);

    List<Conversation> findAllByDemand_Id(Long demandId);

    /**
     * 使用行锁读取会话。
     *
     * @param id 会话 ID
     * @return 被锁定的会话
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Conversation c where c.id = :id")
    Optional<Conversation> findLockedById(@Param("id") Long id);
}
