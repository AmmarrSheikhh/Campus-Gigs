package com.campusgigs.test;

import com.campusgigs.dao.ApplicationRepository;
import com.campusgigs.dao.GigRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.*;
import com.campusgigs.service.EscrowPaymentService;
import com.campusgigs.service.GigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GigServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final GigRepository gigsRepository = mock(GigRepository.class);
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final EscrowPaymentService escrow = mock(EscrowPaymentService.class);
    private GigService gigs;
    private Client client;
    private Freelancer freelancer;

    @BeforeEach
    void setUp() {
        gigs = new GigService(users, gigsRepository, applications, escrow);
        client = new Client("Client", "client@test.local", "hash", "CS", "A");
        freelancer = new Freelancer("Freelancer", "freelancer@test.local", "hash");
        when(users.findById(1)).thenReturn(client);
        when(users.findById(2)).thenReturn(freelancer);
    }

    @Test
    void createNormalizesMoneyAndDeduplicatesSkillsBeforeEscrowing() {
        when(escrow.createGig(any())).thenReturn(41);

        int id = gigs.create(new CreateGigCommand(1, "  Build tool  ", "Description",
                new BigDecimal("250.0"), LocalDateTime.now().plusDays(1),
                List.of(3, 3, 4)));

        assertEquals(41, id);
        var command = org.mockito.ArgumentCaptor.forClass(CreateGigCommand.class);
        verify(escrow).createGig(command.capture());
        assertEquals("Build tool", command.getValue().title());
        assertEquals(new BigDecimal("250.00"), command.getValue().budget());
        assertEquals(List.of(3, 4), command.getValue().skillIds());
    }

    @Test
    void createRejectsInvalidMoneyTitleDeadlineAndSkillIdentifiers() {
        assertThrows(IllegalArgumentException.class, () -> gigs.create(null));
        assertThrows(IllegalArgumentException.class, () -> create(" ", BigDecimal.TEN,
                LocalDateTime.now().plusDays(1), List.of()));
        assertThrows(IllegalArgumentException.class, () -> create("Title", BigDecimal.ZERO,
                LocalDateTime.now().plusDays(1), List.of()));
        assertThrows(IllegalArgumentException.class, () -> create("Title",
                new BigDecimal("10000000000.00"), LocalDateTime.now().plusDays(1), List.of()));
        assertThrows(IllegalArgumentException.class, () -> create("Title",
                new BigDecimal("2.001"), LocalDateTime.now().plusDays(1), List.of()));
        assertThrows(IllegalArgumentException.class, () -> create("Title", BigDecimal.TEN,
                LocalDateTime.now(), List.of()));
        assertThrows(IllegalArgumentException.class, () -> create("Title", BigDecimal.TEN,
                LocalDateTime.now().plusDays(1), List.of(0)));
        verify(escrow, never()).createGig(any());
    }

    @Test
    void browsingValidatesFiltersAndPaginationAndReturnsCounts() {
        when(gigsRepository.countOpen(any())).thenReturn(1L);
        when(gigsRepository.findOpen(any(), anyInt(), anyInt())).thenReturn(List.of(openGig()));

        GigService.GigPage result = gigs.browse(
                new GigFilter(null, new BigDecimal("10.0"), new BigDecimal("20.00"), null),
                2, 10);
        assertEquals(1, result.totalItems());
        assertEquals(1, result.totalPages());
        verify(gigsRepository).findOpen(any(), eq(10), eq(10));

        assertThrows(IllegalArgumentException.class, () -> gigs.browse(null, 0, 10));
        assertThrows(IllegalArgumentException.class, () -> gigs.browse(null, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> gigs.browse(null,
                Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> gigs.browse(
                new GigFilter(0, null, null, null), 1, 10));
        assertThrows(IllegalArgumentException.class, () -> gigs.browse(
                new GigFilter(null, new BigDecimal("-1"), null, null), 1, 10));
        assertThrows(IllegalArgumentException.class, () -> gigs.browse(
                new GigFilter(null, new BigDecimal("20"), new BigDecimal("10"), null), 1, 10));
    }

    @Test
    void mineReturnsUserGigsAndRejectsMissingInactiveOrAdminAccounts() {
        when(gigsRepository.findByUser(1)).thenReturn(List.of(openGig()));
        Client inactive = new Client("Inactive", "inactive@test.local", "hash", "CS", "A");
        inactive.setActive(false);
        when(users.findById(3)).thenReturn(inactive);
        when(users.findById(4)).thenReturn(new Administrator(
                "Admin", "admin@test.local", "hash", "ADMIN-4"));

        assertEquals(1, gigs.mine(1).size());
        assertThrows(SecurityException.class, () -> gigs.mine(99));
        assertThrows(SecurityException.class, () -> gigs.mine(3));
        assertThrows(SecurityException.class, () -> gigs.mine(4));
    }

    @Test
    void clientOperationsCheckOwnershipAndUpdateOnlyOpenGig() {
        when(gigsRepository.findById(10)).thenReturn(Optional.of(openGig()));
        when(gigsRepository.findById(12)).thenReturn(Optional.of(summary(
                12, 1, GigStatus.IN_PROGRESS, 2)));
        when(gigsRepository.findById(11)).thenReturn(Optional.of(summary(
                11, 99, GigStatus.OPEN, null)));

        gigs.update(10, 1, new GigUpdateCommand("Edited", "Updated",
                LocalDateTime.now().plusDays(3), List.of(4, 4)));
        verify(gigsRepository).updateOpen(eq(10), eq(1), any());
        gigs.cancel(10, 1);
        verify(escrow).cancel(10, 1);
        assertThrows(SecurityException.class, () -> gigs.cancel(11, 1));
        assertThrows(IllegalStateException.class, () -> gigs.update(12, 1,
                new GigUpdateCommand("Title", null, LocalDateTime.now().plusDays(2), null)));
    }

    @Test
    void applicationAndSubmissionActionsRequireTheRightUserAndState() {
        when(gigsRepository.findById(10)).thenReturn(Optional.of(openGig()));
        when(gigsRepository.findById(13)).thenReturn(Optional.of(summary(
                13, 1, GigStatus.IN_PROGRESS, 2)));
        when(applications.findByGigAndFreelancer(10, 2)).thenReturn(Optional.empty());

        gigs.apply(10, 2, "Cover note", null);
        verify(applications).save(10, 2, "Cover note", null);
        assertThrows(IllegalStateException.class,
                () -> gigs.apply(13, 2, "Closed gig", null));
        assertThrows(SecurityException.class, () -> gigs.apply(10, 1, "Note", null));
        assertThrows(IllegalArgumentException.class, () -> gigs.apply(10, 2, " ", null));

        assertThrows(SecurityException.class, () -> gigs.submit(10, 2, "Submitted work"));
        assertThrows(SecurityException.class, () -> gigs.apply(10, 99, "Note", null));
    }

    @Test
    void applicationReviewAndHiringRejectNonownersAndNonpendingApplications() {
        when(gigsRepository.findById(10)).thenReturn(Optional.of(openGig()));
        when(gigsRepository.findById(11)).thenReturn(Optional.of(summary(
                11, 99, GigStatus.OPEN, null)));
        when(applications.findById(20)).thenReturn(Optional.of(new ApplicationSummary(
                20, 10, 2, "Freelancer", "Note", null, ApplicationStatus.ACCEPTED,
                LocalDateTime.now())));

        assertThrows(SecurityException.class, () -> gigs.applicationsFor(11, 1));
        assertThrows(IllegalStateException.class, () -> gigs.hire(10, 1, 20));
        assertThrows(SecurityException.class, () -> gigs.hire(11, 1, 20));
        assertThrows(SecurityException.class, () -> gigs.approve(11, 1));
    }

    private int create(String title, BigDecimal budget, LocalDateTime deadline, List<Integer> skills) {
        return gigs.create(new CreateGigCommand(1, title, "Description", budget, deadline, skills));
    }

    private static GigSummary openGig() {
        return summary(10, 1, GigStatus.OPEN, null);
    }

    private static GigSummary summary(int id, int clientId, GigStatus status, Integer freelancerId) {
        return new GigSummary(id, clientId, freelancerId, "Gig", "Description",
                new BigDecimal("100.00"), LocalDateTime.now().plusDays(2), status,
                null, LocalDateTime.now(), List.of());
    }
}
