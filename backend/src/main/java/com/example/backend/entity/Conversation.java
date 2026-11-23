package com.example.backend.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.Check;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import com.example.backend.domain.Statuses.ConversationStatus;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 需求群聊或需求内私聊实体。
 */
@Entity
@Table(name = "conversations", indexes = {
        @Index(name = "idx_conversation_demand", columnList = "demand_id"),
        @Index(name = "idx_conversation_last_msg_at", columnList = "last_msg_at"),
        @Index(name = "idx_conversation_status", columnList = "status")
}, uniqueConstraints = {
        @UniqueConstraint(name = "uk_conversation_key", columnNames = "conversation_key")
})
@Check(constraints = "(type = 1 AND private_user_low_id IS NULL AND private_user_high_id IS NULL) OR "
        + "(type = 2 AND private_user_low_id IS NOT NULL AND private_user_high_id IS NOT NULL "
        + "AND private_user_low_id < private_user_high_id)")
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer type;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "demand_id", nullable = false)
    private Demand demand;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "private_user_low_id")
    private User privateUserLow;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "private_user_high_id")
    private User privateUserHigh;

    @Generated(event = EventType.INSERT)
    @Column(
            name = "conversation_key",
            insertable = false,
            updatable = false,
            columnDefinition = "VARCHAR(96) GENERATED ALWAYS AS "
                    + "(CASE WHEN type = 1 THEN CONCAT('G:', demand_id) "
                    + "ELSE CONCAT('P:', demand_id, ':', private_user_low_id, ':', private_user_high_id) END) STORED")
    private String conversationKey;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "last_msg_id")
    private Message lastMessage;

    @Column(name = "last_msg_at")
    private LocalDateTime lastMessageAt;

    @Column(nullable = false)
    private Integer status = ConversationStatus.ACTIVE.code();

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * 在首次入库前初始化时间和状态。
     */
    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (status == null) {
            status = ConversationStatus.ACTIVE.code();
        }
    }

    /**
     * 在更新前刷新更新时间。
     */
    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /**
     * 获取群聊唯一键。
     *
     * @return 群聊唯一键
     */
    public static String groupKey(Long demandId) {
        return "G:" + demandId;
    }

    /**
     * 获取私聊唯一键。
     *
     * @param demandId 需求 ID
     * @param lowUserId 较小的用户 ID
     * @param highUserId 较大的用户 ID
     * @return 私聊唯一键
     */
    public static String privateKey(Long demandId, Long lowUserId, Long highUserId) {
        return "P:" + demandId + ":" + lowUserId + ":" + highUserId;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Integer getType() {
        return type;
    }

    public void setType(Integer type) {
        this.type = type;
    }

    public Demand getDemand() {
        return demand;
    }

    public void setDemand(Demand demand) {
        this.demand = demand;
    }

    public User getPrivateUserLow() {
        return privateUserLow;
    }

    public void setPrivateUserLow(User privateUserLow) {
        this.privateUserLow = privateUserLow;
    }

    public User getPrivateUserHigh() {
        return privateUserHigh;
    }

    public void setPrivateUserHigh(User privateUserHigh) {
        this.privateUserHigh = privateUserHigh;
    }

    public String getConversationKey() {
        return conversationKey;
    }

    public Message getLastMessage() {
        return lastMessage;
    }

    public void setLastMessage(Message lastMessage) {
        this.lastMessage = lastMessage;
    }

    public LocalDateTime getLastMessageAt() {
        return lastMessageAt;
    }

    public void setLastMessageAt(LocalDateTime lastMessageAt) {
        this.lastMessageAt = lastMessageAt;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
