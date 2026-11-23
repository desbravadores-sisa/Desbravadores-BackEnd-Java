package school.sptech.APIDesbravadores.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import school.sptech.APIDesbravadores.dto.UsuarioDetalhesDto;
import school.sptech.APIDesbravadores.service.UnidadeDashboardService;
import school.sptech.APIDesbravadores.service.UnidadeService;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.reset;

@SpringJUnitConfig(UnidadeExclusaoSegurancaTest.Configuracao.class)
class UnidadeExclusaoSegurancaTest {
    @Configuration
    @EnableMethodSecurity
    static class Configuracao {
        @Bean UnidadeService unidadeService() { return mock(UnidadeService.class); }
        @Bean UnidadeDashboardService dashboardService() { return mock(UnidadeDashboardService.class); }
        @Bean UnidadeController unidadeController(UnidadeService service, UnidadeDashboardService dashboard) {
            return new UnidadeController(service, dashboard);
        }
    }

    @Autowired UnidadeController controller;
    @Autowired UnidadeService service;

    @BeforeEach
    void limparMock() {
        reset(service);
    }

    @Test
    @WithMockUser(roles = "CONSELHEIRO")
    void conselheiroNaoPodeExcluir() {
        assertThrows(AccessDeniedException.class, () -> controller.deletarUnidade(1, null));
        verifyNoInteractions(service);
    }

    @Test
    @WithMockUser(roles = "DIRETORIA")
    void diretoriaPodeExcluirNoProprioClube() {
        UsuarioDetalhesDto usuario = mock(UsuarioDetalhesDto.class);
        when(usuario.getIdClube()).thenReturn(10);
        controller.deletarUnidade(1, usuario);
        verify(service).deletarUnidade(1, 10);
    }
}
