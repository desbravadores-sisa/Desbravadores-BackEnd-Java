package school.sptech.APIDesbravadores.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import school.sptech.APIDesbravadores.dto.UsuarioCriacaoDto;
import school.sptech.APIDesbravadores.dto.UsuarioDetalhesDto;
import school.sptech.APIDesbravadores.dto.UsuarioLoginDto;
import school.sptech.APIDesbravadores.dto.UsuarioPerfilUpdateDto;
import school.sptech.APIDesbravadores.dto.UsuarioResponseDto;
import school.sptech.APIDesbravadores.dto.UsuarioSenhaUpdateDto;
import school.sptech.APIDesbravadores.dto.UsuarioSessaoDto;
import school.sptech.APIDesbravadores.dto.UsuarioUnidadeUpdateDto;
import school.sptech.APIDesbravadores.dto.UsuarioTokenDto;
import school.sptech.APIDesbravadores.mapper.UsuarioMapper;
import school.sptech.APIDesbravadores.service.UsuarioService;

import java.time.Duration;
import java.util.List;

@RestController
@RequestMapping("/usuarios")
@Tag(name = "Usuários", description = "Endpoints de cadastro, autenticação e sessão de usuários")
public class UsuarioController {

    private final UsuarioService usuarioService;

    // O cookie precisa morrer junto com o token, senão o usuário parece logado e toma 401.
    private final long jwtValidity;

    // Opcional para os testes @WebMvcTest, que não carregam serviços.
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private school.sptech.APIDesbravadores.service.ArmazenamentoArquivoService armazenamento;

    public UsuarioController(UsuarioService usuarioService, @Value("${jwt.validity}") long jwtValidity) {
        this.usuarioService = usuarioService;
        this.jwtValidity = jwtValidity;
    }

    @PostMapping("/cadastro")
    @Operation(summary = "Cadastrar um novo usuário", description = "Cria um usuário com a senha criptografada em BCrypt")
    @ApiResponse(responseCode = "201", description = "Usuário criado com sucesso")
    @ApiResponse(responseCode = "400", description = "Dados de entrada inválidos")
    @ApiResponse(responseCode = "404", description = "Clube não encontrado")
    @ApiResponse(responseCode = "409", description = "E-mail já cadastrado")
    public ResponseEntity<UsuarioResponseDto> criarUsuario(@RequestBody @Valid UsuarioCriacaoDto request){
        return ResponseEntity.status(201).body(UsuarioMapper.toResponse(usuarioService.cadastrarUsuario(request)));
    }

    @PostMapping("/login")
    @Operation(summary = "Autenticar um usuário",
            description = "Valida as credenciais e devolve o token JWT no cookie httpOnly 'authToken'. O corpo da resposta traz apenas os dados da sessão, sem o token.")
    @ApiResponse(responseCode = "200", description = "Autenticação realizada com sucesso")
    @ApiResponse(responseCode = "401", description = "E-mail ou senha inválidos")
    public ResponseEntity<UsuarioSessaoDto> login(
            @RequestBody UsuarioLoginDto usuarioLoginDto,
            HttpServletResponse response) { // Precisamos do Response para colar o Cookie!

        // Manda o email e senha pra Service e recebe o Token de volta
        UsuarioTokenDto autenticado = this.usuarioService.autenticar(usuarioLoginDto);

        // AQUI ESTÁ O SEGREDO DO COOKIE: Amarra a pulseira no pulso do cliente!
        ResponseCookie cookie = ResponseCookie.from("authToken", autenticado.getToken())
                .httpOnly(true) // JavaScript do front-end NÃO consegue roubar isso! (Segurança Anti-Hacker)
                .secure(false)  // false no localhost. Quando for pra nuvem com HTTPS, muda pra true.
                .sameSite("Strict")
                .path("/")
                .maxAge(Duration.ofSeconds(jwtValidity)) // Mesma validade do token
                .build();

        // Cola o Cookie no Cabeçalho da resposta
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

        // Cria a resposta pro Front-end (Nome e Email), MAS SEM EXPOR O TOKEN NO BODY!
        UsuarioSessaoDto sessao = new UsuarioSessaoDto(
                autenticado.getIdUsuario(),
                autenticado.getNome(),
                autenticado.getEmail(),
                autenticado.getTipoConta()
        );

        return ResponseEntity.ok(sessao);
    }

