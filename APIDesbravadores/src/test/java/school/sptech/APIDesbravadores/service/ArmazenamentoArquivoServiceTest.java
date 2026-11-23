package school.sptech.APIDesbravadores.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import school.sptech.APIDesbravadores.exception.EntidadeNaoEncontradaException;
import school.sptech.APIDesbravadores.exception.RequisicaoInvalidaException;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ArmazenamentoArquivoServiceTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    @TempDir
    Path pasta;

    @Test
    void salvaComNomeAleatorioEDevolveAUrl() throws Exception {
        ArmazenamentoArquivoService service = new ArmazenamentoArquivoService(pasta.toString());
        String url = service.salvar(new MockMultipartFile("arquivo", "../../x.png", "image/png", PNG), true);
        assertTrue(url.matches("/arquivos/[a-f0-9-]{36}\\.png"), url);
        String nome = url.substring("/arquivos/".length());
        assertEquals(PNG.length, service.carregar(nome).contentLength());
    }

    @Test
    void recusaTipoNaoPermitidoEConteudoDisfarcado() {
        ArmazenamentoArquivoService service = new ArmazenamentoArquivoService(pasta.toString());
        assertThrows(RequisicaoInvalidaException.class, () -> service.salvar(
                new MockMultipartFile("arquivo", "a.html", "text/html", "<script>".getBytes()), false));
        assertThrows(RequisicaoInvalidaException.class, () -> service.salvar(
                new MockMultipartFile("arquivo", "a.png", "image/png", "<html>alert(1)".getBytes()), false));
        assertThrows(RequisicaoInvalidaException.class, () -> service.salvar(
                new MockMultipartFile("arquivo", "a.pdf", "application/pdf", "%PDF-1.4".getBytes()), true));
    }

    @Test
    void naoServeCaminhoForaDaPasta() {
        ArmazenamentoArquivoService service = new ArmazenamentoArquivoService(pasta.toString());
        assertThrows(EntidadeNaoEncontradaException.class, () -> service.carregar("../application.properties"));
        assertThrows(EntidadeNaoEncontradaException.class, () -> service.carregar("00000000-0000-0000-0000-000000000000.png"));
    }

    @Test
    void exclusaoDeUnidadeRestauraArquivoNoRollback() throws Exception {
        ArmazenamentoArquivoService service = new ArmazenamentoArquivoService(pasta.toString());
        String nome = "00000000-0000-0000-0000-000000000001.png";
        Path arquivo = Files.write(pasta.resolve(nome), PNG);
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.removerAoExcluirUnidade(List.of("/arquivos/" + nome, "https://exemplo.com/foto.png", "checkin:caderno"));
            assertFalse(Files.exists(arquivo));
            TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            assertTrue(Files.exists(arquivo));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void exclusaoDeUnidadeRemoveArquivoAposCommit() throws Exception {
        ArmazenamentoArquivoService service = new ArmazenamentoArquivoService(pasta.toString());
        String nome = "00000000-0000-0000-0000-000000000002.png";
        Path arquivo = Files.write(pasta.resolve(nome), PNG);
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.removerAoExcluirUnidade(List.of("/arquivos/" + nome));
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            assertFalse(Files.exists(arquivo));
            try (var arquivos = Files.list(pasta)) {
                assertEquals(0, arquivos.count());
            }
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
