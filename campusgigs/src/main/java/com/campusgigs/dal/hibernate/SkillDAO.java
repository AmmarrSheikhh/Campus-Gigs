
package com.campusgigs.dal.hibernate;

import com.campusgigs.model.Skill;
import com.campusgigs.util.HibernateUtil;

import org.hibernate.Session;
import org.hibernate.Transaction;

import java.util.List;

public class SkillDAO {

    public Skill findOrCreateSkill(String name) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Skill name is required"
            );
        }

        String clean = name.trim();
        Transaction tx = null;

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {

            tx = s.beginTransaction();

            Skill skill = s.createQuery(
                            "from Skill s where lower(s.skillName)=:n",
                            Skill.class
                    )
                    .setParameter("n", clean.toLowerCase())
                    .uniqueResult();

            if (skill == null) {
                skill = new Skill(clean);
                s.persist(skill);
            }

            tx.commit();
            return skill;

        } catch (RuntimeException e) {

            if (tx != null && tx.isActive()) {
                tx.rollback();
            }

            throw e;
        }
    }

    public List<Skill> findAllSkills() {

        try (Session s = HibernateUtil.getSessionFactory().openSession()) {

            return s.createQuery(
                    "from Skill s order by s.skillName",
                    Skill.class
            ).list();
        }
    }
}
