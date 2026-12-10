package com.ncpl.sales.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.Principal;
import java.util.Date;
import java.util.Map;

import javax.persistence.EntityManager;

import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import com.ncpl.sales.model.FormDraft;
import com.ncpl.sales.repository.FormDraftRepo;

class DraftControllerTest {

    @Test void saveUpdateOwnershipAndSingleSubmit() {
        Configuration cfg = new Configuration().addAnnotatedClass(FormDraft.class)
                .setProperty("hibernate.connection.url", "jdbc:h2:mem:so_draft")
                .setProperty("hibernate.hbm2ddl.auto", "create-drop");
        try (SessionFactory factory = cfg.buildSessionFactory()) {
            EntityManager em = factory.createEntityManager();
            DraftController api = new DraftController();
            api.repo = new JpaRepositoryFactory(em).getRepository(FormDraftRepo.class);
            Principal ravi = () -> "ravi";
            Principal kumar = () -> "kumar";
            em.getTransaction().begin();

            FormDraft in = new FormDraft();
            in.setPayload("{}");
            Map<?, ?> saved = (Map<?, ?>) api.save("so", in, ravi).getBody();
            Long id = (Long) saved.get("id");

            // the table says it is not created; the code still sees a new draft
            assertThat(em.createNativeQuery("select refId from tbl_draft").getSingleResult()).isEqualTo("SO not created yet");
            assertThat(((FormDraft) api.get("so", id, ravi).getBody()).getRefId()).isNull();

            in.setId(id);
            in.setVersion((Long) saved.get("version"));
            in.setPayload("{\"a\":1}");
            assertThat(api.save("so", in, ravi).getStatusCodeValue()).isEqualTo(200);
            assertThat(api.list("so", ravi, false)).hasSize(1);
            // the old version is now stale
            assertThat(api.save("so", in, ravi).getStatusCodeValue()).isEqualTo(409);

            // another user sees nothing and cannot touch it
            assertThat(api.list("so", kumar, false)).isEmpty();
            assertThat(api.get("so", id, kumar).getStatusCodeValue()).isEqualTo(404);
            assertThat(api.save("so", in, kumar).getStatusCodeValue()).isEqualTo(404);
            assertThat(api.delete("so", id, kumar).getStatusCodeValue()).isEqualTo(404);

            // a draft belongs to its module: the PO path (a different permission) cannot reach an SO draft
            assertThat(api.list("po", ravi, false)).isEmpty();
            assertThat(api.get("po", id, ravi).getStatusCodeValue()).isEqualTo(404);
            assertThat(api.delete("po", id, ravi).getStatusCodeValue()).isEqualTo(404);
            org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> api.list("PO", ravi, false));
            assertThat(api.repo.claimForSubmit(id, "ravi", "PO")).isFalse();

            // only one submit wins, until the claim is released or goes stale
            Date now = new Date();
            Date stale = new Date(now.getTime() - 600_000);
            assertThat(api.repo.claim(id, "kumar", "SO", now, stale)).isZero();
            assertThat(api.repo.claim(id, "ravi", "SO", now, stale)).isEqualTo(1);
            assertThat(api.repo.claim(id, "ravi", "SO", now, stale)).isZero();
            api.repo.release(id);
            assertThat(api.repo.claim(id, "ravi", "SO", now, stale)).isEqualTo(1);

            // delete keeps the copy: hidden, not openable, not savable, not submittable
            api.repo.release(id);
            assertThat(api.delete("so", id, ravi).getStatusCodeValue()).isEqualTo(200);
            em.clear();
            assertThat(api.list("so", ravi, false)).isEmpty();
            assertThat(api.list("so", ravi, true)).hasSize(1);
            assertThat(api.list("so", kumar, true)).isEmpty();
            assertThat(api.get("so", id, ravi).getStatusCodeValue()).isEqualTo(404);
            assertThat(api.save("so", in, ravi).getStatusCodeValue()).isEqualTo(404);
            assertThat(api.repo.claim(id, "ravi", "SO", now, stale)).isZero();
            assertThat(api.restore("so", id, kumar).getStatusCodeValue()).isEqualTo(404);

            assertThat(api.restore("so", id, ravi).getStatusCodeValue()).isEqualTo(200);
            assertThat(api.list("so", ravi, false)).hasSize(1);
            assertThat(((FormDraft) api.get("so", id, ravi).getBody()).getPayload()).isEqualTo("{\"a\":1}");
            em.getTransaction().rollback();
        }
    }
}
