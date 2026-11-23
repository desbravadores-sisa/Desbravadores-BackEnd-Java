package school.sptech.APIDesbravadores.repository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import school.sptech.APIDesbravadores.service.ArmazenamentoArquivoService;
import school.sptech.APIDesbravadores.service.UnidadeService;
import school.sptech.APIDesbravadores.exception.UnidadeNãoEncontradaException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class ExclusaoUnidadeRepositoryTest {
    private static final String ARQUIVO = "00000000-0000-0000-0000-000000000001.png";
    private static final String COMPARTILHADO = "00000000-0000-0000-0000-000000000002.png";
    private static final String FOTO = "00000000-0000-0000-0000-000000000003.png";

    @TempDir
    Path pasta;

    private JdbcTemplate jdbc;
    private TransactionTemplate transacao;
    private UnidadeService service;

    @BeforeEach
    void preparar() throws Exception {
        var fonte = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(fonte);
        transacao = new TransactionTemplate(new DataSourceTransactionManager(fonte));
        service = new UnidadeService(mock(UnidadeRepository.class), mock(ClubeRepository.class),
                mock(ResumoUnidadeViewRepository.class), new ExclusaoUnidadeRepository(jdbc),
                new ArmazenamentoArquivoService(pasta.toString()));

        jdbc.execute("CREATE TABLE Unidade (id_unidade INT PRIMARY KEY, id_clube INT NOT NULL)");
        jdbc.execute("CREATE TABLE Usuario (id_usuario INT PRIMARY KEY, id_unidade INT REFERENCES Unidade(id_unidade), foto_url VARCHAR(500))");
        jdbc.execute("CREATE TABLE Convite (id_convite INT PRIMARY KEY, id_unidade INT REFERENCES Unidade(id_unidade))");
        jdbc.execute("CREATE TABLE Desbravador (id_desbravador INT PRIMARY KEY, id_unidade INT REFERENCES Unidade(id_unidade))");
        jdbc.execute("CREATE TABLE Desbravador_Caderno (id_desbravador_caderno INT PRIMARY KEY, id_desbravador INT REFERENCES Desbravador(id_desbravador))");
        jdbc.execute("CREATE TABLE Execucao_Caderno (id_execucao_caderno INT PRIMARY KEY, id_unidade INT REFERENCES Unidade(id_unidade))");
        jdbc.execute("CREATE TABLE Checklist_Caderno (id_checklist INT PRIMARY KEY, id_execucao_caderno INT REFERENCES Execucao_Caderno(id_execucao_caderno), id_desbravador INT REFERENCES Desbravador(id_desbravador))");
        jdbc.execute("CREATE TABLE Unidade_Tarefa (id_unidade_tarefa INT PRIMARY KEY, id_unidade INT REFERENCES Unidade(id_unidade))");
        jdbc.execute("CREATE TABLE Evidencia (id_evidencia INT PRIMARY KEY, id_unidade_tarefa INT REFERENCES Unidade_Tarefa(id_unidade_tarefa), url_s3 VARCHAR(500))");
        jdbc.execute("CREATE TABLE Penalidade (id_penalidade INT PRIMARY KEY, id_unidade INT REFERENCES Unidade(id_unidade))");
        jdbc.execute("CREATE TABLE Notificacao (id_notificacao INT PRIMARY KEY, tipo_referencia VARCHAR(45), id_referencia INT)");

        jdbc.update("INSERT INTO Unidade VALUES (1, 10), (2, 10), (3, 20)");
        jdbc.update("INSERT INTO Usuario VALUES (1, 1, NULL), (2, 2, ?)", "/arquivos/" + FOTO);
        jdbc.update("INSERT INTO Convite VALUES (1, 1), (2, 2)");
        jdbc.update("INSERT INTO Desbravador VALUES (11, 1), (22, 2)");
        jdbc.update("INSERT INTO Desbravador_Caderno VALUES (1, 11), (2, 22)");
        jdbc.update("INSERT INTO Execucao_Caderno VALUES (101, 1), (202, 2)");
        jdbc.update("INSERT INTO Checklist_Caderno VALUES (1, 101, 11), (2, 101, 22), (3, 202, 11), (4, 202, 22)");
        jdbc.update("INSERT INTO Unidade_Tarefa VALUES (101, 1), (202, 2)");
        jdbc.update("INSERT INTO Evidencia VALUES (11, 101, ?), (12, 101, 'https://exemplo.com/foto'), (13, 101, ?), (14, 101, ?), (21, 202, ?)",
                "/arquivos/" + ARQUIVO, "/arquivos/" + COMPARTILHADO, "/arquivos/" + FOTO, "/arquivos/" + COMPARTILHADO);
        jdbc.update("INSERT INTO Penalidade VALUES (31, 1), (32, 2)");
        jdbc.update("INSERT INTO Notificacao VALUES (1, 'EVIDENCIA_ENVIADA', 11), (2, 'EVIDENCIA_CORRECAO', 12), (3, 'PENALIDADE', 31), (4, 'EVIDENCIA_APROVADA', 21), (5, 'NOVA_TAREFA', 11), (6, 'PENALIDADE', 32)");
        Files.writeString(pasta.resolve(ARQUIVO), "arquivo");
        Files.writeString(pasta.resolve(COMPARTILHADO), "compartilhado");
        Files.writeString(pasta.resolve(FOTO), "foto");
    }

    @Test
    void excluiDependenciasSemAfetarOutrasUnidadesEArquivosCompartilhados() {
        transacao.executeWithoutResult(status -> service.deletarUnidade(1, 10));

        assertEquals(2, contar("Unidade"));
        assertEquals(2, contar("Usuario"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM Usuario WHERE id_usuario = 1 AND id_unidade IS NOT NULL", Integer.class));
        assertEquals(1, contar("Convite"));
        assertEquals(1, contar("Desbravador"));
        assertEquals(1, contar("Desbravador_Caderno"));
        assertEquals(1, contar("Execucao_Caderno"));
        assertEquals(1, contar("Checklist_Caderno"));
        assertEquals(1, contar("Unidade_Tarefa"));
        assertEquals(1, contar("Evidencia"));
        assertEquals(1, contar("Penalidade"));
        assertEquals(3, contar("Notificacao"));
        assertFalse(Files.exists(pasta.resolve(ARQUIVO)));
        assertTrue(Files.exists(pasta.resolve(COMPARTILHADO)));
        assertTrue(Files.exists(pasta.resolve(FOTO)));
    }

    @Test
    void rollbackRestauraBancoEArquivo() {
        assertThrows(IllegalStateException.class, () -> transacao.executeWithoutResult(status -> {
            service.deletarUnidade(1, 10);
            throw new IllegalStateException("falha simulada");
        }));

        assertEquals(3, contar("Unidade"));
        assertEquals(5, contar("Evidencia"));
        assertEquals(6, contar("Notificacao"));
        assertEquals(1, jdbc.queryForObject("SELECT id_unidade FROM Usuario WHERE id_usuario = 1", Integer.class));
        assertTrue(Files.exists(pasta.resolve(ARQUIVO)));
    }

    @Test
    void naoExcluiUnidadeDeOutroClubeOuInexistente() {
        assertThrows(UnidadeNãoEncontradaException.class,
                () -> transacao.executeWithoutResult(status -> service.deletarUnidade(3, 10)));
        assertThrows(UnidadeNãoEncontradaException.class,
                () -> transacao.executeWithoutResult(status -> service.deletarUnidade(99, 10)));
        assertEquals(3, contar("Unidade"));
        assertEquals(5, contar("Evidencia"));
        assertTrue(Files.exists(pasta.resolve(ARQUIVO)));
    }

    @Test
    void erroAoPrepararArquivoReverteExclusao() {
        jdbc.update("UPDATE Evidencia SET url_s3 = '/arquivos/../invalido' WHERE id_evidencia = 12");
        assertThrows(IllegalStateException.class,
                () -> transacao.executeWithoutResult(status -> service.deletarUnidade(1, 10)));
        assertEquals(3, contar("Unidade"));
        assertEquals(5, contar("Evidencia"));
        assertTrue(Files.exists(pasta.resolve(ARQUIVO)));
    }

    private int contar(String tabela) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Integer.class);
    }
}
