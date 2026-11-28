package com.campusgigs.dao.hibernate;

import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.User;
import com.campusgigs.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;
import java.util.List;
import java.util.Locale;

public class UserDAO implements UserRepository {
    @Override public void save(User user) {
        inTransaction(session -> session.persist(user));
    }

    @Override public User findByEmail(String email) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("from User u where lower(u.email) = :email", User.class)
                    .setParameter("email", email.toLowerCase(Locale.ROOT))
                    .uniqueResult();
        }
    }

    @Override public User findById(int id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.get(User.class, id);
        }
    }

    @Override public List<User> findAll() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("from User u order by u.userId", User.class).list();
        }
    }

    @Override public void updateProfile(User user) {
        inTransaction(session -> session.merge(user));
    }

    @Override public void updateStatus(int id, String status) {
        inTransaction(session -> {
            User user = session.get(User.class, id);
            if (user == null) throw new IllegalArgumentException("User not found");
            user.setAccountStatus(status);
        });
    }

    private void inTransaction(java.util.function.Consumer<Session> action) {
        Transaction transaction = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            transaction = session.beginTransaction();
            action.accept(session);
            transaction.commit();
        } catch (RuntimeException ex) {
            if (transaction != null && transaction.isActive()) transaction.rollback();
            throw ex;
        }
    }
}
