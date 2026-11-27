
package com.campusgigs.util;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;

public final class HibernateUtil {

    private static final SessionFactory SESSION_FACTORY =
            buildSessionFactory();

    private HibernateUtil() {}

    private static SessionFactory buildSessionFactory() {

        try {
            Configuration config =
                    new Configuration().configure("hibernate.cfg.xml");

            config.setProperty(
                    "hibernate.connection.url",
                    System.getenv().getOrDefault(
                            "CAMPUS_GIGS_DB_URL",
                            "jdbc:mysql://localhost:3306/campus_gigs?useSSL=false&serverTimezone=UTC"
                    )
            );

            config.setProperty(
                    "hibernate.connection.username",
                    System.getenv().getOrDefault(
                            "CAMPUS_GIGS_DB_USER", "root"
                    )
            );

            config.setProperty(
                    "hibernate.connection.password",
                    System.getenv().getOrDefault(
                            "CAMPUS_GIGS_DB_PASSWORD", ""
                    )
            );

            return config.buildSessionFactory();

        } catch (Throwable ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    public static SessionFactory getSessionFactory() {
        return SESSION_FACTORY;
    }

    public static void shutdown() {
        if (!SESSION_FACTORY.isClosed()) {
            SESSION_FACTORY.close();
        }
    }
}
