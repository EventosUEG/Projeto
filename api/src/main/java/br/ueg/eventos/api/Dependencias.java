package br.ueg.eventos.api;

import br.ueg.eventos.aplicacao.porta.AtividadeRepository;
import br.ueg.eventos.aplicacao.porta.AvaliacaoRepository;
import br.ueg.eventos.aplicacao.porta.CredencialRepository;
import br.ueg.eventos.aplicacao.porta.EventoRepository;
import br.ueg.eventos.aplicacao.porta.HistoricoDeFrequenciaRepository;
import br.ueg.eventos.aplicacao.porta.InscricaoRepository;
import br.ueg.eventos.aplicacao.porta.Relogio;
import br.ueg.eventos.aplicacao.porta.ServicoDeSenha;
import br.ueg.eventos.aplicacao.porta.TokenDeFrequenciaRepository;
import br.ueg.eventos.aplicacao.porta.UsuarioRepository;
import br.ueg.eventos.infraestrutura.persistencia.AtividadeJdbc;
import br.ueg.eventos.infraestrutura.persistencia.AvaliacaoJdbc;
import br.ueg.eventos.infraestrutura.persistencia.CredencialJdbc;
import br.ueg.eventos.infraestrutura.persistencia.EventoJdbc;
import br.ueg.eventos.infraestrutura.persistencia.FonteDeConexao;
import br.ueg.eventos.infraestrutura.persistencia.FonteDeConexaoMariaDb;
import br.ueg.eventos.infraestrutura.persistencia.HistoricoDeFrequenciaJdbc;
import br.ueg.eventos.infraestrutura.persistencia.InscricaoJdbc;
import br.ueg.eventos.infraestrutura.persistencia.TokenDeFrequenciaJdbc;
import br.ueg.eventos.infraestrutura.persistencia.UsuarioJdbc;
import br.ueg.eventos.infraestrutura.seguranca.Pbkdf2ServicoDeSenha;

/**
 * Tudo o que a API precisa para funcionar — o ponto onde as portas ganham implementação.
 *
 * <h2>O único lugar que sabe quem implementa o quê</h2>
 *
 * <p>Nenhum caso de uso, nenhum controlador e nenhuma classe do domínio menciona
 * {@code UsuarioJdbc} ou {@code Pbkdf2ServicoDeSenha}. Todos falam com as interfaces. Este
 * record é a costura — o que a literatura chama de <i>composition root</i> —, e é por ele
 * existir que trocar MariaDB por outro banco é editar {@link #comBanco}, e nada mais.</p>
 *
 * <p>É também o que permite aos testes de endpoint rodarem com os adaptadores em memória:
 * eles montam este mesmo record com outras implementações, e a API não percebe diferença.
 * ROO-09 deixa de ser afirmação e vira algo que dá para demonstrar trocando um construtor.</p>
 */
public record Dependencias(
        UsuarioRepository usuarios,
        CredencialRepository credenciais,
        EventoRepository eventos,
        AtividadeRepository atividades,
        InscricaoRepository inscricoes,
        HistoricoDeFrequenciaRepository frequencias,
        TokenDeFrequenciaRepository tokens,
        AvaliacaoRepository avaliacoes,
        ServicoDeSenha senhas,
        Relogio relogio) {

    /** A montagem de produção: MariaDB para tudo, PBKDF2 para senha, relógio do sistema. */
    public static Dependencias comBanco(FonteDeConexao fonte) {
        return new Dependencias(
                new UsuarioJdbc(fonte),
                new CredencialJdbc(fonte),
                new EventoJdbc(fonte),
                new AtividadeJdbc(fonte),
                new InscricaoJdbc(fonte),
                new HistoricoDeFrequenciaJdbc(fonte),
                new TokenDeFrequenciaJdbc(fonte),
                new AvaliacaoJdbc(fonte),
                new Pbkdf2ServicoDeSenha(),
                Relogio.doSistema());
    }

    public static Dependencias doAmbiente() {
        return comBanco(FonteDeConexaoMariaDb.doAmbiente());
    }
}
