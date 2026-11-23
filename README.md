# Desbravadores BackEnd Java

API REST (Java 21 + Spring Boot 4) do sistema de gestão do Clube de Desbravadores **Tigre da Montanha** (Projeto Integrador SPTech).

| Repositório | Papel |
|---|---|
| [Desbravadores-Aplicacao-Web](https://github.com/desbravadores-sisa/Desbravadores-Aplicacao-Web) | Frontend React, que consome esta API |
| **Desbravadores-BackEnd-Java** (este) | API REST |
| [Desbravadores-Banco-De-Dados](https://github.com/desbravadores-sisa/Desbravadores-Banco-De-Dados) | Scripts MySQL. **Única fonte do schema** |

🎨 Protótipo de referência: [Figma Make — prototipo_versãofinal](https://www.figma.com/make/zdjDwsWCbkBmPXUXtR9QxT/prototipo_vers%C3%A3ofinal?t=SkffTCtZwgP5uuL2-1)

---

## Novidades de 12/10/2026 (pendências do protótipo)

- **Vínculo explícito desbravador ↔ caderno** (tabela `Desbravador_Caderno`, migração 003 do banco): a Diretoria vincula e desvincula em "Ver Caderno"; `data_conclusao` guarda o histórico de cadernos concluídos (preenchida sozinha quando a criança cumpre todos os requisitos).
- **Check-in do conselheiro** nas tarefas de caderno: marcar parte das crianças → `EM ANDAMENTO`; marcar todas → `EM REVISAO` com pendência para a Diretoria (`url_s3 = "checkin:caderno"`). O conselheiro também pode **enviar com parte das crianças** (`POST /tarefas/{id}/checkin/enviar`). Em revisão, a tarefa fica lá enquanto houver alguém marcado (a pendência mostra "X de N"); sem ninguém, volta para `EM ANDAMENTO`. A visibilidade das tarefas de caderno no Kanban e no dashboard passa a seguir o vínculo, não mais a idade.
- **Kanban:** o conselheiro não arrasta para `EM REVISAO` nem tira de lá (só por evidência/check-in); excluir a evidência pendente devolve a tarefa para `EM ANDAMENTO`.
- **Envio de evidência com arquivo** (`POST /evidencias/envio`, multipart) e **foto de perfil** (`PUT/DELETE /usuarios/perfil/foto`). Arquivos (JPG/PNG/WEBP/PDF, até 5 MB, assinatura conferida) ficam na pasta `APP_UPLOADS_DIR`, servidos por `GET /arquivos/{nome}` só para usuários logados; o banco guarda só o caminho.
- **Descontos reais** (tabela `Penalidade`): `GET/POST /unidades/{id}/penalidades`, `DELETE /penalidades/{id}`; entram no ranking (`vw_resumo_unidades`) e no dashboard, e notificam o conselheiro.
- **Novo ciclo:** criar um ciclo ativo encerra o anterior e aplica o período a todos os cadernos do clube.
- **Tela "Desbravadores" do conselheiro:** `GET /desbravadores/minha-unidade` e `GET /desbravadores/{id}/requisitos`.
- **Segurança e deploy:** removidos os `System.out.println` que gravavam senha/token no log; `GET`s anônimos fechados e filtrados pelo clube do usuário; `idClube` sai do corpo de ciclos e desbravadores; `@Table` com a capitalização do schema + `NomeTabelaExatoNamingStrategy` (roda em MySQL Linux **sem** `lower_case_table_names`, validado).
- **123 testes** (`./mvnw.cmd test`) e E2E 41/41 + 10/10 + 20/20 + 53/53 (`_validacao/` na pasta raiz).

## Em que pé estamos (11/10/2026)

A branch **`consolidacao/sprint-final`** é a versão consolidada e integrada ao frontend. Ela foi criada a partir de `feature/endpoints-domains`; a `main` local antiga tinha um merge com 43 conflitos e não compilava. A `main` recebe essa versão via Pull Request.

O que foi entregue nesta etapa:

- **Autorização corrigida.** Os perfis no banco são `Diretoria` e `Conselheiro` (authority `ROLE_DIRETORIA` / `ROLE_CONSELHEIRO`). O uso de `hasRole('DIRETOR')` bloqueava com 403 todos os usuários reais.
- **Contratos alinhados ao front.** O clube vem sempre do usuário logado (o front não envia `idClube`) em tarefas, evidências, convites e no resumo de cadernos.
- **Cadastro por convite** (`token`), com os códigos 404, 410, 422 e 409; o convite passa a `ACEITO`.
- **Perfil e senha:** `GET/PUT /usuarios/perfil` e `PUT /usuarios/senha`.
- **Tarefas:** sem unidade informada, a tarefa é distribuída para todas as unidades do clube. As consultas funcionam com vários vínculos por tarefa.
- **Evidências:** a decisão da Diretoria (`APROVADA` / `RECONHECIDO` / `CORRECAO_SOLICITADA`) atualiza `Unidade_Tarefa.status_kanban`. É possível ajustar os pontos concedidos, que entram no ranking por `vw_resumo_unidades`.
- **Notificações:** `GET /notificacoes` e marcação de lidas; são geradas automaticamente quando uma evidência é decidida.
- **107 testes passando**: os testes de controller e mais 14 testes de serviço em `IntegracaoFrontServiceTest`.
- **Validação E2E:** MySQL 8.4 criado com os scripts do repo de banco, esta API e os payloads reais do front. Resultado: 41/41 verificações.

### Limitações conhecidas

| Tema | Situação |
|---|---|
| Conselheiro | ✅ Kanban, check-in, envio de evidência e tela Desbravadores (12/10) |
| Novo ciclo | ✅ encerra o anterior e aplica o período aos cadernos. O ciclo novo começa vazio: as tarefas abertas não são copiadas (decisão de 12/10) |
| Arquivos | Pasta local (`APP_UPLOADS_DIR`). Em produção, monte um volume Docker nela; sem volume, os arquivos somem ao recriar o container |
| Logs / segurança / nomes de tabela | ✅ resolvidos em 12/10 (ver "Novidades") |

---

## Configuração

As variáveis ficam no arquivo `APIDesbravadores/.env` (carregado automaticamente) ou no ambiente:

```properties
DB_URL=jdbc:mysql://localhost:3306/clube_desbravadores
DB_USER=...
DB_PASSWORD=...
JWT_SECRET=...   # precisa ser Base64 (ex.: 64 bytes aleatórios); com caracteres fora de Base64 o login retorna 500
APP_UPLOADS_DIR=/uploads   # opcional (padrão: ./uploads); evidências e fotos de perfil
```

Em Docker, persista os arquivos com um volume: `docker run ... -e APP_UPLOADS_DIR=/uploads -v desbrav-uploads:/uploads ...` (na EC2 o volume fica no disco da máquina).

```powershell
cd APIDesbravadores
Copy-Item .env.example .env   # e preencha os valores
```

- `spring.jpa.hibernate.ddl-auto=none`: o schema vem **só** do repositório de banco. Antes de subir esta versão num banco existente, aplique as migrações 001, 002 e 003 de lá e reexecute `SQL - Views.sql`.
- Nunca versione `.env`, senhas ou dumps.

## Como executar

```bash
cd APIDesbravadores
./mvnw.cmd spring-boot:run        # ou: ./mvnw.cmd -DskipTests package && java -jar target/APIDesbravadores-0.0.1-SNAPSHOT.jar
```

- API: `http://localhost:8080`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- CORS liberado para `http://localhost:5173` e `5174` (Vite)
- Autenticação: o `POST /usuarios/login` devolve o JWT no cookie httpOnly `authToken`; o header `Authorization: Bearer` também é aceito

## Endpoints

| Recurso | Endpoints |
|---|---|
| Usuários | `POST /usuarios/cadastro` · `POST /usuarios/login` · `POST /usuarios/logoff` · `GET/PUT /usuarios/perfil` · `PUT/DELETE /usuarios/perfil/foto` · `PUT /usuarios/senha` · `GET /usuarios/painel-diretoria` |
| Unidades | `GET /unidades/diretor` · `GET /unidades/{idUnidade}/dashboard` · `GET /unidades/conselheiro` · `POST /unidades` · `PUT /unidades` · `DELETE /unidades/{idUnidade}` |
| Tarefas | `GET/POST /tarefas` · `GET/PUT/DELETE /tarefas/{id}` · `PATCH /tarefas/{id}/status` · `GET /tarefas/kanban` |
| Tarefas × Unidades | `GET /tarefas-unidades/{idTarefa}` · `PUT /tarefas-unidades/{idTarefa}/status` |
| Evidências | `GET/POST /evidencias` · `POST /evidencias/envio` (multipart, conselheiro) · `GET/PUT/DELETE /evidencias/{id}` · `GET /arquivos/{nome}` |
| Vínculo e check-in de caderno | `GET/POST /cadernos/{id}/desbravadores` · `GET /cadernos/{id}/desbravadores/elegiveis` · `DELETE /cadernos/{id}/desbravadores/{idDesbravador}` · `GET /tarefas/{id}/checkin` · `PUT /tarefas/{id}/checkin/{idDesbravador}` · `POST /tarefas/{id}/checkin/enviar` · `GET /desbravadores/minha-unidade` · `GET /desbravadores/{id}/requisitos` |
| Descontos | `GET/POST /unidades/{id}/penalidades` · `DELETE /penalidades/{id}` |
| Convites | `GET/POST /convites` · `PUT/DELETE /convites/{id}` · `GET /convites/validar` |
| Notificações | `GET /notificacoes` · `PATCH /notificacoes/{id}/lida` · `PATCH /notificacoes/lidas` |
| Cadernos | `GET/POST /cadernos` · `GET/PUT/DELETE /cadernos/{id}` · `GET /cadernos/resumo` |
| Ciclos | `GET/POST /ciclos` · `GET/PUT/DELETE /ciclos/{id}` |
| Desbravadores | `GET/POST /desbravadores` · `GET/PUT/DELETE /desbravadores/{id}` |
| Execuções de caderno | `GET/POST /execucoes-caderno` · `GET/PUT/DELETE /execucoes-caderno/{id}` |
| Checklists de caderno | `GET/POST /checklists-caderno` · `GET/PUT/DELETE /checklists-caderno/{id}` |
| Clubes | `GET/POST /clubes` · `GET/PUT/DELETE /clubes/{id}` |
| Perfis | `GET/POST /perfis` · `GET/PUT/DELETE /perfis/{id}` |

As rotas da Diretoria exigem `hasRole('DIRETORIA')`. `GET /tarefas/kanban`, `PATCH /tarefas/{id}/status`, `PUT /tarefas-unidades/{id}/status` e `/unidades/conselheiro` exigem `hasRole('CONSELHEIRO')` e usam a unidade do usuário logado. O conselheiro não move tarefas para `CONCLUIDA`: isso acontece quando a Diretoria aprova a evidência.

`DELETE /unidades/{idUnidade}` é restrito à Diretoria do mesmo clube. Retorna `204` ao excluir ou `404` se a unidade não existir no clube. Remove permanentemente desbravadores, convites, penalidades, evidências, execuções, checklists e vínculos associados, além das notificações que referenciam evidências e penalidades removidas. Os usuários são mantidos sem unidade; tarefas, cadernos e demais dados compartilhados são preservados. Arquivos locais exclusivos das evidências são excluídos; arquivos usados por outros registros e arquivos em URLs externas são preservados. A exclusão dos dados do banco é transacional. Se a limpeza física falhar após o commit, a API registra o caminho temporário para recuperação manual e informa erro. Uma interrupção inesperada também pode deixar arquivos com prefixo `.exclusao-` na pasta de uploads: confira as referências no banco antes de restaurar o nome original ou removê-los.

## Testes

```bash
cd APIDesbravadores
./mvnw.cmd test
```

- `src/test/.../controller/`: testes de controller com MockMvc (services mockados).
- `src/test/.../service/IntegracaoFrontServiceTest.java`: regras dos contratos usados pelo front (convite, perfil/senha, distribuição de tarefas, decisão de evidência, pontos e notificação).

> Atenção: os testes de controller mockam o papel do usuário. Ao mudar autorização ou nomes de perfil, valide também contra o banco real, porque foi assim que o bug do `DIRETOR` × `Diretoria` passou despercebido.

## Próximos passos (backend)

1. **PR `consolidacao/sprint-final` → `main`**, depois do PR do banco (migrações 001, 002 e 003).
2. ~~Nomes de tabela, logs com senha, GETs anônimos, conselheiro (check-in/upload), ciclo global, descontos, uploads~~ ✅ 12/10.
3. **Deploy:** Dockerfile da API com o volume de uploads; trocar o `ddl-auto=none` por migrações versionadas (Flyway) se o time quiser.
4. Testes de controller para os endpoints novos (hoje cobertos por testes de serviço e pelo E2E).
