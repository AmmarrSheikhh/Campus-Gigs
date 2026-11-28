package com.campusgigs;

import com.campusgigs.controller.*;
import com.campusgigs.dao.hibernate.SkillDAO;
import com.campusgigs.dao.hibernate.UserDAO;
import com.campusgigs.service.AdminService;
import com.campusgigs.service.AuthService;
import com.campusgigs.service.ProfileService;
import com.campusgigs.util.HibernateUtil;
import com.campusgigs.util.PasswordHasher;
import io.javalin.Javalin;

public final class App {
    public static void main(String[] args) {
        HibernateUtil.getSessionFactory();
        UserDAO users = new UserDAO();
        SkillDAO skills = new SkillDAO();
        PasswordHasher passwords = new PasswordHasher();
        AuthService auth = new AuthService(users, passwords);
        ProfileService profiles = new ProfileService(users, skills);
        AdminService admin = new AdminService(users);

        Javalin app = Javalin.create(config -> {
            config.staticFiles.add("/public");
        }).start(7070);

        AuthGuard.register(app);
        new AuthController(app, auth);
        new ProfileController(app, profiles, skills);
        new AdminController(app, admin);

        Runtime.getRuntime().addShutdownHook(new Thread(HibernateUtil::shutdown));
    }
}
