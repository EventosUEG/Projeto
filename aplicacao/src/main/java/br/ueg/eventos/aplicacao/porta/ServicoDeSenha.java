package br.ueg.eventos.aplicacao.porta;

import br.ueg.eventos.dominio.usuario.SenhaProtegida;

/**
 * Porta de saída para proteger e conferir senha — RNF-05.
 *
 * <h2>Por que isto é uma porta, e não um utilitário estático</h2>
 *
 * <p>Um {@code HashUtil.hash(senha)} chamado direto do caso de uso amarraria a camada de
 * aplicação ao algoritmo. Trocar PBKDF2 por Argon2 — ou só aumentar o número de iterações
 * quando o hardware ficar mais rápido — passaria a ser uma edição no meio da regra de
 * negócio, com teste de cadastro dependendo de criptografia real para rodar.</p>
 *
 * <p>Como porta, o caso de uso diz <i>proteja</i> e <i>confira</i>, e quem responde é
 * {@code infraestrutura.seguranca}. O teste do caso de uso usa uma implementação trivial; o
 * teste do algoritmo vive junto do algoritmo.</p>
 *
 * <h2>Contrato</h2>
 *
 * <p><b>O texto da senha entra e não sai.</b> Nenhum método devolve senha em claro. A única
 * pergunta que se pode fazer sobre uma {@link SenhaProtegida} é "este texto corresponde a
 * ela?" — e a resposta é um booleano.</p>
 *
 * <p><b>Proteger a mesma senha duas vezes deve produzir valores diferentes</b>, porque cada
 * proteção usa sal próprio. Isso é o que impede descobrir que duas pessoas usam a mesma senha
 * apenas olhando o banco. Implementação que devolva sempre o mesmo valor viola o contrato.</p>
 */
public interface ServicoDeSenha {

    /** Protege o texto informado. Chamadas repetidas com o mesmo texto produzem valores distintos. */
    SenhaProtegida proteger(String senhaEmTexto);

    /** Este texto corresponde à senha protegida? Nunca lança por senha errada: devolve {@code false}. */
    boolean confere(String senhaEmTexto, SenhaProtegida protegida);
}
