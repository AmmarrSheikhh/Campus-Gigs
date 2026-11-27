
package com.campusgigs.dal.hibernate;

import com.campusgigs.model.User;
import com.campusgigs.util.HibernateUtil;

import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.List;
import java.util.Locale;

public class UserDAO {

    public void save(User user) {

        Transaction tx = null;

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {

            tx = s.beginTransaction();
            s.persist(user);
            tx.commit();

        } catch (RuntimeException e) {

            if (tx != null && tx.isActive()) {
                tx.rollback();
            }

            throw e;
        }
    }

    public User findByEmail(String email) {

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {

            return s.createQuery(
                            "from User u where lower(u.email)=:email",
                            User.class
                    )
                    .setParameter("email", email.toLowerCase(Locale.ROOT))
                    .uniqueResult();
        }
    }

    public List<User> findAll() {

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {

            return s.createQuery(
                    "from User u order by u.userId",
                    User.class
            ).list();
        }
    }

    public void updateProfile(User user) {

        Transaction tx = null;

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {

            tx = s.beginTransaction();
            s.merge(user);
            tx.commit();

        } catch (RuntimeException e) {

            if (tx != null && tx.isActive()) {
                tx.rollback();
            }

            throw e;
        }
    }

    public void updateStatus(int id, boolean active) {

        Transaction tx = null;

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {

            tx = s.beginTransaction();

            User u = s.get(User.class, id);

            if (u == null) {
                throw new IllegalArgumentException("User not found");
            }

            u.setActive(active);
            tx.commit();

        } catch (RuntimeException e) {

            if (tx != null && tx.isActive()) {
                tx.rollback();
            }

            throw e;
        }
    }
}
