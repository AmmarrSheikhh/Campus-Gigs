package com.campusgigs.dao.jdbc;

import com.campusgigs.dao.LedgerReadRepository;
import com.campusgigs.model.LedgerEntry;
import com.campusgigs.util.HibernateUtil;
import org.hibernate.Session;
import java.util.List;

public class LedgerDAO implements LedgerReadRepository {
    @Override
    public List<LedgerEntry> findByUser(int userId) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery(
                    "from LedgerEntry l where l.userId = :userId order by l.createdAt asc, l.id asc",
                    LedgerEntry.class)
                    .setParameter("userId", userId)
                    .list();
        }
    }

    @Override
    public List<LedgerEntry> findAllChronological() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery(
                    "from LedgerEntry l order by l.createdAt asc, l.id asc",
                    LedgerEntry.class)
                    .list();
        }
    }
}
