package com.example.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.example.backend.domain.Statuses.AcceptanceStatus;
import com.example.backend.domain.Statuses.DemandStatus;
import com.example.backend.dto.acceptance.AcceptanceResponse;
import com.example.backend.entity.Acceptance;
import com.example.backend.entity.Demand;
import com.example.backend.entity.User;
import com.example.backend.repository.AcceptanceRepository;
import com.example.backend.repository.DemandRepository;

/**
 * 验证参加后直接进行中、退出后回到可参加、最后确认后直接完成的简化流程。
 */
class AcceptanceWorkflowTest {

    @Test
    void acceptingStartsMutualHelpImmediately() {
        AcceptanceRepository acceptanceRepository = mock(AcceptanceRepository.class);
        DemandService demandService = mock(DemandService.class);
        UserService userService = mock(UserService.class);
        ConversationService conversationService = mock(ConversationService.class);
        AcceptanceService service = new AcceptanceService(
                acceptanceRepository, demandService, userService, conversationService);

        User publisher = user(1L, "发起人");
        User acceptor = user(2L, "参加同学");
        Demand demand = demand(10L, publisher, 2);
        demand.setStatus(DemandStatus.OPEN.code());
        demand.setAcceptedPerson(0);
        demand.setDeadline(LocalDateTime.now().plusDays(2));
        when(demandService.lockDemand(10L)).thenReturn(demand);
        when(userService.requireActiveUser(2L)).thenReturn(acceptor);
        when(acceptanceRepository.existsByDemand_IdAndAcceptor_Id(anyLong(), anyLong())).thenReturn(false);
        when(acceptanceRepository.saveAndFlush(any(Acceptance.class))).thenAnswer(invocation -> {
            Acceptance acceptance = invocation.getArgument(0);
            acceptance.setId(20L);
            return acceptance;
        });

        AcceptanceResponse response = service.accept(2L, 10L);

        assertEquals(AcceptanceStatus.IN_PROGRESS.code(), response.status());
        assertEquals(1, demand.getAcceptedPerson());
        verify(demandService).refreshAfterAcceptanceAdded(demand);
        verify(conversationService).ensureForAcceptance(demand, acceptor);
    }

    @Test
    void statusRulesReflectActiveAndReleasedMutualHelp() {
        DemandRepository demandRepository = mock(DemandRepository.class);
        when(demandRepository.save(any(Demand.class))).thenAnswer(invocation -> invocation.getArgument(0));
        DemandService service = new DemandService(
                demandRepository,
                mock(AcceptanceRepository.class),
                mock(UserService.class),
                mock(ConversationService.class),
                mock(ZhipuImageService.class));
        Demand demand = demand(10L, user(1L, "发起人"), 3);
        demand.setDeadline(LocalDateTime.now().plusDays(2));

        demand.setAcceptedPerson(1);
        service.refreshAfterAcceptanceAdded(demand);
        assertEquals(DemandStatus.IN_PROGRESS.code(), demand.getStatus());

        demand.setAcceptedPerson(0);
        service.refreshAfterAcceptanceReleased(demand);
        assertEquals(DemandStatus.OPEN.code(), demand.getStatus());
    }

    @Test
    void confirmingLastRequiredHelperCompletesRequestImmediately() {
        AcceptanceRepository acceptanceRepository = mock(AcceptanceRepository.class);
        DemandService demandService = mock(DemandService.class);
        UserService userService = mock(UserService.class);
        ConversationService conversationService = mock(ConversationService.class);
        AcceptanceService service = new AcceptanceService(
                acceptanceRepository, demandService, userService, conversationService);

        User publisher = user(1L, "发起人");
        User acceptor = user(2L, "参加同学");
        Demand demand = demand(10L, publisher, 1);
        demand.setStatus(DemandStatus.IN_PROGRESS.code());
        demand.setAcceptedPerson(1);
        Acceptance acceptance = new Acceptance();
        acceptance.setId(20L);
        acceptance.setDemand(demand);
        acceptance.setAcceptor(acceptor);
        acceptance.setStatus(AcceptanceStatus.IN_PROGRESS.code());
        acceptance.setAcceptedAt(LocalDateTime.now().minusHours(1));
        when(acceptanceRepository.findById(20L)).thenReturn(Optional.of(acceptance));
        when(demandService.lockDemand(10L)).thenReturn(demand);
        when(acceptanceRepository.findLockedById(20L)).thenReturn(Optional.of(acceptance));
        when(acceptanceRepository.save(acceptance)).thenReturn(acceptance);
        when(acceptanceRepository.countByDemand_IdAndStatusIn(anyLong(), any())).thenReturn(0L);

        AcceptanceResponse response = service.complete(1L, 20L);

        assertEquals(AcceptanceStatus.COMPLETED.code(), response.status());
        verify(demandService).markCompleted(demand);
        verify(conversationService).completeDemandConversations(10L);
    }

    @Test
    void confirmingOneParticipantDoesNotCompleteUnderstaffedGroupRequest() {
        AcceptanceRepository acceptanceRepository = mock(AcceptanceRepository.class);
        DemandService demandService = mock(DemandService.class);
        UserService userService = mock(UserService.class);
        ConversationService conversationService = mock(ConversationService.class);
        AcceptanceService service = new AcceptanceService(
                acceptanceRepository, demandService, userService, conversationService);

        User publisher = user(1L, "发起人");
        User acceptor = user(2L, "参加同学");
        Demand demand = demand(10L, publisher, 3);
        demand.setStatus(DemandStatus.IN_PROGRESS.code());
        demand.setAcceptedPerson(1);
        Acceptance acceptance = new Acceptance();
        acceptance.setId(20L);
        acceptance.setDemand(demand);
        acceptance.setAcceptor(acceptor);
        acceptance.setStatus(AcceptanceStatus.IN_PROGRESS.code());
        acceptance.setAcceptedAt(LocalDateTime.now().minusHours(1));
        when(acceptanceRepository.findById(20L)).thenReturn(Optional.of(acceptance));
        when(demandService.lockDemand(10L)).thenReturn(demand);
        when(acceptanceRepository.findLockedById(20L)).thenReturn(Optional.of(acceptance));
        when(acceptanceRepository.save(acceptance)).thenReturn(acceptance);
        when(acceptanceRepository.countByDemand_IdAndStatusIn(anyLong(), any())).thenReturn(0L);

        service.complete(1L, 20L);

        verify(demandService, never()).markCompleted(any());
        verify(demandService).refreshAfterAcceptanceAdded(demand);
    }

    private User user(Long id, String name) {
        User user = new User();
        user.setId(id);
        user.setName(name);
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