    @PostMapping("/logoff")
    @Operation(summary = "Encerrar a sessão do usuário", description = "Expira o cookie 'authToken' no navegador, invalidando a sessão")
    @ApiResponse(responseCode = "200", description = "Sessão encerrada com sucesso")
    public ResponseEntity<Void> logoff(HttpServletResponse response) {

        ResponseCookie cookie = ResponseCookie.from("authToken", "")
                .httpOnly(true)
                .secure(false)
                .sameSite("Strict")
                .path("/")
                .maxAge(0) // Isso aqui é o que diz pro navegador: "Destrua esse cookie AGORA"
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/perfil")
    @Operation(summary = "Buscar dados do perfil do usuário logado", description = "Retorna os dados do usuário autenticado")
    @ApiResponse(responseCode = "200", description = "Dados do perfil retornados com sucesso")
    public ResponseEntity<UsuarioResponseDto> buscarPerfil(@AuthenticationPrincipal UsuarioDetalhesDto usuarioLogado) {
        if (usuarioLogado == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(usuarioService.buscarPerfil(usuarioLogado.getEmail()));
    }

    @GetMapping("")
    @PreAuthorize("hasRole('DIRETORIA')")
    public ResponseEntity<List<UsuarioResponseDto>> buscarUsuarios(@AuthenticationPrincipal UsuarioDetalhesDto usuarioLogado){
        if (usuarioLogado == null){
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(usuarioService.buscarUsuarios(usuarioLogado.getIdClube()));
    }

    @PutMapping("/perfil")
    @Operation(summary = "Atualizar dados do perfil", description = "Atualiza nome e email do usuário autenticado")
    @ApiResponse(responseCode = "200", description = "Perfil atualizado com sucesso")
    public ResponseEntity<UsuarioResponseDto> atualizarPerfil(
            @AuthenticationPrincipal UsuarioDetalhesDto usuarioLogado,
            @RequestBody @Valid UsuarioPerfilUpdateDto dto) {
        if (usuarioLogado == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(usuarioService.atualizarPerfil(usuarioLogado.getEmail(), dto));
    }

    @PutMapping("/senha")
    @Operation(summary = "Alterar senha", description = "Altera a senha do usuário autenticado")
    @ApiResponse(responseCode = "200", description = "Senha alterada com sucesso")
    @ApiResponse(responseCode = "401", description = "Senha atual incorreta")
    public ResponseEntity<Void> alterarSenha(
            @AuthenticationPrincipal UsuarioDetalhesDto usuarioLogado,
            @RequestBody @Valid UsuarioSenhaUpdateDto dto) {
        if (usuarioLogado == null) {
            return ResponseEntity.status(401).build();
        }
        usuarioService.alterarSenha(usuarioLogado.getEmail(), dto);
        return ResponseEntity.ok().build();
    }

    @PutMapping("/{idUsuario}/unidade")
    @PreAuthorize("hasRole('DIRETORIA')")
    @Operation(summary = "Reatribuir a unidade de um usuário",
            description = "Diretoria vincula o usuário a outra unidade do mesmo clube; idUnidade nulo remove o vínculo")
    @ApiResponse(responseCode = "200", description = "Unidade atualizada com sucesso")
    @ApiResponse(responseCode = "404", description = "Usuário ou unidade não encontrados")
    public ResponseEntity<UsuarioResponseDto> atualizarUnidade(
            @PathVariable Integer idUsuario,
            @RequestBody UsuarioUnidadeUpdateDto dto,
            @AuthenticationPrincipal UsuarioDetalhesDto usuarioLogado) {
        if (usuarioLogado == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(usuarioService.atualizarUnidade(usuarioLogado.getIdClube(), idUsuario, dto.idUnidade()));
    }

    @DeleteMapping("")
    @PreAuthorize("hasRole('DIRETORIA')")
    public ResponseEntity<Void> inativarUsuario(@AuthenticationPrincipal UsuarioDetalhesDto usuariologado, @RequestParam Integer idUsuario){
        usuarioService.inativarUsuario(usuariologado.getIdClube(),idUsuario,usuariologado.getIdUsuario());
        return ResponseEntity.noContent().build();
    }


    @PutMapping(value = "/perfil/foto", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Enviar foto de perfil", description = "Imagem JPG, PNG ou WEBP de até 5 MB")
    public ResponseEntity<UsuarioResponseDto> enviarFoto(
            @AuthenticationPrincipal UsuarioDetalhesDto usuarioLogado,
            @RequestParam("arquivo") org.springframework.web.multipart.MultipartFile arquivo) {
        if (usuarioLogado == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(usuarioService.atualizarFoto(usuarioLogado.getEmail(), arquivo, armazenamento));
    }

    @DeleteMapping("/perfil/foto")
    @Operation(summary = "Remover foto de perfil")
    public ResponseEntity<UsuarioResponseDto> removerFoto(@AuthenticationPrincipal UsuarioDetalhesDto usuarioLogado) {
        if (usuarioLogado == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(usuarioService.removerFoto(usuarioLogado.getEmail(), armazenamento));
    }
}
