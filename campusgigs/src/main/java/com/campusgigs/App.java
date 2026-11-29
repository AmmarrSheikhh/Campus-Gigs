package com.campusgigs;

import com.campusgigs.controller.*;
import com.campusgigs.dao.hibernate.ApplicationDAO;
import com.campusgigs.dao.hibernate.GigDAO;
import com.campusgigs.dao.hibernate.SkillDAO;
import com.campusgigs.dao.hibernate.UserDAO;
import com.campusgigs.service.AdminService;
import com.campusgigs.service.AuthService;
import com.campusgigs.service.ProfileService;
import com.campusgigs.dao.hibernate.DisputeDAO;
import com.campusgigs.dao.jdbc.EscrowTransactionDAO;
import com.campusgigs.dao.jdbc.GigActivityDAO;
import com.campusgigs.dao.jdbc.LedgerDAO;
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
import com.campusgigs.util.SnapshotSerializer;
import io.javalin.Javalin;

public final class App {
    public static void main(String[] args) {
        HibernateUtil.getSessionFactory();
        UserDAO users = new UserDAO();
        SkillDAO skills = new SkillDAO();
        PasswordHasher passwords = new PasswordHasher();
        DataSeeder seeder = new DataSeeder(users, passwords);
        seeder.seedAdmin("Campus Gigs Admin", "admin@campusgigs.local",
                "Admin@123", "ADMIN-001");
        seeder.seedClient("Demo Client", "client@campusgigs.local",
                "Client@123", "Computer Science", "A");
        seeder.seedFreelancer("Demo Freelancer", "freelancer@campusgigs.local",
                "Freelancer@123");
        AuthService auth = new AuthService(users, passwords);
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
        GigService gigService = new GigService(users, new GigDAO(),
                new ApplicationDAO(), escrowService);

        Javalin app = Javalin.create(config -> {
            config.staticFiles.add("/public");
        }).start(7070);

        app.get("/freelancer", ctx -> ctx.redirect("/freelancer.html"));
        app.get("/client", ctx -> ctx.redirect("/client.html"));
        app.get("/admin", ctx -> ctx.redirect("/admin.html"));

        AuthGuard.register(app, users);
        new AuthController(app, auth, users);
        new ProfileController(app, profiles);
        new AdminController(app, admin, activity);
        new EscrowController(app, ledgerService);
        new DisputeController(app, disputeService, snapshotService, disputes);
        new GigController(app, gigService);

        Runtime.getRuntime().addShutdownHook(new Thread(HibernateUtil::shutdown));
    }
}
