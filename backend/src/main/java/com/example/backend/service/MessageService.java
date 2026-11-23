package com.example.backend.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.example.backend.domain.Statuses.ConversationStatus;
import com.example.backend.domain.Statuses.MemberStatus;
import com.example.backend.domain.Statuses.MessageStatus;
import com.example.backend.domain.Statuses.MessageType;
import com.example.backend.dto.message.MessageResponse;
import com.example.backend.dto.message.SendMessageRequest;
import com.example.backend.entity.Conversation;
import com.example.backend.entity.ConversationMember;
import com.example.backend.entity.Message;
import com.example.backend.entity.User;
import com.example.backend.exception.BusinessException;
import com.example.backend.repository.ConversationMemberRepository;
import com.example.backend.repository.ConversationRepository;
import com.example.backend.repository.MessageRepository;

/**
 * 消息发送、读取、撤回和未读计数的业务服务。
 */
@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository memberRepository;
    private final ConversationService conversationService;
    private final UserService userService;

    /**
     * 创建消息服务。
     *
     * @param messageRepository 消息仓库
     * @param conversationRepository 会话仓库
     * @param memberRepository 会话成员仓库
     * @param conversationService 会话服务
     * @param userService 用户服务
     */
    public MessageService(
            MessageRepository messageRepository,
            ConversationRepository conversationRepository,
            ConversationMemberRepository memberRepository,
            ConversationService conversationService,
            UserService userService) {
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
        this.memberRepository = memberRepository;
        this.conversationService = conversationService;
        this.userService = userService;
    }

    /**
     * 发送文字或图片消息，并更新会话最后消息与其他成员未读数。
     *
     * @param currentUserId 当前用户 ID
     * @param conversationId 会话 ID
     * @param request 消息请求
     * @return 已保存消息
     */
    @Transactional
    public MessageResponse send(Long currentUserId, Long conversationId, SendMessageRequest request) {
        conversationService.requireActiveMember(conversationId, currentUserId);
        Conversation conversation = conversationRepository.findLockedById(conversationId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "会话不存在"));
        if (conversation.getStatus() != ConversationStatus.ACTIVE.code()) {
            throw new BusinessException(HttpStatus.CONFLICT, "会话已结束或归档");
        }
        User sender = userService.requireActiveUser(currentUserId);
        validateMessage(request);

        Message message = new Message();
        message.setConversation(conversation);
        message.setSender(sender);
        message.setType(request.type());
        message.setContent(MessageType.TEXT.code() == request.type()
                ? request.content().trim()
                : null);
        message.setPictureUrl(MessageType.IMAGE.code() == request.type()
                ? request.pictureUrl().trim()
                : null);
        message.setStatus(MessageStatus.NORMAL.code());
        Message saved = messageRepository.saveAndFlush(message);

        conversation.setLastMessage(saved);
        conversation.setLastMessageAt(saved.getCreatedAt());
        conversationRepository.save(conversation);
        memberRepository.incrementUnreadForOthers(
                conversationId,
                currentUserId,
                MemberStatus.ACTIVE.code());
        return MessageResponse.from(saved);
    }

    /**
     * 分页获取当前用户有权访问的会话消息，按时间倒序返回。
     *
     * @param currentUserId 当前用户 ID
     * @param conversationId 会话 ID
     * @param pageable 分页参数
     * @return 消息分页结果
     */
    @Transactional(readOnly = true)
    public Page<MessageResponse> list(
            Long currentUserId,
            Long conversationId,
            Pageable pageable) {
        ConversationMember member = conversationService.requireActiveMember(conversationId, currentUserId);
        if (member.getStatus() != MemberStatus.ACTIVE.code()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "已退出该会话");
        }
        return messageRepository.findAllByConversation_IdOrderByCreatedAtDescIdDesc(
                conversationId,
                pageable)
                .map(MessageResponse::from);
    }

    /**
     * 撤回一条仍为正常状态的消息，消息记录和原数据均保留。
     *
     * @param currentUserId 当前用户 ID
     * @param messageId 消息 ID
     * @return 撤回后的消息
     */
    @Transactional
    public MessageResponse withdraw(Long currentUserId, Long messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "消息不存在"));
        if (!message.getSender().getId().equals(currentUserId)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "只能撤回自己发送的消息");
        }
        if (message.getStatus() == MessageStatus.WITHDRAWN.code()) {
            return MessageResponse.from(message);
        }
        message.setStatus(MessageStatus.WITHDRAWN.code());
        return MessageResponse.from(messageRepository.save(message));
    }

    /**
     * 校验消息类型和内容是否匹配。
     *
     * @param request 消息请求
     */
    private void validateMessage(SendMessageRequest request) {
        if (MessageType.TEXT.code() == request.type()) {
            if (!StringUtils.hasText(request.content())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "文字消息内容不能为空");
            }
            if (StringUtils.hasText(request.pictureUrl())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "文字消息不能同时包含图片");
            }
            return;
        }
        if (MessageType.IMAGE.code() == request.type()) {
            if (!StringUtils.hasText(request.pictureUrl())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "图片消息地址不能为空");
            }
            if (StringUtils.hasText(request.content())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "图片消息不能同时包含文字");
            }
            return;
        }
        throw new BusinessException(HttpStatus.BAD_REQUEST, "消息类型不正确");
    }
}
