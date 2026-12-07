package school.sptech.APIDesbravadores.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.APIDesbravadores.config.GerenciadorTokenJwt;
import school.sptech.APIDesbravadores.domain.Clube;
import school.sptech.APIDesbravadores.domain.Convite;
import school.sptech.APIDesbravadores.domain.Perfil;
import school.sptech.APIDesbravadores.domain.Unidade;
import school.sptech.APIDesbravadores.domain.Usuario;
import school.sptech.APIDesbravadores.dto.UsuarioCriacaoDto;
import school.sptech.APIDesbravadores.dto.UsuarioLoginDto;
import school.sptech.APIDesbravadores.dto.UsuarioPerfilUpdateDto;
import school.sptech.APIDesbravadores.dto.UsuarioResponseDto;
import school.sptech.APIDesbravadores.dto.UsuarioSenhaUpdateDto;
import school.sptech.APIDesbravadores.dto.UsuarioTokenDto;
import school.sptech.APIDesbravadores.exception.*;
import school.sptech.APIDesbravadores.mapper.UsuarioMapper;
import school.sptech.APIDesbravadores.repository.ClubeRepository;
import school.sptech.APIDesbravadores.repository.ConviteRepository;
import school.sptech.APIDesbravadores.repository.PerfilRepository;
import school.sptech.APIDesbravadores.repository.UnidadeRepository;
import school.sptech.APIDesbravadores.repository.UsuarioRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final GerenciadorTokenJwt gerenciadorTokenJwt;
    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final ClubeRepository clubeRepository;
    private final PerfilRepository perfilRepository;
    private final ConviteRepository conviteRepository;
    private final UnidadeRepository unidadeRepository;

    public UsuarioService(UsuarioRepository usuarioRepository, GerenciadorTokenJwt gerenciadorTokenJwt, AuthenticationManager authenticationManager, PasswordEncoder passwordEncoder, ClubeRepository clubeRepository, PerfilRepository perfilRepository, ConviteRepository conviteRepository, UnidadeRepository unidadeRepository) {
        this.usuarioRepository = usuarioRepository;
        this.gerenciadorTokenJwt = gerenciadorTokenJwt;
        this.authenticationManager = authenticationManager;
        this.passwordEncoder = passwordEncoder;
        this.clubeRepository = clubeRepository;
        this.perfilRepository = perfilRepository;
        this.conviteRepository = conviteRepository;
        this.unidadeRepository = unidadeRepository;
    }

    public void validacaoClube(Integer idClube){
        if (!clubeRepository.existsById(idClube)){
            throw new ClubeNãoEncontradoException();
        }
    }

    @Transactional
    public Usuario cadastrarUsuario(UsuarioCriacaoDto request){
        if (request.getToken() != null && !request.getToken().isBlank()) {
            return cadastrarPorConvite(request);
        }
        if (request.getIdClube() == null || request.getTipoConta() == null || request.getTipoConta().isBlank()) {
            throw new RequisicaoInvalidaException("Informe o token do convite ou tipoConta e idClube");
        }
        Optional<Clube> clube = clubeRepository.findById(request.getIdClube());
        if (clube.isEmpty()){
            throw new ClubeNãoEncontradoException();
        }
        Perfil perfil = perfilRepository.findByNomeIgnoreCase(request.getTipoConta())
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Perfil não encontrado: " + request.getTipoConta()));
        return salvarCadastro(request, perfil, clube.get(), null);
    }

    /**
     * Fluxo da tela /cadastro?token=...: perfil, clube e unidade vêm do convite.
     * Códigos esperados pelo front: 404 convite inexistente, 410 expirado/usado,
     * 422 e-mail diferente do convite, 409 e-mail já cadastrado.
     */
    private Usuario cadastrarPorConvite(UsuarioCriacaoDto request) {
        Convite convite = conviteRepository.findByToken(request.getToken())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Convite não encontrado"));

        if ("PENDENTE".equalsIgnoreCase(convite.getStatusConvite())
                && convite.getDataExpiracao() != null
                && convite.getDataExpiracao().isBefore(LocalDateTime.now())) {
            convite.setStatusConvite("EXPIRADO");
            conviteRepository.save(convite);
        }
        if (!"PENDENTE".equalsIgnoreCase(convite.getStatusConvite())) {
            throw new ResponseStatusException(HttpStatus.GONE, "Convite expirado ou já utilizado");
        }
        if (!convite.getEmail().equalsIgnoreCase(request.getEmail())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "E-mail não corresponde ao convite");
        }
        Usuario usuario = salvarCadastro(
                request,
                convite.getPerfil(),
                convite.getClube(),
                convite.getUnidade()
        );

        convite.setStatusConvite("ACEITO");
        conviteRepository.save(convite);
        return usuario;
    }

    private Usuario salvarCadastro(UsuarioCriacaoDto request, Perfil perfil, Clube clube,
                                   school.sptech.APIDesbravadores.domain.Unidade unidade) {
        Optional<Usuario> usuarioExistente = usuarioRepository.findByEmail(request.getEmail());
        if (usuarioExistente.filter(usuario -> Boolean.TRUE.equals(usuario.getAtivo())).isPresent()) {
            throw new EmailJaCadastradoException();
        }

        Usuario usuario = usuarioExistente.orElseGet(() -> UsuarioMapper.toEntity(request, perfil));
        usuario.setNome(request.getNome());
        usuario.setEmail(request.getEmail());
        usuario.setSenha(passwordEncoder.encode(request.getSenha()));
        usuario.setPerfil(perfil);
        usuario.setClube(clube);
        usuario.setUnidade(unidade);
        usuario.setAtivo(true);
        return usuarioRepository.save(usuario);
    }

    public UsuarioTokenDto autenticar(UsuarioLoginDto loginDto) {
        final UsernamePasswordAuthenticationToken credentials =
                new UsernamePasswordAuthenticationToken(loginDto.getEmail(), loginDto.getSenha());
        final Authentication authentication = this.authenticationManager.authenticate(credentials);
        Usuario usuarioAutenticado = usuarioRepository.findByEmail(loginDto.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não cadastrado", null));
        if (Boolean.FALSE.equals(usuarioAutenticado.getAtivo())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos");
        }
        SecurityContextHolder.getContext().setAuthentication(authentication);
        final String token = gerenciadorTokenJwt.generateToken(authentication);
        return new UsuarioTokenDto(
                usuarioAutenticado.getId(),
                usuarioAutenticado.getNome(),
                usuarioAutenticado.getEmail(),
                usuarioAutenticado.getPerfil() != null ? usuarioAutenticado.getPerfil().getNome() : null,
                token
        );
    }

    public UsuarioResponseDto buscarPerfil(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Usuário não encontrado"));
        UsuarioResponseDto dto = new UsuarioResponseDto();
        dto.setId(usuario.getId());
        dto.setNome(usuario.getNome());
        dto.setEmail(usuario.getEmail());
        dto.setTipoConta(usuario.getPerfil() != null ? usuario.getPerfil().getNome() : null);
        dto.setIdClube(usuario.getClube() != null ? usuario.getClube().getId() : null);
        dto.setIdUnidade(usuario.getUnidade() != null ? usuario.getUnidade().getId() : null);
        dto.setTelefone(usuario.getTelefone());
        dto.setFotoUrl(usuario.getFotoUrl());
        return dto;
    }

    public List<UsuarioResponseDto> buscarUsuarios(Integer idClube){
        if (idClube == null || !clubeRepository.existsById(idClube)){
            throw new ClubeNãoEncontradoException();
        }
        List<Usuario> usuarios = usuarioRepository.findByClubeIdAndAtivo(idClube,true);
        return usuarios.stream().map(UsuarioMapper::toResponse).toList();
    }

    /** Diretoria reatribui a unidade de um usuário do seu clube (ou remove o vínculo com idUnidade nulo). */
    @Transactional
    public UsuarioResponseDto atualizarUnidade(Integer idClube, Integer idUsuario, Integer idUnidade) {
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(UsuarioNaoEncontradoException::new);
        if (usuario.getClube() == null || !usuario.getClube().getId().equals(idClube)) {
            throw new AcessoNegadoException("O usuário não pertence a este clube.");
        }
        if (usuario.getPerfil() != null && "Diretoria".equalsIgnoreCase(usuario.getPerfil().getNome())) {
            throw new RequisicaoInvalidaException("Usuários da Diretoria não possuem unidade.");
        }
        if (idUnidade == null) {
            usuario.setUnidade(null);
        } else {
            Unidade unidade = unidadeRepository.findById(idUnidade)
                    .filter(u -> u.getClube() != null && idClube.equals(u.getClube().getId()))
                    .orElseThrow(() -> new EntidadeNaoEncontradaException("Unidade não encontrada neste clube"));
            usuario.setUnidade(unidade);
        }
        usuarioRepository.save(usuario);
        return UsuarioMapper.toResponse(usuario);
    }

    @Transactional
    public UsuarioResponseDto atualizarPerfil(String emailLogado, UsuarioPerfilUpdateDto dto) {
        Usuario usuario = usuarioRepository.findByEmail(emailLogado)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Usuário não encontrado"));
        if (!usuario.getEmail().equalsIgnoreCase(dto.getEmail())
                && usuarioRepository.findByEmail(dto.getEmail()).isPresent()) {
            throw new EmailJaCadastradoException();
        }
        usuario.setNome(dto.getNome());
        usuario.setEmail(dto.getEmail());
        usuario.setTelefone(dto.getTelefone());
        usuarioRepository.save(usuario);
        return buscarPerfil(dto.getEmail());
    }

    @Transactional
    public void alterarSenha(String emailLogado, UsuarioSenhaUpdateDto dto) {
        Usuario usuario = usuarioRepository.findByEmail(emailLogado)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Usuário não encontrado"));
        if (!passwordEncoder.matches(dto.getSenhaAtual(), usuario.getSenha())) {
            throw new SenhaAtualIncorretaException();
        }
        if (passwordEncoder.matches(dto.getNovaSenha(), usuario.getSenha())) {
            throw new RequisicaoInvalidaException("A nova senha deve ser diferente da senha atual.");
        }
        if (!dto.getNovaSenha().equals(dto.getConfirmacaoNovaSenha())) {
            throw new RequisicaoInvalidaException("A confirmação da nova senha não corresponde.");
        }
        usuario.setSenha(passwordEncoder.encode(dto.getNovaSenha()));
        usuarioRepository.save(usuario);
    }

    /** Troca a foto de perfil (arquivo na pasta de uploads; o banco guarda só o caminho). */
    @Transactional
    public UsuarioResponseDto atualizarFoto(String emailLogado, org.springframework.web.multipart.MultipartFile arquivo,
                                            ArmazenamentoArquivoService armazenamento) {
        Usuario usuario = usuarioRepository.findByEmail(emailLogado)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Usuário não encontrado"));
        String anterior = usuario.getFotoUrl();
        usuario.setFotoUrl(armazenamento.salvar(arquivo, true));
        usuarioRepository.save(usuario);
        armazenamento.remover(anterior);
        return buscarPerfil(emailLogado);
    }

    @Transactional
    public UsuarioResponseDto removerFoto(String emailLogado, ArmazenamentoArquivoService armazenamento) {
        Usuario usuario = usuarioRepository.findByEmail(emailLogado)
                .orElseThrow(() -> new EntidadeNaoEncontradaException("Usuário não encontrado"));
        armazenamento.remover(usuario.getFotoUrl());
        usuario.setFotoUrl(null);
        usuarioRepository.save(usuario);
        return buscarPerfil(emailLogado);
    }

    public void inativarUsuario(Integer idClube, Integer idUsuario, Integer idUsuarioLogado){

        if (idUsuario.equals(idUsuarioLogado)){
            throw new AcessoNegadoException("O usuário não pode inativar do sistema");
        }
        validacaoClube(idClube);
        Usuario usuarioLogado = usuarioRepository.findById(idUsuarioLogado).orElseThrow(UsuarioNaoEncontradoException::new);
        Usuario usuarioExclusao = usuarioRepository.findById(idUsuario).orElseThrow(UsuarioNaoEncontradoException::new);
        if (!usuarioLogado.getClube().getId().equals(idClube)){
            throw new AcessoNegadoException("O usuário não tem acesso, para inativar usuários desse clube");
        }

        if (!usuarioExclusao.getClube().getId().equals(idClube)) {
            throw new AcessoNegadoException("O usuário a ser inativado não pertence a este clube.");
        }

        if (usuarioExclusao.getPerfil().getNome().equalsIgnoreCase("DIRETORIA")){
            List<Usuario> usuarioAtivos = usuarioRepository.findByClubeIdAndAtivoAndPerfilNome(idClube,true,"DIRETORIA");
            if (usuarioAtivos.size() < 2){
                throw new RegraNegocioException("Não é possível inativar o último usuário com cargo de diretoria neste clube.");
            }
        }

        usuarioExclusao.setAtivo(false);
        usuarioRepository.save(usuarioExclusao);
    }


}
