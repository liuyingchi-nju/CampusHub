package com.example.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.example.backend.domain.Statuses.DemandStatus;
import com.example.backend.dto.demand.DemandRequest;
import com.example.backend.dto.demand.DemandResponse;
import com.example.backend.entity.Demand;
import com.example.backend.entity.User;
import com.example.backend.exception.BusinessException;
import com.example.backend.repository.AcceptanceRepository;
import com.example.backend.repository.DemandRepository;

/**
 * 验证未填写完整的草稿可以暂存，但正式发布前仍必须补齐必填信息。
 */
class DemandServiceDraftTest {

    private DemandRepository demandRepository;
    private ZhipuImageService zhipuImageService;
    private DemandService service;
    private AtomicReference<Demand> savedDemand;

    @BeforeEach
    void setUp() {
        demandRepository = mock(DemandRepository.class);
        zhipuImageService = mock(ZhipuImageService.class);
        UserService userService = mock(UserService.class);
        User publisher = new User();
        publisher.setId(1L);
        publisher.setName("发布同学");
        when(userService.requireActiveUser(1L)).thenReturn(publisher);
        savedDemand = new AtomicReference<>();
        when(demandRepository.save(any(Demand.class))).thenAnswer(invocation -> {
            Demand demand = invocation.getArgument(0);
            demand.setId(99L);
            savedDemand.set(demand);
            return demand;
        });
        service = new DemandService(
                demandRepository,
                mock(AcceptanceRepository.class),
                userService,
                mock(ConversationService.class),
                zhipuImageService);
    }

    @Test
    void incompleteDraftCanBeStoredWithoutGeneratingImage() {
        DemandRequest request = new DemandRequest(
                "",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                false,
                true);

        DemandResponse response = service.create(1L, request);

        assertEquals(DemandStatus.DRAFT.code(), response.status());
        assertEquals("", response.title());
        assertEquals("", response.content());
        assertEquals("", response.category());
        assertEquals(0L, response.schoolId());
        assertEquals(1, response.needPerson());
        assertEquals(List.of(), response.picturesUrl());
        verify(zhipuImageService, never()).generate(any());
    }

    @Test
    void incompleteDraftStillCannotBePublished() {
        service.create(1L, new DemandRequest(
                "只有标题",
                "",
                List.of(),
                null,
                null,
                "",
                null,
                null,
                null,
                false,
                false));
        when(demandRepository.findLockedById(99L)).thenReturn(Optional.of(savedDemand.get()));

        assertThrows(BusinessException.class, () -> service.publish(1L, 99L));
    }

    @Test
    void immediatePublishStillRequiresCompleteInformation() {
        DemandRequest request = new DemandRequest(
                "",
                "",
                List.of(),
                null,
                null,
                "",
                null,
                null,
                null,
                true,
                false);

        assertThrows(BusinessException.class, () -> service.create(1L, request));
        verify(demandRepository, never()).save(any(Demand.class));
    }
}
