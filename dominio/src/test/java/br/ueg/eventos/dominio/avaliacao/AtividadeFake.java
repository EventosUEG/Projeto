package br.ueg.eventos.dominio.avaliacao;

import br.ueg.eventos.dominio.comum.IdAtividade;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.programacao.AtividadeAvaliavel;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Implementação de teste de {@link AtividadeAvaliavel}.
 *
 * <h2>Esta classe de vinte linhas é a prova de que a interface valeu a pena</h2>
 *
 * <p>A classe {@code Atividade} do Israell não existe ainda. Mesmo assim, todas as
 * regras de elegibilidade (RN-13), de submissão única (RN-14) e de consolidação
 * (RF-28) estão testadas — porque o subdomínio depende de um contrato de três métodos,
 * e não de uma classe concreta.</p>
 *
 * <p>É exatamente o que o RNF-12 exige: <i>"regras centrais devem possuir testes
 * automatizados independentes da interface"</i>. E é a demonstração prática do que o
 * ROO-07 e o ROO-08 pedem — a inversão de dependência não é um conceito abstrato aqui,
 * ela é o motivo de eu conseguir trabalhar sem esperar o colega.</p>
 *
 * <p>Quando a {@code Atividade} real ficar pronta, ela implementa a mesma interface e
 * nenhum teste muda. Este fake continua útil: testar elegibilidade contra a atividade
 * de verdade exigiria montar evento, inscrição e presença só para responder "sim" ou
 * "não" a duas perguntas.</p>
 *
 * <p>Repare que os métodos de configuração devolvem {@code this}. Isso permite escrever
 * o cenário do teste em uma linha legível:</p>
 *
 * <pre>
 * AtividadeFake.chamada("Palestra de abertura").comPresencaValidada(ANA)
 * </pre>
 */
final class AtividadeFake implements AtividadeAvaliavel {

    private final IdAtividade id;
    private final String titulo;
    private final Set<IdUsuario> inscritos = new HashSet<>();
    private final Set<IdUsuario> presencasValidadas = new HashSet<>();

    private AtividadeFake(String titulo) {
        this.id = new IdAtividade(UUID.nameUUIDFromBytes(titulo.getBytes(StandardCharsets.UTF_8)));
        this.titulo = titulo;
    }

    static AtividadeFake chamada(String titulo) {
        return new AtividadeFake(titulo);
    }

    @Override
    public IdAtividade id() {
        return id;
    }

    /** Inscrito, mas ainda sem presença validada. */
    AtividadeFake comInscrito(IdUsuario participante) {
        inscritos.add(participante);
        return this;
    }

    /** Inscrito e com presença validada: o caso elegível da RN-13. */
    AtividadeFake comPresencaValidada(IdUsuario participante) {
        inscritos.add(participante);
        presencasValidadas.add(participante);
        return this;
    }

    @Override
    public String titulo() {
        return titulo;
    }

    @Override
    public boolean estaInscrito(IdUsuario participante) {
        return inscritos.contains(participante);
    }

    @Override
    public boolean temPresencaValidada(IdUsuario participante) {
        return presencasValidadas.contains(participante);
    }
}
