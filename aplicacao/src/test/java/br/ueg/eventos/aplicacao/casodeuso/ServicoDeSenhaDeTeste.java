package br.ueg.eventos.aplicacao.casodeuso;

import br.ueg.eventos.aplicacao.porta.ServicoDeSenha;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import br.ueg.eventos.dominio.usuario.SenhaProtegida;

/**
 * {@link ServicoDeSenha} de teste — <b>não</b> é criptografia, e não finge ser.
 *
 * <h2>Por que os testes de caso de uso não usam o PBKDF2 de verdade</h2>
 *
 * <p>Duas razões. A primeira é de arquitetura: {@code aplicacao} não depende de
 * {@code infraestrutura}, e não pode depender — é essa direção que o item 8.1 exige e que o
 * teste de estrutura verifica. A segunda é de custo: 210 mil iterações por cadastro tornariam
 * lenta uma suíte que roda a cada mudança.</p>
 *
 * <h2>O que este dublê preserva, e por quê</h2>
 *
 * <p>Ele cumpre as duas garantias do contrato que os testes de caso de uso realmente usam:
 * <b>o texto não aparece no valor</b> (aqui, por estar invertido e prefixado) e <b>a mesma
 * senha produz valores diferentes</b>, por causa do contador. Sem a segunda, um teste que
 * comparasse dois cadastros passaria aqui e falharia com a implementação real.</p>
 *
 * <p>O algoritmo de verdade é testado onde ele vive: {@code Pbkdf2ServicoDeSenhaTest}. Nenhum
 * teste deste pacote afirma nada sobre força criptográfica — afirmar isso contra este dublê
 * seria testar o dublê.</p>
 */
final class ServicoDeSenhaDeTeste implements ServicoDeSenha {

    private int protecoes = 0;

    @Override
    public SenhaProtegida proteger(String senhaEmTexto) {
        if (senhaEmTexto == null || senhaEmTexto.isBlank()) {
            throw new ValorInvalido("A senha não pode ser vazia.");
        }
        protecoes++;
        return new SenhaProtegida("dublê-de-teste", protecoes + ":" + inverter(senhaEmTexto));
    }

    @Override
    public boolean confere(String senhaEmTexto, SenhaProtegida protegida) {
        if (senhaEmTexto == null || protegida == null) {
            return false;
        }
        int separador = protegida.valor().indexOf(':');
        return separador > 0 && protegida.valor().substring(separador + 1).equals(inverter(senhaEmTexto));
    }

    boolean protegeuAlgumaVez() {
        return protecoes > 0;
    }

    private static String inverter(String texto) {
        return new StringBuilder(texto).reverse().toString();
    }
}
