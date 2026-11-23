package school.sptech.APIDesbravadores.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ExclusaoUnidadeRepository {
    private final JdbcTemplate jdbc;

    public ExclusaoUnidadeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean bloquearUnidadeDoClube(Integer unidade, Integer clube) {
        return !jdbc.queryForList(
                "SELECT id_unidade FROM Unidade WHERE id_unidade = ? AND id_clube = ? FOR UPDATE",
                Integer.class, unidade, clube).isEmpty();
    }

    public List<String> arquivosExclusivos(Integer unidade) {
        return jdbc.queryForList("""
                SELECT DISTINCT e.url_s3 FROM Evidencia e
                JOIN Unidade_Tarefa ut ON ut.id_unidade_tarefa = e.id_unidade_tarefa
                WHERE ut.id_unidade = ?
                  AND NOT EXISTS (
                    SELECT 1 FROM Evidencia outra
                    JOIN Unidade_Tarefa outra_ut ON outra_ut.id_unidade_tarefa = outra.id_unidade_tarefa
                    WHERE outra.url_s3 = e.url_s3 AND outra_ut.id_unidade <> ?
                  )
                  AND NOT EXISTS (SELECT 1 FROM Usuario u WHERE u.foto_url = e.url_s3)
                """, String.class, unidade, unidade);
    }

    public void excluirDependencias(Integer unidade) {
        jdbc.update("""
                DELETE FROM Notificacao WHERE tipo_referencia IN ('EVIDENCIA_ENVIADA', 'EVIDENCIA_APROVADA', 'EVIDENCIA_CORRECAO')
                AND id_referencia IN (SELECT e.id_evidencia FROM Evidencia e
                  JOIN Unidade_Tarefa ut ON ut.id_unidade_tarefa = e.id_unidade_tarefa WHERE ut.id_unidade = ?)
                """, unidade);
        jdbc.update("""
                DELETE FROM Notificacao WHERE tipo_referencia = 'PENALIDADE'
                AND id_referencia IN (SELECT id_penalidade FROM Penalidade WHERE id_unidade = ?)
                """, unidade);
        jdbc.update("""
                DELETE FROM Checklist_Caderno
                WHERE id_execucao_caderno IN (SELECT id_execucao_caderno FROM Execucao_Caderno WHERE id_unidade = ?)
                   OR id_desbravador IN (SELECT id_desbravador FROM Desbravador WHERE id_unidade = ?)
                """, unidade, unidade);
        jdbc.update("""
                DELETE FROM Desbravador_Caderno
                WHERE id_desbravador IN (SELECT id_desbravador FROM Desbravador WHERE id_unidade = ?)
                """, unidade);
        jdbc.update("""
                DELETE FROM Evidencia WHERE id_unidade_tarefa IN
                  (SELECT id_unidade_tarefa FROM Unidade_Tarefa WHERE id_unidade = ?)
                """, unidade);
        jdbc.update("DELETE FROM Execucao_Caderno WHERE id_unidade = ?", unidade);
        jdbc.update("DELETE FROM Unidade_Tarefa WHERE id_unidade = ?", unidade);
        jdbc.update("DELETE FROM Desbravador WHERE id_unidade = ?", unidade);
        jdbc.update("DELETE FROM Convite WHERE id_unidade = ?", unidade);
        jdbc.update("DELETE FROM Penalidade WHERE id_unidade = ?", unidade);
        jdbc.update("UPDATE Usuario SET id_unidade = NULL WHERE id_unidade = ?", unidade);
        jdbc.update("DELETE FROM Unidade WHERE id_unidade = ?", unidade);
    }
}
