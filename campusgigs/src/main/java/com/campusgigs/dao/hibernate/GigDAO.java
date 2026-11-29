package com.campusgigs.dao.hibernate;

import com.campusgigs.dao.GigRepository;
import com.campusgigs.model.*;
import com.campusgigs.util.HibernateUtil;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import org.hibernate.Transaction;
import org.hibernate.query.Query;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Consumer;

public final class GigDAO implements GigRepository {
    private static final String SUMMARY_SELECT =
            "select g.gigId, g.clientId, g.assignedFreelancerId, g.title, g.description, "
                    + "g.budgetTokens, g.deadline, g.status, g.submissionNotes, g.createdAt ";

    @Override
    public Optional<GigSummary> findById(int gigId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<Object[]> rows = session.createQuery(
                            SUMMARY_SELECT + "from Gig g where g.gigId = :gigId", Object[].class)
                    .setParameter("gigId", gigId)
                    .list();
            return summarize(session, rows).stream().findFirst();
        }
    }

    @Override
    public List<GigSummary> findOpen(GigFilter filter, int offset, int limit) {
        QueryDefinition definition = openQuery(filter, false);
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<Object[]> query = session.createQuery(definition.hql(), Object[].class);
            apply(query, definition.parameters());
            query.setFirstResult(offset);
            query.setMaxResults(limit);
            return summarize(session, query.list());
        }
    }

    @Override
    public long countOpen(GigFilter filter) {
        QueryDefinition definition = openQuery(filter, true);
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Query<Long> query = session.createQuery(definition.hql(), Long.class);
            apply(query, definition.parameters());
            return query.uniqueResult();
        }
    }

    @Override
    public List<GigSummary> findByUser(int userId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            List<Object[]> rows = session.createQuery(SUMMARY_SELECT
                            + "from Gig g where g.clientId = :userId "
                            + "or g.assignedFreelancerId = :userId "
                            + "or exists (select a.applicationId from GigApplication a "
                            + "where a.gigId = g.gigId and a.freelancerId = :userId) "
                            + "order by g.createdAt desc, g.gigId desc", Object[].class)
                    .setParameter("userId", userId)
                    .list();
            return summarize(session, rows);
        }
    }

    @Override
    public void updateOpen(int gigId, int clientId, GigUpdateCommand update) {
        inTransaction(session -> {
            Gig gig = lockedGig(session, gigId);
            requireOpenGigOwner(gig, clientId);
            gig.setTitle(update.title());
            gig.setDescription(update.description());
            gig.setDeadline(update.deadline());
            gig.setSkills(resolveSkills(session, update.skillIds()));
        });
    }

    @Override
    public void hire(int gigId, int clientId, int applicationId) {
        inTransaction(session -> {
            Gig gig = lockedGig(session, gigId);
            requireOpenGigOwner(gig, clientId);
            GigApplication selected = session.get(GigApplication.class, applicationId);
            if (selected == null || selected.getGigId() != gigId) {
                throw new NoSuchElementException("Application not found for this gig");
            }
            if (selected.getStatus() != ApplicationStatus.PENDING) {
                throw new IllegalStateException("Application is no longer available");
            }
            if (!selected.getFreelancer().isActive()) {
                throw new IllegalStateException("Suspended freelancers cannot be hired");
            }
            gig.setAssignedFreelancer(selected.getFreelancer());
            gig.setStatus(GigStatus.IN_PROGRESS);
            List<GigApplication> applications = session.createQuery(
                            "from GigApplication a where a.gigId = :gigId", GigApplication.class)
                    .setParameter("gigId", gigId)
                    .list();
            for (GigApplication application : applications) {
                application.setStatus(application == selected
                        ? ApplicationStatus.ACCEPTED : ApplicationStatus.REJECTED);
            }
        });
    }

    @Override
    public void submitWork(int gigId, int freelancerId, String notes) {
        inTransaction(session -> {
            Gig gig = lockedGig(session, gigId);
            if (gig == null || gig.getStatus() != GigStatus.IN_PROGRESS
                    || !Integer.valueOf(freelancerId).equals(gig.getAssignedFreelancerId())) {
                throw new IllegalStateException("Only the assigned freelancer can submit this gig");
            }
            gig.setSubmissionNotes(notes);
            gig.setStatus(GigStatus.SUBMITTED);
        });
    }

    private static QueryDefinition openQuery(GigFilter filter, boolean count) {
        StringBuilder hql = new StringBuilder(count
                ? "select count(g.gigId) from Gig g where g.status = :status"
                : SUMMARY_SELECT + "from Gig g where g.status = :status");
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("status", GigStatus.OPEN);
        if (filter.skillId() != null) {
            hql.append(" and exists (select selected.skillId from Gig matched "
                    + "join matched.skills selected where matched.gigId = g.gigId "
                    + "and selected.skillId = :skillId)");
            parameters.put("skillId", filter.skillId());
        }
        if (filter.minBudget() != null) {
            hql.append(" and g.budgetTokens >= :minBudget");
            parameters.put("minBudget", filter.minBudget());
        }
        if (filter.maxBudget() != null) {
            hql.append(" and g.budgetTokens <= :maxBudget");
            parameters.put("maxBudget", filter.maxBudget());
        }
        if (filter.deadlineBefore() != null) {
            hql.append(" and g.deadline <= :deadlineBefore");
            parameters.put("deadlineBefore", filter.deadlineBefore());
        }
        if (filter.search() != null && !filter.search().isBlank()) {
            hql.append(" and (lower(g.title) like :search escape '\\'"
                    + " or lower(g.description) like :search escape '\\')");
            String escaped = filter.search().trim().toLowerCase(java.util.Locale.ROOT)
                    .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            parameters.put("search", "%" + escaped + "%");
        }
        if (!count) {
            String sort = filter.sort() == null ? "deadline" : filter.sort();
            hql.append(switch (sort) {
                case "newest" -> " order by g.createdAt desc, g.gigId desc";
                case "budget_desc" -> " order by g.budgetTokens desc, g.gigId asc";
                case "budget_asc" -> " order by g.budgetTokens asc, g.gigId asc";
                default -> " order by g.deadline asc, g.gigId asc";
            });
        }
        return new QueryDefinition(hql.toString(), parameters);
    }

    private static void apply(Query<?> query, Map<String, Object> parameters) {
        parameters.forEach(query::setParameter);
    }

    private static List<GigSummary> summarize(Session session, List<Object[]> rows) {
        if (rows.isEmpty()) return List.of();
        List<Integer> ids = rows.stream().map(row -> (Integer) row[0]).toList();
        Map<Integer, List<SkillSummary>> skillsByGig = new HashMap<>();
        session.createQuery("select g.gigId, s.skillId, s.skillName from Gig g "
                        + "join g.skills s where g.gigId in :gigIds "
                        + "order by g.gigId, s.skillName", Object[].class)
                .setParameter("gigIds", ids)
                .list()
                .forEach(row -> skillsByGig.computeIfAbsent((Integer) row[0],
                        ignored -> new ArrayList<>())
                        .add(new SkillSummary((Integer) row[1], (String) row[2])));
        List<GigSummary> summaries = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            Integer id = (Integer) row[0];
            summaries.add(new GigSummary(id, (Integer) row[1], (Integer) row[2],
                    (String) row[3], (String) row[4], (java.math.BigDecimal) row[5],
                    (java.time.LocalDateTime) row[6], (GigStatus) row[7], (String) row[8],
                    (java.time.LocalDateTime) row[9],
                    skillsByGig.getOrDefault(id, List.of())));
        }
        return List.copyOf(summaries);
    }

    private static Gig lockedGig(Session session, int gigId) {
        return session.createQuery("from Gig g where g.gigId = :gigId", Gig.class)
                .setParameter("gigId", gigId)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .uniqueResult();
    }

    private static void requireOpenGigOwner(Gig gig, int clientId) {
        if (gig == null) throw new NoSuchElementException("Gig not found");
        if (gig.getClientId() != clientId) throw new SecurityException("Only the gig owner can change this gig");
        if (gig.getStatus() != GigStatus.OPEN) throw new IllegalStateException("Gig is not open");
    }

    private static Set<Skill> resolveSkills(Session session, List<Integer> skillIds) {
        if (skillIds == null || skillIds.isEmpty()) return new HashSet<>();
        Set<Integer> uniqueIds = new HashSet<>(skillIds);
        List<Skill> skills = session.createQuery("from Skill s where s.skillId in :ids", Skill.class)
                .setParameter("ids", uniqueIds)
                .list();
        if (skills.size() != uniqueIds.size()) {
            throw new IllegalArgumentException("One or more skills do not exist");
        }
        return new HashSet<>(skills);
    }

    private static void inTransaction(Consumer<Session> action) {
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

    private record QueryDefinition(String hql, Map<String, Object> parameters) {}
}
