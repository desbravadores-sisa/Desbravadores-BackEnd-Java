package school.sptech.APIDesbravadores.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** Reatribuição da unidade de um usuário pela Diretoria. idUnidade nulo desvincula. */
public record UsuarioUnidadeUpdateDto(
        @Schema(description = "ID da unidade do mesmo clube; nulo remove o vínculo", example = "2")
        Integer idUnidade
) {
}
