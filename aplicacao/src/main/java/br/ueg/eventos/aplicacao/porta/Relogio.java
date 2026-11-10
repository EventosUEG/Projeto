package br.ueg.eventos.aplicacao.porta;

import java.time.Instant;

/**
 * Porta do tempo.
 *
 * <h2>Por que "agora" é uma dependência</h2>
 *
 * <p>Vários requisitos dependem do instante: RF-15 cancela <i>conforme o prazo</i>, RF-20
 * gera token <i>com validade</i>, RF-27 aceita resposta <i>dentro da janela</i>. Um caso de uso
 * que chamasse {@code Instant.now()} internamente tornaria esses testes impossíveis de
 * escrever — não há como testar "cancelamento fora do prazo" se o agora é o agora real, a não
 * ser criando dados no passado e esperando que a suíte nunca rode num fuso diferente.</p>
 *
 * <p>Com o tempo entrando pela porta, o teste diz qual é o instante e o caso de uso obedece. É
 * a mesma inversão de dependência das portas de repositório, aplicada a algo que normalmente
 * nem se percebe como dependência.</p>
 */
@FunctionalInterface
public interface Relogio {

    Instant agora();

    /** O relógio real. Usado por quem monta o grafo na borda, nunca dentro de um caso de uso. */
    static Relogio doSistema() {
        return Instant::now;
    }
}
