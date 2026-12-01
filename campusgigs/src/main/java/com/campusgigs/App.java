package com.campusgigs;

import com.campusgigs.controller.*;
import com.campusgigs.dao.hibernate.ApplicationDAO;
import com.campusgigs.dao.hibernate.GigDAO;
import com.campusgigs.dao.hibernate.SkillDAO;
import com.campusgigs.dao.hibernate.UserDAO;
import com.campusgigs.dao.jdbc.PasswordResetTokenDAO;
import com.campusgigs.service.AdminService;
import com.campusgigs.service.AuthService;
import com.campusgigs.service.ProfileService;
import com.campusgigs.dao.hibernate.DisputeDAO;
import com.campusgigs.dao.jdbc.EscrowTransactionDAO;
import com.campusgigs.dao.jdbc.GigActivityDAO;
import com.campusgigs.dao.jdbc.LedgerDAO;
import com.campusgigs.dao.jdbc.HireRequestDAO;
import com.campusgigs.dao.jdbc.NotificationDAO;
import com.campusgigs.dao.jdbc.PortfolioDAO;
import com.campusgigs.service.NotificationService;
import com.campusgigs.service.BoardService;
import com.campusgigs.service.DisputeCenterService;
import com.campusgigs.dao.jdbc.DisputeViewDAO;
import com.campusgigs.dao.jdbc.TaskCardDAO;
import com.campusgigs.dao.jdbc.ReviewDAO;
import com.campusgigs.dao.jdbc.AdminDAO;
import com.campusgigs.dao.jdbc.ClientReviewDAO;
import com.campusgigs.dao.jdbc.MessageDAO;
import com.campusgigs.service.ClientReviewService;
import com.campusgigs.service.MessageService;
import com.campusgigs.service.ProfilePhotoService;
import com.campusgigs.service.PasswordResetService;
import com.campusgigs.service.ResumeService;
import com.campusgigs.service.WalletService;
import com.campusgigs.dao.jdbc.ResumeDAO;
import com.campusgigs.dao.jdbc.PasswordRequestDAO;
import com.campusgigs.dao.jdbc.WalletDAO;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.campusgigs.service.TransactionAdminService;
import com.campusgigs.dao.jdbc.ProfilePhotoDAO;
import com.campusgigs.dao.jdbc.TransactionDAO;
import com.campusgigs.service.PortfolioService;
import com.campusgigs.service.AdminActivityService;
import com.campusgigs.service.DisputeService;
import com.campusgigs.service.EscrowPaymentService;
import com.campusgigs.service.LedgerService;
import com.campusgigs.service.GigService;
import com.campusgigs.service.SnapshotService;
import com.campusgigs.service.dispute.ResolutionStrategyRegistry;
import com.campusgigs.util.HibernateUtil;
import com.campusgigs.util.JDBCConnectionManager;
import com.campusgigs.util.PasswordHasher;
import com.campusgigs.util.SmtpPasswordResetMailer;
import com.campusgigs.util.SnapshotSerializer;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.campusgigs.util.SchemaBootstrap;
import io.javalin.Javalin;
import io.javalin.json.JavalinJackson;

public final class App {
    private static final Logger LOGGER = LoggerFactory.getLogger(App.class);

