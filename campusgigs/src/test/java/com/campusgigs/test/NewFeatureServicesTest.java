package com.campusgigs.test;

import com.campusgigs.dao.AdminRepository;
import com.campusgigs.dao.ClientReviewRepository;
import com.campusgigs.dao.DisputeViewRepository;
import com.campusgigs.dao.GigRepository;
import com.campusgigs.dao.MessageRepository;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.*;
import com.campusgigs.service.AdminService;
import com.campusgigs.service.ClientReviewService;
import com.campusgigs.service.DisputeCenterService;
import com.campusgigs.service.DisputeService;
import com.campusgigs.service.MessageService;
import com.campusgigs.service.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class NewFeatureServicesTest {
    private final Map<Integer, User> byId = new HashMap<>();
    private UserRepository users;
    private Client client;
    private Client otherClient;
    private Freelancer freelancer;
    private Administrator admin;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        client = withId(new Client("Cara Client", "c@x", "h", "CS", "A"), 1);
        freelancer = withId(new Freelancer("Fred Free", "f@x", "h"), 2);
        admin = withId(new Administrator("Ada Admin", "a@x", "h", "ADMIN-1"), 3);
        otherClient = withId(new Client("Other Client", "o@x", "h", "CS", "B"), 4);
        users = mock(UserRepository.class);
        when(users.findById(anyInt())).thenAnswer(i -> byId.get(i.<Integer>getArgument(0)));
        when(users.findAll()).thenAnswer(i -> List.copyOf(byId.values()));
    }

    private <T extends User> T withId(T user, int id) throws ReflectiveOperationException {
        var field = User.class.getDeclaredField("userId");
        field.setAccessible(true);
        field.setInt(user, id);
        byId.put(id, user);
        return user;
    }

    /* ---------- Chat ---------- */

    @Test
    void chatAllowsClientFreelancerAndAdminPairsOnly() {
        MessageRepository repo = mock(MessageRepository.class);
        when(repo.send(anyInt(), anyInt(), anyString())).thenAnswer(i -> new ChatMessage(9,
                i.getArgument(0), i.getArgument(1), i.getArgument(2), false, null));
        MessageService chat = new MessageService(users, repo);

        assertEquals("hi", chat.send(1, 2, "  hi  ").body());
        chat.send(2, 1, "hello back");
        chat.send(1, 3, "help please");
        chat.send(3, 4, "admin here");
        assertThrows(SecurityException.class, () -> chat.send(1, 4, "client to client"));
        assertThrows(IllegalArgumentException.class, () -> chat.send(1, 2, "   "));
        assertThrows(IllegalArgumentException.class, () -> chat.send(1, 2, "x".repeat(2001)));
        assertThrows(IllegalArgumentException.class, () -> chat.send(1, 1, "me"));
        assertThrows(NoSuchElementException.class, () -> chat.send(1, 99, "nobody"));

        freelancer.setAccountStatus("SUSPENDED");
        assertThrows(IllegalStateException.class, () -> chat.send(1, 2, "are you there"));
        assertThrows(SecurityException.class, () -> chat.send(2, 1, "suspended sender"));
        verify(repo, times(4)).send(anyInt(), anyInt(), anyString());
    }

    @Test
    void openingAThreadMarksItReadAndAdminsSeeEveryone() {
        MessageRepository repo = mock(MessageRepository.class);
        when(repo.thread(1, 2, 300)).thenReturn(List.of());
        MessageService chat = new MessageService(users, repo);

        MessageService.Thread thread = chat.thread(1, 2);
        assertEquals("Fred Free", thread.with().fullName());
        assertTrue(thread.canReply());
        verify(repo).markRead(1, 2);
        assertThrows(SecurityException.class, () -> chat.thread(1, 4));
        assertThrows(NoSuchElementException.class, () -> chat.thread(1, 1));

        chat.contacts(3);
        verify(repo).allContacts(3);
        chat.contacts(1);
        verify(repo).workContacts(1);
        chat.conversations(1);
        verify(repo).conversations(1);
        chat.unread(1);
        verify(repo).countUnread(1);
    }

    /* ---------- Client reviews ---------- */

    @Test
    void onlyTheFreelancerOfACompletedGigCanRateTheClient() {
        GigRepository gigs = mock(GigRepository.class);
        ClientReviewRepository reviews = mock(ClientReviewRepository.class);
        when(gigs.findById(10)).thenReturn(Optional.of(gig(10, GigStatus.COMPLETED, 2)));
        when(gigs.findById(11)).thenReturn(Optional.of(gig(11, GigStatus.IN_PROGRESS, 2)));
        ClientReviewService service = new ClientReviewService(users, gigs, reviews, NotificationService.disabled());

        service.review(2, 10, 4, "  Clear brief ");
        verify(reviews).create(10, 1, 2, 4, "Clear brief");
        assertThrows(IllegalStateException.class, () -> service.review(2, 11, 4, null));
        assertThrows(IllegalArgumentException.class, () -> service.review(2, 10, 6, null));
        assertThrows(IllegalArgumentException.class, () -> service.review(2, 10, 3, "x".repeat(1001)));
        assertThrows(SecurityException.class, () -> service.review(1, 10, 4, null));
        assertThrows(NoSuchElementException.class, () -> service.review(2, 99, 4, null));
    }

    @Test
    void clientProfileAveragesRatingsAndHidesReviewers() {
        ClientReviewRepository reviews = mock(ClientReviewRepository.class);
        when(reviews.findByClient(1)).thenReturn(List.of(
                new ClientReview(1, 10, "Poster", 1, 2, 5, "Great", LocalDateTime.now()),
                new ClientReview(2, 11, "Site", 1, 7, 4, null, LocalDateTime.now())));
        ClientReviewService service = new ClientReviewService(users, mock(GigRepository.class), reviews, null);

        ClientReviewService.ClientProfile profile = service.profile(1);
        assertEquals(new BigDecimal("4.5"), profile.rating());
        assertEquals(2, profile.reviewCount());
        assertTrue(profile.reviews().stream().allMatch(r -> r.freelancerId() == 0));
        assertThrows(NoSuchElementException.class, () -> service.profile(2));
    }

    /* ---------- Admin: users and gigs ---------- */

    @Test
    void adminCannotDeleteThemselvesAndDeletedUsersAreHidden() {
        AdminRepository repo = mock(AdminRepository.class);
        when(repo.deleteUser(2)).thenReturn(AdminRepository.Deletion.ANONYMISED);
        AdminService service = new AdminService(users, repo, NotificationService.disabled());

        assertThrows(IllegalArgumentException.class, () -> service.deleteUser(3, 3));
        assertThrows(NoSuchElementException.class, () -> service.deleteUser(3, 99));
        assertEquals(AdminRepository.Deletion.ANONYMISED, service.deleteUser(3, 2));

        when(users.findAll()).thenReturn(List.of(client, freelancer));
        assertEquals(2, service.listUsers().size());
        assertThrows(IllegalStateException.class,
                () -> new AdminService(users).listGigs("ACTIVE", null));
    }

    @Test
    void removingAGigNeedsAReasonAndNotifiesBothParties() {
        AdminRepository repo = mock(AdminRepository.class);
        when(repo.removeGig(10)).thenReturn(new RemovedGig(10, "Poster", 1, 2, new BigDecimal("50.00")));
        NotificationService notifications = mock(NotificationService.class);
        AdminService service = new AdminService(users, repo, notifications);

        assertThrows(IllegalArgumentException.class, () -> service.removeGig(10, " "));
        assertThrows(IllegalArgumentException.class, () -> service.removeGig(10, "x".repeat(161)));
        service.removeGig(10, "Spam");
        verify(notifications).notify(eq(1), eq("GIG_REMOVED"), contains("50.00 tokens were refunded"), eq(10));
        verify(notifications).notify(eq(2), eq("GIG_REMOVED"), contains("Spam"), eq(10));
    }

    /* ---------- Disputes: who can be ruled against ---------- */

    @Test
    void disputeRaiserCannotBeRuledAgainstInFull() {
        assertEquals(List.of("REFUND", "SPLIT"), AdminDisputeView.allowedFor("CLIENT"));
        assertEquals(List.of("RELEASE", "SPLIT"), AdminDisputeView.allowedFor("FREELANCER"));

        DisputeViewRepository views = mock(DisputeViewRepository.class);
        when(views.findAdminById(1)).thenReturn(Optional.of(dispute(1, "CLIENT", "OPEN")));
        when(views.findAdminById(2)).thenReturn(Optional.of(dispute(2, "FREELANCER", "OPEN")));
        when(views.findAdminById(3)).thenReturn(Optional.of(dispute(3, "CLIENT", "RESOLVED")));
        DisputeCenterService center = new DisputeCenterService(new DisputeService(null, null), views,
                mock(GigRepository.class), users, NotificationService.disabled());

        center.requireAllowedResolution(1, "refund");
        center.requireAllowedResolution(1, "SPLIT");
        assertThrows(IllegalArgumentException.class, () -> center.requireAllowedResolution(1, "RELEASE"));
        center.requireAllowedResolution(2, "RELEASE");
        assertThrows(IllegalArgumentException.class, () -> center.requireAllowedResolution(2, "REFUND"));
        assertThrows(IllegalStateException.class, () -> center.requireAllowedResolution(3, "REFUND"));
        assertThrows(NoSuchElementException.class, () -> center.requireAllowedResolution(4, "REFUND"));
    }

    /* ---------- Profile photos ---------- */

    @Test
    void photoUploadChecksTheRealFileTypeAndSize() {
        com.campusgigs.dao.ProfilePhotoRepository repo = mock(com.campusgigs.dao.ProfilePhotoRepository.class);
        com.campusgigs.service.ProfilePhotoService photos = new com.campusgigs.service.ProfilePhotoService(users, repo);
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x01};
        String jpegUrl = "data:image/jpeg;base64," + java.util.Base64.getEncoder().encodeToString(jpeg);

        photos.upload(1, jpegUrl);
        verify(repo).save(1, "image/jpeg", jpeg);
        // A PNG label on JPEG bytes, a text file, junk, and oversized files are all refused.
        assertThrows(IllegalArgumentException.class, () -> photos.upload(1, jpegUrl.replace("image/jpeg", "image/png")));
        assertThrows(IllegalArgumentException.class, () -> photos.upload(1, "data:image/jpeg;base64,"
                + java.util.Base64.getEncoder().encodeToString("hello".getBytes())));
        assertThrows(IllegalArgumentException.class, () -> photos.upload(1, "data:image/jpeg;base64,***"));
        assertThrows(IllegalArgumentException.class, () -> photos.upload(1, "not a data url"));
        byte[] big = new byte[400 * 1024 + 1];
        big[0] = (byte) 0xFF; big[1] = (byte) 0xD8; big[2] = (byte) 0xFF;
        assertThrows(IllegalArgumentException.class, () -> photos.upload(1, "data:image/jpeg;base64,"
                + java.util.Base64.getEncoder().encodeToString(big)));
        assertThrows(SecurityException.class, () -> photos.upload(99, jpegUrl));
        assertThrows(NoSuchElementException.class, () -> photos.photo(1));
    }

    /* ---------- Forgot password ---------- */

    private com.campusgigs.service.PasswordResetService resets(boolean smtp, String publicUrl,
                                                               com.campusgigs.service.PasswordResetMailer mailer,
                                                               NotificationService notifications) {
        when(mailer.isConfigured()).thenReturn(smtp);
        when(users.findByEmail("cara@campus.edu")).thenReturn(client);
        var auth = new com.campusgigs.service.AuthService(users,
                mock(com.campusgigs.util.PasswordEncoder.class),
                mock(com.campusgigs.dao.PasswordResetTokenRepository.class));
        return new com.campusgigs.service.PasswordResetService(auth, mailer, users, notifications, publicUrl, Runnable::run);
    }

    @Test
    void resetEmailsUseTheConfiguredSiteUrlNeverTheRequestHost() {
        var mailer = mock(com.campusgigs.service.PasswordResetMailer.class);
        var service = resets(true, "https://gigs.example.edu/", mailer, NotificationService.disabled());

        var result = service.request("cara@campus.edu", "https://evil.example");
        assertEquals(com.campusgigs.service.PasswordResetService.Delivery.EMAIL, result.delivery());
        verify(mailer).sendResetLink(eq("c@x"), startsWith("https://gigs.example.edu/reset-password.html?token="));
        // A second request within a minute is throttled, but gets the same answer.
        assertEquals(result.message(), service.request("cara@campus.edu", "https://evil.example").message());
        verify(mailer, times(1)).sendResetLink(anyString(), anyString());
        // Unknown emails get the identical message and send nothing.
        assertEquals(result.message(), service.request("nobody@campus.edu", "https://gigs.example.edu").message());
        assertThrows(IllegalArgumentException.class, () -> service.request("not-an-email", "https://x.edu"));
    }

    @Test
    void withoutASafeEmailSetupAdminsAreAskedToHelp() {
        var mailer = mock(com.campusgigs.service.PasswordResetMailer.class);
        NotificationService notifications = mock(NotificationService.class);
        // SMTP configured but no public URL on a public host: never email a Host-derived link.
        var service = resets(true, null, mailer, notifications);

        var result = service.request("cara@campus.edu", "https://some-host.example");
        assertEquals(com.campusgigs.service.PasswordResetService.Delivery.ADMIN, result.delivery());
        verify(mailer, never()).sendResetLink(anyString(), anyString());
        verify(notifications).notify(eq(3), eq("PASSWORD_HELP"), contains("Cara Client"), isNull());
        verify(notifications, never()).notify(eq(1), anyString(), anyString(), any());
        // On localhost the request URL is safe to use, so email works in local development.
        assertTrue(service.emailReady("http://localhost:7070"));

        var link = service.issueForUser(1, "https://admin-browser.example");
        assertTrue(link.url().startsWith("https://admin-browser.example/reset-password.html?token="));
        assertEquals("c@x", link.email());
        freelancer.setAccountStatus("SUSPENDED");
        assertThrows(IllegalStateException.class, () -> service.issueForUser(2, "https://x.edu"));
    }

    @Test
    void withoutEmailUsersChooseAPasswordAndAnotherAdminApprovesIt() {
        var mailer = mock(com.campusgigs.service.PasswordResetMailer.class);
        var repo = mock(com.campusgigs.dao.PasswordRequestRepository.class);
        NotificationService notifications = mock(NotificationService.class);
        var encoder = mock(com.campusgigs.util.PasswordEncoder.class);
        when(encoder.hash(anyString())).thenReturn("hashed");
        when(users.findByEmail("cara@campus.edu")).thenReturn(client);
        when(users.findByEmail("ada@campus.edu")).thenReturn(admin);
        var auth = new com.campusgigs.service.AuthService(users, encoder,
                mock(com.campusgigs.dao.PasswordResetTokenRepository.class));
        var service = new com.campusgigs.service.PasswordResetService(auth, mailer, users, notifications,
                null, Runnable::run, repo);

        assertEquals("ADMIN", service.mode("https://campus-gigs.onrender.com"));
        var result = service.requestApproval("cara@campus.edu", "NewPass@2026", " ID 123 ", "https://x.edu");
        verify(repo).create(1, "hashed", "ID 123");
        verify(notifications).notify(eq(3), eq("PASSWORD_REQUEST"), contains("Cara Client"), isNull());
        verify(notifications).notify(eq(1), eq("PASSWORD_ALERT"), anyString(), isNull());
        // Unknown email: same reply, nothing stored; throttled repeat: nothing stored either.
        assertEquals(result.message(), service.requestApproval("nobody@campus.edu", "NewPass@2026", null, "https://x.edu").message());
        service.requestApproval("cara@campus.edu", "Other@2026", null, "https://x.edu");
        verify(repo, times(1)).create(anyInt(), anyString(), any());
        verify(encoder, times(3)).hash(anyString());
        assertThrows(IllegalArgumentException.class, () -> service.requestApproval("cara@campus.edu", "short", null, "https://x.edu"));

        // An admin can't approve a change to their own password.
        when(repo.find(5)).thenReturn(Optional.of(new PasswordChangeRequest(5, 3, "Ada Admin", "a@x", "ADMINISTRATOR", null, "PENDING", LocalDateTime.now())));
        assertThrows(SecurityException.class, () -> service.approve(3, 5));
        when(repo.find(6)).thenReturn(Optional.of(new PasswordChangeRequest(6, 1, "Cara Client", "c@x", "CLIENT", null, "PENDING", LocalDateTime.now())));
        when(repo.approve(eq(6), eq(3), any())).thenReturn(new PasswordChangeRequest(6, 1, "Cara Client", "c@x", "CLIENT", null, "APPROVED", LocalDateTime.now()));
        assertEquals("APPROVED", service.approve(3, 6).status());

        // When email is set up, the approval route is closed and links are used instead.
        when(mailer.isConfigured()).thenReturn(true);
        var emailSite = new com.campusgigs.service.PasswordResetService(auth, mailer, users, notifications,
                "https://gigs.example.edu", Runnable::run, repo);
        assertEquals("EMAIL", emailSite.mode("https://gigs.example.edu"));
        assertThrows(IllegalStateException.class, () -> emailSite.requestApproval("cara@campus.edu", "NewPass@2026", null, "https://x"));
    }

    @Test
    void configuredAdminPasswordWinsOnEveryStart() {
        var encoder = mock(com.campusgigs.util.PasswordEncoder.class);
        when(encoder.hash(anyString())).thenAnswer(i -> "hash:" + i.getArgument(0));
        when(encoder.verify(anyString(), anyString())).thenAnswer(i -> ("hash:" + i.getArgument(0)).equals(i.getArgument(1)));
        var seeder = new com.campusgigs.DataSeeder(users, encoder);

        // First start: account is created (surrounding spaces ignored).
        seeder.seedAdmin("Admin", " boss@campus.edu ", " Strong#Pass1 ", "A-1");
        verify(users).save(argThat(u -> u.getEmail().equals("boss@campus.edu") && u.getPasswordHash().equals("hash:Strong#Pass1")));

        // Later start with a changed password: the existing admin is updated.
        admin.setPasswordHash("hash:Admin@123");
        when(users.findByEmail("a@x")).thenReturn(admin);
        seeder.seedAdmin("Admin", "a@x", "New#Pass2", "A-1");
        assertEquals("hash:New#Pass2", admin.getPasswordHash());
        verify(users).updateProfile(admin);

        // Same password: nothing written. A client account with that email is never promoted.
        seeder.seedAdmin("Admin", "a@x", "New#Pass2", "A-1");
        verify(users, times(1)).updateProfile(any());
        when(users.findByEmail("c@x")).thenReturn(client);
        seeder.seedAdmin("Admin", "c@x", "Whatever#1", "A-1");
        verify(users, times(1)).updateProfile(any());
        verify(users, times(1)).save(any());
    }

    /* ---------- Transactions ---------- */

    @Test
    void transactionChangesNeedAReasonAndNotifyBothPeople() {
        com.campusgigs.dao.TransactionRepository repo = mock(com.campusgigs.dao.TransactionRepository.class);
        when(repo.changeStatus(7, 3, "RELEASED", "Verified")).thenReturn(
                new StatusChangeResult(7, 10, "Poster", 1, 2, "HELD", "RELEASED", new BigDecimal("80.00")));
        NotificationService notifications = mock(NotificationService.class);
        var service = new com.campusgigs.service.TransactionAdminService(repo, notifications);

        assertThrows(IllegalArgumentException.class, () -> service.changeStatus(7, 3, "RELEASED", " "));
        assertThrows(IllegalArgumentException.class, () -> service.changeStatus(7, 3, " ", "why"));
        service.changeStatus(7, 3, "RELEASED", " Verified ");
        verify(notifications).notify(eq(2), eq("PAYMENT_UPDATED"), contains("released 80 tokens to you"), eq(10));
        verify(notifications).notify(eq(1), eq("PAYMENT_UPDATED"), contains("Reason: Verified"), eq(10));
        assertThrows(NoSuchElementException.class, () -> service.details(1));

        assertEquals(List.of("RELEASED", "REFUNDED", "FROZEN"), TransactionView.allowedFrom("HELD", "SUBMITTED", 2));
        assertEquals(List.of("REFUNDED"), TransactionView.allowedFrom("HELD", "OPEN", null));
        assertEquals(List.of("HELD"), TransactionView.allowedFrom("FROZEN", "DISPUTED", 2));
        assertTrue(TransactionView.allowedFrom("SPLIT", "COMPLETED", 2).isEmpty());
    }

    /* ---------- Tokens ---------- */

    @Test
    void onlyClientsBuyTokensAndAdminsAreNotified() {
        com.campusgigs.dao.WalletRepository repo = mock(com.campusgigs.dao.WalletRepository.class);
        NotificationService notifications = mock(NotificationService.class);
        var wallets = new com.campusgigs.service.WalletService(users, repo, notifications, null);

        wallets.requestTokens(1, new BigDecimal("500"), "JazzCash", " TXN-77 ", null);
        verify(repo).createRequest(1, new BigDecimal("500"), "JazzCash", "TXN-77", null);
        verify(notifications).notify(eq(3), eq("TOKEN_REQUEST"), contains("500 tokens"), isNull());
        assertThrows(SecurityException.class, () -> wallets.requestTokens(2, BigDecimal.TEN, "JazzCash", "TXN", null));
        assertThrows(IllegalArgumentException.class, () -> wallets.requestTokens(1, new BigDecimal("10.5"), "JazzCash", "TXN", null));
        assertThrows(IllegalArgumentException.class, () -> wallets.requestTokens(1, new BigDecimal("200000"), "JazzCash", "TXN", null));
        assertThrows(IllegalArgumentException.class, () -> wallets.requestTokens(1, BigDecimal.TEN, "Bitcoin", "TXN", null));
        assertThrows(IllegalArgumentException.class, () -> wallets.requestTokens(1, BigDecimal.TEN, "JazzCash", "x", null));
        when(repo.countPending(1)).thenReturn(3);
        assertThrows(IllegalStateException.class, () -> wallets.requestTokens(1, BigDecimal.TEN, "JazzCash", "TXN", null));

        when(repo.adjust(2, 3, new BigDecimal("-20"), "Fix")).thenReturn(new BigDecimal("80.00"));
        assertEquals(new BigDecimal("80.00"), wallets.adjust(3, 2, new BigDecimal("-20"), "Fix"));
        verify(notifications).notify(eq(2), eq("WALLET_ADJUSTED"), contains("removed 20 tokens"), isNull());
        assertThrows(IllegalArgumentException.class, () -> wallets.adjust(3, 2, BigDecimal.ZERO, "x"));
        assertThrows(IllegalArgumentException.class, () -> wallets.adjust(3, 2, BigDecimal.ONE, " "));
        assertThrows(IllegalArgumentException.class, () -> wallets.reject(3, 1, ""));
    }

    /* ---------- Resumes ---------- */

    @Test
    void resumesMustBeRealPdfsFromActiveFreelancers() {
        com.campusgigs.dao.ResumeRepository repo = mock(com.campusgigs.dao.ResumeRepository.class);
        var resumes = new com.campusgigs.service.ResumeService(users, repo);
        byte[] pdf = "%PDF-1.7 hello".getBytes();

        resumes.upload(2, "C:\\Users\\fred\\My CV <final>.PDF", pdf);
        verify(repo).save(2, "My CV _final_.pdf", pdf);
        assertThrows(IllegalArgumentException.class, () -> resumes.upload(2, "cv.pdf", "hello".getBytes()));
        assertThrows(IllegalArgumentException.class, () -> resumes.upload(2, "cv.pdf", new byte[0]));
        byte[] big = new byte[4 * 1024 * 1024 + 1];
        System.arraycopy(pdf, 0, big, 0, pdf.length);
        assertThrows(IllegalArgumentException.class, () -> resumes.upload(2, "cv.pdf", big));
        assertThrows(SecurityException.class, () -> resumes.upload(1, "cv.pdf", pdf));
        assertThrows(NoSuchElementException.class, () -> resumes.file(2));
        assertThrows(NoSuchElementException.class, () -> resumes.info(1));
    }

    private static GigSummary gig(int id, GigStatus status, Integer freelancerId) {
        return new GigSummary(id, 1, freelancerId, "Gig " + id, "desc", new BigDecimal("100.00"),
                LocalDateTime.now().plusDays(3), status, null, LocalDateTime.now(), List.of());
    }

    private static AdminDisputeView dispute(int id, String raisedByRole, String status) {
        int raisedBy = "CLIENT".equals(raisedByRole) ? 1 : 2;
        return new AdminDisputeView(id, 10, "Gig", null, new BigDecimal("100.00"), null, null,
                "DISPUTED", false, null, 0, 0, 1, "Cara", "c@x", 2, "Fred", "f@x", raisedBy,
                "Someone", raisedByRole, "reason", status, LocalDateTime.now(), null, null, null,
                null, null, null, AdminDisputeView.allowedFor(raisedByRole));
    }
}
