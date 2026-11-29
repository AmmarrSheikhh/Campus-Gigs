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
        AdminService admin = new AdminService(users);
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
        NotificationService notifications = new NotificationService(new NotificationDAO());
        GigService gigService = new GigService(users, new GigDAO(),
                new ApplicationDAO(), escrowService, notifications, new HireRequestDAO());

        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "7070"));
        Javalin app = Javalin.create(config -> {
            config.staticFiles.add("/public");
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
        new AuthController(app, auth, users, SmtpPasswordResetMailer.fromEnvironmentWithLocalFallback());
        new ProfileController(app, profiles);
        new AdminController(app, admin, activity);
        new EscrowController(app, ledgerService);
        new DisputeController(app, disputeService, snapshotService, disputes,
                new DisputeCenterService(disputeService, new DisputeViewDAO(), new GigDAO(),
                        users, notifications));
        new GigController(app, gigService);
        new PortfolioController(app, new PortfolioService(users, new GigDAO(),
                new PortfolioDAO(), new ReviewDAO(), notifications));
        new NotificationController(app, notifications);
        new BoardController(app, new BoardService(users, new GigDAO(), new TaskCardDAO(), notifications));

        Runtime.getRuntime().addShutdownHook(new Thread(HibernateUtil::shutdown));
    }
}
