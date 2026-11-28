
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

            String testUrl = System.getenv("CAMPUS_GIGS_TEST_H2");
            if ("true".equalsIgnoreCase(testUrl)) {
                config.setProperty("hibernate.connection.driver_class", "org.h2.Driver");
                config.setProperty("hibernate.connection.url",
                        "jdbc:h2:mem:test;MODE=MSSQLServer;DB_CLOSE_DELAY=-1");
                config.setProperty("hibernate.connection.username", "sa");
                config.setProperty("hibernate.connection.password", "");
                config.setProperty("hibernate.dialect", "org.hibernate.dialect.H2Dialect");
                config.setProperty("hibernate.hbm2ddl.auto", "create-drop");
                return config.buildSessionFactory();
            }

            config.setProperty("hibernate.connection.url",
                    System.getenv().getOrDefault("CAMPUS_GIGS_DB_URL",
                            "jdbc:sqlserver://localhost:1433;databaseName=CampusGigs;encrypt=true;trustServerCertificate=true"));

            config.setProperty(
                    "hibernate.connection.username",
                    System.getenv().getOrDefault(
                            "CAMPUS_GIGS_DB_USER", "campusgigs"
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
