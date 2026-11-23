package school.sptech.APIDesbravadores.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import school.sptech.APIDesbravadores.dto.UnidadeAtualizacaoDto;
import school.sptech.APIDesbravadores.dto.UnidadeCriacaoDto;
import school.sptech.APIDesbravadores.exception.RequisicaoInvalidaException;
import school.sptech.APIDesbravadores.exception.UnidadeNãoEncontradaException;
import school.sptech.APIDesbravadores.repository.ClubeRepository;
import school.sptech.APIDesbravadores.repository.ExclusaoUnidadeRepository;
import school.sptech.APIDesbravadores.repository.ResumoUnidadeViewRepository;
import school.sptech.APIDesbravadores.repository.UnidadeRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UnidadeServiceTest {

    @Mock
    private UnidadeRepository unidadeRepository;

    @Mock
    private ClubeRepository clubeRepository;

    @Mock
    private ExclusaoUnidadeRepository exclusaoUnidadeRepository;

    @Mock
    private ArmazenamentoArquivoService armazenamento;

    @Mock
    private ResumoUnidadeViewRepository resumoUnidadeViewRepository;

    @InjectMocks
    private UnidadeService unidadeService;

    @Test
    void excluirUnidadeRemoveDependenciasEArquivosDaUnidadeDoClube() {
        List<String> arquivos = List.of("/arquivos/arquivo.png");
        when(exclusaoUnidadeRepository.bloquearUnidadeDoClube(2, 10)).thenReturn(true);
        when(exclusaoUnidadeRepository.arquivosExclusivos(2)).thenReturn(arquivos);

        unidadeService.deletarUnidade(2, 10);

        var ordem = inOrder(exclusaoUnidadeRepository, armazenamento);
        ordem.verify(exclusaoUnidadeRepository).bloquearUnidadeDoClube(2, 10);
        ordem.verify(exclusaoUnidadeRepository).arquivosExclusivos(2);
        ordem.verify(exclusaoUnidadeRepository).excluirDependencias(2);
        ordem.verify(armazenamento).removerAoExcluirUnidade(arquivos);
    }

    @Test
    void excluirUnidadeDeOutroClubeNaoRemoveDados() {
        when(exclusaoUnidadeRepository.bloquearUnidadeDoClube(2, 10)).thenReturn(false);

        assertThrows(UnidadeNãoEncontradaException.class, () -> unidadeService.deletarUnidade(2, 10));

        verifyNoInteractions(armazenamento);
        org.mockito.Mockito.verify(exclusaoUnidadeRepository, org.mockito.Mockito.never()).excluirDependencias(2);
    }

    @Test
    void cadastrarUnidadeDeveRejeitarIdadeMaximaIgualOuMaiorQueMinimaAntesDeConsultarRepositorio() {
        UnidadeCriacaoDto request = new UnidadeCriacaoDto();
        request.setIdadeMinima(10);
        request.setIdadeMaxima(10);

        RequisicaoInvalidaException excecao = assertThrows(
                RequisicaoInvalidaException.class,
                () -> unidadeService.cadastrarUnidade(request, 1)
        );

        assertEquals("A idade máxima deve ser menor que a idade mínima necessária.", excecao.getMessage());
        verifyNoInteractions(clubeRepository, unidadeRepository);
    }

    @Test
    void atualizarUnidadeDeveRejeitarIdadeMaximaIgualOuMaiorQueMinimaAntesDeConsultarRepositorio() {
        UnidadeAtualizacaoDto request = new UnidadeAtualizacaoDto();
        request.setIdUnidade(1);
        request.setIdadeMinima(10);
        request.setIdadeMaxima(11);

        RequisicaoInvalidaException excecao = assertThrows(
                RequisicaoInvalidaException.class,
                () -> unidadeService.atualizarUnidade(request, 1)
        );

        assertEquals("A idade máxima deve ser menor que a idade mínima necessária.", excecao.getMessage());
        verifyNoInteractions(clubeRepository, unidadeRepository);
    }
}