package school.sptech.APIDesbravadores.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import school.sptech.APIDesbravadores.domain.Perfil;
import school.sptech.APIDesbravadores.domain.Usuario;
import school.sptech.APIDesbravadores.dto.UsuarioCriacaoDto;
import school.sptech.APIDesbravadores.dto.UsuarioDetalhesDto;
import school.sptech.APIDesbravadores.dto.UsuarioLoginDto;
import school.sptech.APIDesbravadores.dto.UsuarioResponseDto;
import school.sptech.APIDesbravadores.dto.UsuarioTokenDto;
import school.sptech.APIDesbravadores.exception.SenhaAtualIncorretaException;
import school.sptech.APIDesbravadores.service.UsuarioService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UsuarioController.class)
@AutoConfigureMockMvc(addFilters = false)
class UsuarioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @MockitoBean
    private UsuarioService usuarioService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void criarUsuarioDeveCadastrarUsuario() throws Exception {
        UsuarioCriacaoDto request = new UsuarioCriacaoDto();
        request.setNome("Maria");
        request.setEmail("maria@email.com");
        request.setSenha("senha123");
        request.setTipoConta("DIRETOR");
        request.setIdClube(1);

        Usuario usuario = new Usuario();
        usuario.setId(1);
        usuario.setNome("Maria");
        usuario.setEmail("maria@email.com");
        Perfil perfil = new Perfil();
        perfil.setNome("DIRETOR");
        usuario.setPerfil(perfil);
        usuario.setSenha("$2a$10$hashBCryptQueNaoPodeVazar");

        when(usuarioService.cadastrarUsuario(any(UsuarioCriacaoDto.class))).thenReturn(usuario);

        mockMvc.perform(post("/usuarios/cadastro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("Maria"))
                .andExpect(jsonPath("$.email").value("maria@email.com"))
                .andExpect(jsonPath("$.senha").doesNotExist());
    }

    @Test
    void criarUsuarioSemTokenNemDadosDeCadastroDiretoDeveRetornar400() throws Exception {
        UsuarioCriacaoDto request = new UsuarioCriacaoDto();
        request.setNome("Maria");
        request.setEmail("maria@email.com");
        request.setSenha("senha123");

        mockMvc.perform(post("/usuarios/cadastro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Dados de entrada inválidos"));

        verifyNoInteractions(usuarioService);
    }

    @Test
    void loginDeveAutenticarUsuarioECriarCookie() throws Exception {
        UsuarioLoginDto request = new UsuarioLoginDto();
        request.setEmail("maria@email.com");
        request.setSenha("senha123");

        when(usuarioService.autenticar(any(UsuarioLoginDto.class)))
                .thenReturn(new UsuarioTokenDto(1, "Maria", "maria@email.com", "DIRETOR", "jwt-token"));

        mockMvc.perform(post("/usuarios/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(cookie().value("authToken", "jwt-token"))
                .andExpect(jsonPath("$.idUsuario").value(1))
                .andExpect(jsonPath("$.nome").value("Maria"))
                .andExpect(jsonPath("$.email").value("maria@email.com"))
                .andExpect(jsonPath("$.tipoConta").value("DIRETOR"));
    }

    @Test
    void logoffDeveInvalidarCookie() throws Exception {
        mockMvc.perform(post("/usuarios/logoff").cookie(new Cookie("authToken", "jwt-token")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("authToken=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("Max-Age=0")));
    }

    @Test
    void painelDiretoriaDeveRetornar401QuandoUsuarioNaoAutenticado() throws Exception {
        mockMvc.perform(get("/usuarios/painel-diretoria").with(user("diretor").roles("DIRETORIA")))
                .andExpect(status().isUnauthorized());
    }

        @Test
        void alterarSenhaComSenhaAtualIncorretaDeveRetornar401NoStatusENoCorpo() throws Exception {
        UsuarioDetalhesDto usuarioLogado = new UsuarioDetalhesDto(
            1, "Ana", "ana@clube.com", "HASH", "DIRETOR", 1, null
        );
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            usuarioLogado, null, usuarioLogado.getAuthorities()
        ));
        doThrow(new SenhaAtualIncorretaException())
            .when(usuarioService).alterarSenha(eq("ana@clube.com"), any());

        mockMvc.perform(put("/usuarios/senha")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"senhaAtual\":\"incorreta\",\"novaSenha\":\"novaSenha123\",\"confirmacaoNovaSenha\":\"novaSenha123\"}"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Senha atual incorreta."));
        }

    @Test
    void atualizarUnidadeDeveDelegarParaOServiceComOClubeDoLogado() throws Exception {
        UsuarioDetalhesDto usuarioLogado = new UsuarioDetalhesDto(
            1, "Ana", "ana@clube.com", "HASH", "DIRETOR", 1, null
        );
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            usuarioLogado, null, usuarioLogado.getAuthorities()
        ));
        when(usuarioService.atualizarUnidade(1, 7, 2)).thenReturn(new UsuarioResponseDto());

        mockMvc.perform(put("/usuarios/{idUsuario}/unidade", 7)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"idUnidade\":2}"))
            .andExpect(status().isOk());
    }
}
