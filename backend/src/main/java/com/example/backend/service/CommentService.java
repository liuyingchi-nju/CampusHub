package com.example.backend.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.backend.domain.Statuses.AcceptanceStatus;
import com.example.backend.dto.comment.CommentResponse;
import com.example.backend.dto.comment.CreateCommentRequest;
import com.example.backend.entity.Acceptance;
import com.example.backend.entity.Comment;
import com.example.backend.entity.User;
import com.example.backend.exception.BusinessException;
import com.example.backend.repository.CommentRepository;

/**
 * 需求方单向评价和每日评分刷新业务服务。
 */
@Service
public class CommentService {

    private final CommentRepository commentRepository;
    private final AcceptanceService acceptanceService;
    private final UserService userService;

    /**
     * 创建评价服务。
     *
     * @param commentRepository 评价仓库
     * @param acceptanceService 接单服务
     * @param userService 用户服务
     */
    public CommentService(
            CommentRepository commentRepository,
            AcceptanceService acceptanceService,
            UserService userService) {
        this.commentRepository = commentRepository;
        this.acceptanceService = acceptanceService;
        this.userService = userService;
    }

    /**
     * 需求方对已完成的接单者提交一次评价。
     *
     * @param currentUserId 当前需求方用户 ID
     * @param acceptanceId 接单 ID
     * @param request 评价内容
     * @return 新评价
     */
    @Transactional
    public CommentResponse create(Long currentUserId, Long acceptanceId, CreateCommentRequest request) {
        Acceptance acceptance = acceptanceService.requireLockedAcceptance(acceptanceId);
        if (!acceptance.getDemand().getPublisher().getId().equals(currentUserId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只有需求方可以评价接单者");
        }
        if (acceptance.getStatus() != AcceptanceStatus.COMPLETED.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "只有已完成的接单可以评价");
        }
        if (commentRepository.findByAcceptance_Id(acceptanceId).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, "该接单已经评价");
        }

        User publisher = userService.requireActiveUser(currentUserId);
        Comment comment = new Comment();
        comment.setAcceptance(acceptance);
        comment.setPublisher(publisher);
        comment.setAcceptor(acceptance.getAcceptor());
        comment.setScore(request.score());
        comment.setContent(request.content().trim());
        comment.setPicturesUrl(request.picturesUrl() == null ? java.util.List.of() : request.picturesUrl());
        return CommentResponse.from(commentRepository.save(comment));
    }

    /**
     * 获取用户收到的评价分页。
     *
     * @param acceptorId 被评价接单者 ID
     * @param pageable 分页参数
     * @return 评价分页结果
     */
    @Transactional(readOnly = true)
    public Page<CommentResponse> listReceived(Long acceptorId, Pageable pageable) {
        userService.requireActiveUser(acceptorId);
        return commentRepository.findAllByAcceptor_IdOrderByCreatedAtDesc(acceptorId, pageable)
                .map(CommentResponse::from);
    }

    /**
     * 获取单条评价。
     *
     * @param commentId 评价 ID
     * @return 评价数据
     */
    @Transactional(readOnly = true)
    public CommentResponse get(Long commentId) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "评价不存在"));
        return CommentResponse.from(comment);
    }

    /**
     * 每天根据已完成接单的有效评价重算所有用户平均分。
     */
    @Scheduled(cron = "${app.rating.refresh-cron:0 0 3 * * *}", zone = "Asia/Shanghai")
    @Transactional
    public void refreshAllUserRatings() {
        commentRepository.refreshAllUserRatings();
    }
}
