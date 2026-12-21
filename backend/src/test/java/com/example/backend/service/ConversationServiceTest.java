package com.example.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.example.backend.domain.Statuses.ConversationType;
import com.example.backend.entity.Conversation;
import com.example.backend.entity.ConversationMember;
import com.example.backend.entity.Demand;
import com.example.backend.entity.User;
import com.example.backend.exception.BusinessException;
import com.example.backend.repository.AcceptanceRepository;
import com.example.backend.repository.ConversationMemberRepository;
import com.example.backend.repository.ConversationRepository;
import com.example.backend.repository.DemandRepository;

/**
 * 验证对话类型只在有人参加后创建，并按所需人数区分私聊和群聊。
 */
class ConversationServiceTest {

    private ConversationRepository conversationRepository;
    private ConversationMemberRepository memberRepository;
    private DemandRepository demandRepository;
    private ConversationService service;
    private AtomicReference<Conversation> storedConversation;

    @BeforeEach
    void setUp() {
        conversationRepository = mock(ConversationRepository.class);
        memberRepository = mock(ConversationMemberRepository.class);
        demandRepository = mock(DemandRepository.class);
        AcceptanceRepository acceptanceRepository = mock(AcceptanceRepository.class);
        UserService userService = mock(UserService.class);
        storedConversation = new AtomicReference<>();

        when(conversationRepository.findByConversationKey(anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(storedConversation.get()));
        when(conversationRepository.save(any(Conversation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(conversationRepository.saveAndFlush(any(Conversation.class)))
                .thenAnswer(invocation -> {
                    Conversation conversation = invocation.getArgument(0);
                    conversation.setId(88L);
                    storedConversation.set(conversation);
                    return conversation;
                });
        when(memberRepository.findByConversation_IdAndUser_Id(anyLong(), anyLong()))
                .thenReturn(Optional.empty());
        when(memberRepository.save(any(ConversationMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service = new ConversationService(
                conversationRepository,
                memberRepository,
                demandRepository,
                acceptanceRepository,
                userService);
    }

    @Test
    void createsPrivateConversationWhenOnlyOneHelperIsNeeded() {
        User publisher = user(1L);
        User acceptor = user(2L);
        Demand demand = demand(10L, publisher, 1);

        Conversation conversation = service.ensureForAcceptance(demand, acceptor);

        assertEquals(ConversationType.PRIVATE.code(), conversation.getType());
        assertEquals(publisher, conversation.getPrivateUserLow());
        assertEquals(acceptor, conversation.getPrivateUserHigh());
        verify(memberRepository, times(2)).save(any(ConversationMember.class));
    }

    @Test
    void createsGroupConversationWhenSeveralHelpersAreNeeded() {
        User publisher = user(1L);
        User acceptor = user(2L);
        Demand demand = demand(10L, publisher, 3);

        Conversation conversation = service.ensureForAcceptance(demand, acceptor);

        assertEquals(ConversationType.GROUP.code(), conversation.getType());
        assertNull(conversation.getPrivateUserLow());
        assertNull(conversation.getPrivateUserHigh());
        ArgumentCaptor<ConversationMember> members = ArgumentCaptor.forClass(ConversationMember.class);
        verify(memberRepository, times(2)).save(members.capture());
        assertEquals(2, members.getAllValues().size());
    }

    @Test
    void rejectsPrivateConversationForMultiPersonRequest() {
        User publisher = user(1L);
        Demand demand = demand(10L, publisher, 3);
        demand.setStatus(2);
        when(demandRepository.findByIdAndDeletedAtIsNull(10L)).thenReturn(Optional.of(demand));

        assertThrows(
                BusinessException.class,
                () -> service.createOrGetPrivate(1L, 10L, 2L));
    }

    private User user(Long id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    private Demand demand(Long id, User publisher, int needPerson) {
        Demand demand = new Demand();
        demand.setId(id);
        demand.setPublisher(publisher);
        demand.setNeedPerson(needPerson);
        return demand;
    }
}
