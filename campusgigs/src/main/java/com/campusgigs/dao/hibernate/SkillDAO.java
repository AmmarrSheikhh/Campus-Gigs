package com.campusgigs.dao.hibernate;

import com.campusgigs.dao.SkillRepository;
import com.campusgigs.model.Skill;
import com.campusgigs.util.HibernateUtil;
import org.hibernate.Session;
import org.hibernate.Transaction;
import java.util.List;
import java.util.Locale;

public class SkillDAO implements SkillRepository {
    @Override public Skill findOrCreate(String name) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Skill name is required");
        String clean = name.trim();
        Transaction transaction = null;
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            transaction = session.beginTransaction();
            Skill skill = session.createQuery("from Skill s where lower(s.skillName) = :name", Skill.class)
                    .setParameter("name", clean.toLowerCase(Locale.ROOT))
                    .uniqueResult();
            if (skill == null) {
                skill = new Skill(clean);
                session.persist(skill);
            }
            transaction.commit();
            return skill;
        } catch (RuntimeException ex) {
            if (transaction != null && transaction.isActive()) transaction.rollback();
            throw ex;
        }
    }

    @Override public List<Skill> findAll() {
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            return session.createQuery("from Skill s order by s.skillName", Skill.class).list();
        }
    }
}
