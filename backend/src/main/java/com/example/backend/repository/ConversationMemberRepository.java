package com.example.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.backend.entity.ConversationMember;

import jakarta.persistence.LockModeType;

/**
 * 会话成员数据访问接口。
 */
public interface ConversationMemberRepository extends JpaRepository<ConversationMember, Long> {

    Optional<ConversationMember> findByConversation_IdAndUser_Id(Long conversationId, Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from ConversationMember m where m.conversation.id = :conversationId and m.user.id = :userId")
    Optional<ConversationMember> findLockedMember(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId);

    @Query("""
            select m
            from ConversationMember m
            join fetch m.conversation c
            where m.user.id = :userId and m.status = :memberStatus
            order by coalesce(c.lastMessageAt, c.createdAt) desc
            """)
    Page<ConversationMember> findUserConversations(
            @Param("userId") Long userId,
            @Param("memberStatus") Integer memberStatus,
            Pageable pageable);

    List<ConversationMember> findAllByConversation_IdAndStatus(Long conversationId, Integer status);

    @Modifying
    @Query("""
            update ConversationMember m
            set m.unreadCount = m.unreadCount + 1, m.updatedAt = current_timestamp
            where m.conversation.id = :conversationId
              and m.user.id <> :senderId
              and m.status = :activeStatus
            """)
    int incrementUnreadForOthers(
            @Param("conversationId") Long conversationId,
            @Param("senderId") Long senderId,
            @Param("activeStatus") Integer activeStatus);
}
