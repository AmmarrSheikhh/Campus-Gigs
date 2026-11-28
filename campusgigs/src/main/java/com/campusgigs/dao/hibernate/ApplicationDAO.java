package com.campusgigs.dao.hibernate;

import com.campusgigs.dao.ApplicationRepository;
import com.campusgigs.model.*;
import com.campusgigs.util.HibernateUtil;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import org.hibernate.Transaction;
import org.hibernate.exception.ConstraintViolationException;

import java.math.BigDecimal;
import java.util.List;

public final class ApplicationDAO implements ApplicationRepository {
    private static final String SUMMARY =
            "select new com.campusgigs.model.ApplicationSummary(a.applicationId, a.gigId, "
                    + "a.freelancerId, a.freelancer.fullName, a.coverNote, a.proposedBid, "
                    + "a.status, a.createdAt) from GigApplication a ";

    @Override
    public java.util.Optional<ApplicationSummary> findById(int applicationId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery(SUMMARY + "where a.applicationId = :applicationId",
                            ApplicationSummary.class)
                    .setParameter("applicationId", applicationId)
                    .uniqueResultOptional();
        }
    }

    @Override
    public java.util.Optional<ApplicationSummary> findByGigAndFreelancer(
            int gigId, int freelancerId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery(SUMMARY
                            + "where a.gigId = :gigId and a.freelancerId = :freelancerId",
                            ApplicationSummary.class)
                    .setParameter("gigId", gigId)
                    .setParameter("freelancerId", freelancerId)
                    .uniqueResultOptional();
        }
    }

    @Override
    public List<ApplicationSummary> findByGig(int gigId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery(SUMMARY + "where a.gigId = :gigId "
                            + "order by a.createdAt asc, a.applicationId asc",
                            ApplicationSummary.class)
                    .setParameter("gigId", gigId)
                    .list();
        }
    }

    @Override
    public void save(int gigId, int freelancerId, String coverNote, BigDecimal proposedBid) {
        try {
            inTransaction(session -> {
                Gig gig = session.createQuery("from Gig g where g.gigId = :gigId", Gig.class)
                        .setParameter("gigId", gigId)
                        .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                        .uniqueResult();
                if (gig == null) throw new IllegalArgumentException("Gig not found");
                if (gig.getStatus() != GigStatus.OPEN) {
                    throw new IllegalStateException("Applications are closed for this gig");
                }
                Long existing = session.createQuery("select count(a.applicationId) "
                                + "from GigApplication a where a.gigId = :gigId "
                                + "and a.freelancerId = :freelancerId", Long.class)
                        .setParameter("gigId", gigId)
                        .setParameter("freelancerId", freelancerId)
                        .uniqueResult();
                if (existing != null && existing > 0) {
                    throw new IllegalStateException("You have already applied to this gig");
                }
                Freelancer freelancer = session.get(Freelancer.class, freelancerId);
                if (freelancer == null || !freelancer.isActive()) {
                    throw new IllegalArgumentException("Active freelancer account not found");
                }
                session.persist(new GigApplication(gig, freelancer, coverNote, proposedBid));
            });
        } catch (ConstraintViolationException ex) {
            throw new IllegalStateException("You have already applied to this gig", ex);
        }
    }

    private static void inTransaction(java.util.function.Consumer<Session> action) {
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

