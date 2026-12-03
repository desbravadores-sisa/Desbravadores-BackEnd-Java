package school.sptech.APIDesbravadores.service;

import org.junit.jupiter.api.Test;
import school.sptech.APIDesbravadores.domain.Evidencia;
import school.sptech.APIDesbravadores.domain.StatusKanban;
import school.sptech.APIDesbravadores.domain.Tarefa;
import school.sptech.APIDesbravadores.domain.TarefaUnidade;
import school.sptech.APIDesbravadores.dto.EvidenciaAtualizacaoDto;
import school.sptech.APIDesbravadores.dto.EvidenciaCriacaoDto;
import school.sptech.APIDesbravadores.exception.RequisicaoInvalidaException;
import school.sptech.APIDesbravadores.repository.EvidenciaRepository;
import school.sptech.APIDesbravadores.repository.TarefaUnidadeRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Tarefa de caderno não aceita evidência; o check-in é o único caminho e a decisão por status segue permitida. */
class EvidenciaCadernoTest {

    private final EvidenciaRepository evidenciaRepository = mock(EvidenciaRepository.class);
    private final TarefaUnidadeRepository tarefaUnidadeRepository = mock(TarefaUnidadeRepository.class);
    private final EvidenciaService service = new EvidenciaService(evidenciaRepository, tarefaUnidadeRepository,
            mock(NotificacaoService.class));

    private TarefaUnidade tarefaDeCaderno() {
        Tarefa tarefa = new Tarefa();
        tarefa.setId(40);
        tarefa.setTitulo("Nós e amarras");
        tarefa.setTipoTarefa("CADERNO");
        TarefaUnidade tu = new TarefaUnidade();
        tu.setId(400);
        tu.setTarefa(tarefa);
        tu.setStatusKanban(StatusKanban.EM_REVISAO);
        return tu;
    }

    @Test
    void createRejeitaEvidenciaDeTarefaDeCaderno() {
        TarefaUnidade tu = tarefaDeCaderno();
        when(tarefaUnidadeRepository.findById(400)).thenReturn(Optional.of(tu));
        EvidenciaCriacaoDto dto = new EvidenciaCriacaoDto();
        dto.setIdTarefaUnidade(400);
        dto.setUrlS3("https://s3.amazonaws.com/foto.png");

        assertThrows(RequisicaoInvalidaException.class, () -> service.create(dto));
    }

    @Test
    void updateRejeitaArquivoEmEvidenciaDeCaderno() {
        TarefaUnidade tu = tarefaDeCaderno();
        Evidencia evidencia = new Evidencia();
        evidencia.setId(1);
        evidencia.setUnidadeTarefa(tu);
        when(evidenciaRepository.findById(1)).thenReturn(Optional.of(evidencia));
        EvidenciaAtualizacaoDto dto = new EvidenciaAtualizacaoDto();
        dto.setUrlS3("https://s3.amazonaws.com/foto.png");

        assertThrows(RequisicaoInvalidaException.class, () -> service.update(1, dto));
    }

    @Test
    void updateAceitaDecisaoDeStatusSemArquivo() {
        TarefaUnidade tu = tarefaDeCaderno();
        Evidencia evidencia = new Evidencia();
        evidencia.setId(1);
        evidencia.setUnidadeTarefa(tu);
        when(evidenciaRepository.findById(1)).thenReturn(Optional.of(evidencia));
        when(evidenciaRepository.save(any(Evidencia.class))).thenReturn(evidencia);
        EvidenciaAtualizacaoDto dto = new EvidenciaAtualizacaoDto();
        dto.setStatus("RECONHECIDO");

        service.update(1, dto);
    }
}
