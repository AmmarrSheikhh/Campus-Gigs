package com.campusgigs.dao.hibernate;

import com.campusgigs.dao.DisputeRepository;
import com.campusgigs.model.Dispute;
import com.campusgigs.util.HibernateUtil;
import org.hibernate.Session;
import java.util.List;

public class DisputeDAO implements DisputeRepository {
    @Override
    public Dispute findById(int id) {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.get(Dispute.class, id);
        }
    }

    @Override
    public List<Dispute> findOpen() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery(
                    "from Dispute d where d.status = 'OPEN' order by d.createdAt asc",
                    Dispute.class)
                    .list();
        }
    }
}