    public static void main(String[] args) {
        HibernateUtil.getSessionFactory();
        SchemaBootstrap.ensureSupportTables(
                System.getenv().getOrDefault("CAMPUS_GIGS_DB_URL", JDBCConnectionManager.DEFAULT_URL),
                JDBCConnectionManager::getUncheckedConnection);
        UserDAO users = new UserDAO();
        SkillDAO skills = new SkillDAO();
        PasswordHasher passwords = new PasswordHasher();
        DataSeeder seeder = new DataSeeder(users, passwords);
        // Override these in production: the defaults are public demo credentials.
        seeder.seedAdmin("Campus Gigs Admin",
                System.getenv().getOrDefault("CAMPUS_GIGS_ADMIN_EMAIL", "admin@campusgigs.local"),
                System.getenv().getOrDefault("CAMPUS_GIGS_ADMIN_PASSWORD", "Admin@123"),
                "ADMIN-001");
        AuthService auth = new AuthService(users, passwords, new PasswordResetTokenDAO());
        ProfileService profiles = new ProfileService(users, skills);
        NotificationService notifications = new NotificationService(new NotificationDAO());
        AdminService admin = new AdminService(users, new AdminDAO(), notifications);
        LedgerDAO ledger = new LedgerDAO();
        AdminActivityService activity = new AdminActivityService(users,
                new GigActivityDAO(JDBCConnectionManager::getUncheckedConnection), ledger);
        ResolutionStrategyRegistry strategies = new ResolutionStrategyRegistry();
        EscrowTransactionDAO escrow = new EscrowTransactionDAO(
                JDBCConnectionManager::getUncheckedConnection, strategies);
        DisputeDAO disputes = new DisputeDAO();
        EscrowPaymentService escrowService = new EscrowPaymentService(escrow);
        DisputeService disputeService = new DisputeService(escrow, strategies);
        LedgerService ledgerService = new LedgerService(ledger);
        SnapshotService snapshotService = new SnapshotService(
                disputes, ledger, new SnapshotSerializer());
        GigService gigService = new GigService(users, new GigDAO(),
                new ApplicationDAO(), escrowService, notifications, new HireRequestDAO());

        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "7070"));
        Javalin app = Javalin.create(config -> {
            config.staticFiles.add("/public");
            // Resume PDFs are up to 4 MB (default limit is 1 MB).
            config.http.maxRequestSize = 5L * 1024 * 1024;
            config.jsonMapper(new JavalinJackson().updateMapper(mapper -> mapper
                    .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                    // ISO strings ("2026-12-20T18:00:00") instead of [2026,12,20,18,0]
                    .configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false)));
        });
        app.exception(Exception.class, (ex, ctx) -> ErrorMapper.handle(ctx, ex));
        app.start(port);

        app.get("/freelancer", ctx -> ctx.redirect("/freelancer.html"));
        app.get("/client", ctx -> ctx.redirect("/client.html"));
        app.get("/admin", ctx -> ctx.redirect("/admin.html"));

        AuthGuard.register(app, users);
        SmtpPasswordResetMailer mailer = SmtpPasswordResetMailer.fromEnvironment();
        String publicUrl = System.getenv("CAMPUS_GIGS_PUBLIC_URL");
        if (!mailer.isConfigured()) {
            LOGGER.warn("SMTP is not configured: 'Forgot password' requests notify administrators instead of emailing.");
        } else if (publicUrl == null || publicUrl.isBlank()) {
            LOGGER.warn("CAMPUS_GIGS_PUBLIC_URL is not set: reset emails are only sent on localhost; "
                    + "elsewhere administrators are notified instead.");
        }
        ExecutorService mailQueue = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "reset-mailer");
            thread.setDaemon(true);
            return thread;
        });
        new AuthController(app, auth, users,
                new PasswordResetService(auth, mailer, users, notifications, publicUrl, mailQueue,
                        new PasswordRequestDAO()));
        new ProfileController(app, profiles);
        new AdminController(app, admin, activity);
        new EscrowController(app, ledgerService);
        new DisputeController(app, disputeService, snapshotService,
                new DisputeCenterService(disputeService, new DisputeViewDAO(), new GigDAO(),
                        users, notifications));
        new GigController(app, gigService);
        new PortfolioController(app, new PortfolioService(users, new GigDAO(),
                new PortfolioDAO(), new ReviewDAO(), notifications));
        new NotificationController(app, notifications);
        new BoardController(app, new BoardService(users, new GigDAO(), new TaskCardDAO(), notifications));
        new MessageController(app, new MessageService(users, new MessageDAO()));
        AdminController.registerTransactions(app,
                new TransactionAdminService(new TransactionDAO(), notifications));
        new ProfilePhotoController(app, new ProfilePhotoService(users, new ProfilePhotoDAO()));
        new WalletController(app, new WalletService(users, new WalletDAO(), notifications,
                System.getenv("CAMPUS_GIGS_PAYMENT_INSTRUCTIONS")));
        new ResumeController(app, new ResumeService(users, new ResumeDAO()));
        new ClientReviewController(app, new ClientReviewService(users, new GigDAO(),
                new ClientReviewDAO(), notifications));

        Runtime.getRuntime().addShutdownHook(new Thread(HibernateUtil::shutdown));
    }
}
