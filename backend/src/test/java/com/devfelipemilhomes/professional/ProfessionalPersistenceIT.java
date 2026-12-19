package com.devfelipemilhomes.professional;

import com.devfelipemilhomes.support.OrderReferences;
import com.devfelipemilhomes.support.PostgresITSupport;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import static org.assertj.core.api.Assertions.*;

class ProfessionalPersistenceIT extends PostgresITSupport {
    @Test
    void databaseRejectsDuplicateCpf() {
        String insert = """
                INSERT INTO professional(name,cpf,phone,email) VALUES ('Oficina Alfa','00000000191','11900000000','teste@example.invalid')
                """;
        db.update(insert);

        assertThatThrownBy(() -> db.update(insert)).isInstanceOf(DuplicateKeyException.class);
    }

    @Test
    void orderReferencePreventsDeletion() {
        long id = OrderReferences.create(db).professional();

        assertThatThrownBy(() -> db.update("DELETE FROM professional WHERE id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(db.queryForObject("SELECT count(*) FROM professional WHERE id = ?", Integer.class, id)).isOne();
    }
}
