package com.example.backend.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.Check;

import com.example.backend.domain.Statuses.DemandStatus;
import com.example.backend.domain.StringListJsonConverter;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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

/**
 * 校园需求实体。
 */
@Entity
@Table(name = "demand", indexes = {
        @Index(name = "idx_demand_publisher", columnList = "publisher_id"),
        @Index(name = "idx_demand_status", columnList = "status"),
        @Index(name = "idx_demand_school", columnList = "school_id"),
        @Index(name = "idx_demand_category", columnList = "category"),
        @Index(name = "idx_demand_deadline", columnList = "deadline")
})
@Check(constraints = "need_person >= 1 AND accepted_person >= 0 AND accepted_person <= need_person")
public class Demand {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "publisher_id", nullable = false)
    private User publisher;

    @Column(nullable = false)
    private Integer status = DemandStatus.OPEN.code();

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Convert(converter = StringListJsonConverter.class)
    @Column(name = "pictures_url", columnDefinition = "JSON")
    private List<String> picturesUrl = new ArrayList<>();

    @Column(name = "time")
    private LocalDateTime scheduledTime;

    @Column(name = "school_id", nullable = false)
    private Long schoolId;

    @Column(nullable = false, length = 32)
    private String category;

    @Column(length = 255)
    private String location;

    private LocalDateTime deadline;

    @Column(name = "need_person", nullable = false)
    private Integer needPerson = 1;

    @Column(name = "accepted_person", nullable = false)
    private Integer acceptedPerson = 0;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    /**
     * 在首次入库前初始化时间和默认值。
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
            status = DemandStatus.OPEN.code();
        }
        if (needPerson == null) {
            needPerson = 1;
        }
        if (acceptedPerson == null) {
            acceptedPerson = 0;
        }
        if (picturesUrl == null) {
            picturesUrl = new ArrayList<>();
        }
    }

    /**
     * 在更新前刷新更新时间。
     */
    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getPublisher() {
        return publisher;
    }

    public void setPublisher(User publisher) {
        this.publisher = publisher;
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public List<String> getPicturesUrl() {
        return picturesUrl;
    }

    public void setPicturesUrl(List<String> picturesUrl) {
        this.picturesUrl = picturesUrl;
    }

    public LocalDateTime getScheduledTime() {
        return scheduledTime;
    }

    public void setScheduledTime(LocalDateTime scheduledTime) {
        this.scheduledTime = scheduledTime;
    }

    public Long getSchoolId() {
        return schoolId;
    }

    public void setSchoolId(Long schoolId) {
        this.schoolId = schoolId;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public LocalDateTime getDeadline() {
        return deadline;
    }

    public void setDeadline(LocalDateTime deadline) {
        this.deadline = deadline;
    }

    public Integer getNeedPerson() {
        return needPerson;
    }

    public void setNeedPerson(Integer needPerson) {
        this.needPerson = needPerson;
    }

    public Integer getAcceptedPerson() {
        return acceptedPerson;
    }

    public void setAcceptedPerson(Integer acceptedPerson) {
        this.acceptedPerson = acceptedPerson;
    }

    public LocalDateTime getDeletedAt() {
        return deletedAt;
    }

    public void setDeletedAt(LocalDateTime deletedAt) {
        this.deletedAt = deletedAt;
    }
}
