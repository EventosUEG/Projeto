package br.ueg.eventos.dominio.usuario;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.comum.ValorInvalido;
import org.junit.jupiter.api.Test;

class AutorizacaoTest {

    @Test
    void participanteNaoEncerraEvento() {
        Usuario participante = new Participante(
                Cenario.idUsuario(), new NomeDePessoa("Ana"), new Email("ana@exemplo.com"));

        assertFalse(participante.podeExecutar(OperacaoProtegida.ENCERRAR_EVENTO));
    }

    @Test
    void organizadorPodeGerenciarEvento() {
        Usuario organizador = new Organizador(
                Cenario.idUsuario(), new NomeDePessoa("Bia"), new Email("bia@exemplo.com"));

        assertTrue(organizador.podeExecutar(OperacaoProtegida.GERENCIAR_EVENTO));
    }

    @Test
    void administradorPodeGerenciarUsuarios() {
        Usuario administrador = new Administrador(
                Cenario.idUsuario(), new NomeDePessoa("Caio"), new Email("caio@exemplo.com"));

        assertTrue(administrador.podeExecutar(OperacaoProtegida.GERENCIAR_USUARIOS));
    }

    /**
     * Seção 3 do protocolo: ela dá ao administrador — e só a ele — enxergar tudo.
     *
     * <p><i>"Gerencia usuários organizadores, parâmetros gerais e acesso administrativo; pode
     * consultar dados de <b>todos</b> os eventos."</i> O organizador administra os seus; ver a
     * agenda inteira da instituição não é responsabilidade dele.</p>
     *
     * <p>Antes desta operação existir, {@code GerenciarEvento.meusEventos} exigia
     * {@code GERENCIAR_EVENTO} e depois filtrava por dono — então o administrador, que tem a
     * permissão e não é dono de nada, recebia lista vazia.</p>
     */
    @Test
    void somenteOAdministradorConsultaTodosOsEventos() {
        Usuario administrador = new Administrador(
                Cenario.idUsuario(), new NomeDePessoa("Caio"), new Email("caio@exemplo.com"));
        Usuario organizador = new Organizador(
                Cenario.idUsuario(), new NomeDePessoa("Bia"), new Email("bia@exemplo.com"));
        Usuario participante = new Participante(
                Cenario.idUsuario(), new NomeDePessoa("Ana"), new Email("ana@exemplo.com"));

        assertTrue(administrador.podeExecutar(OperacaoProtegida.CONSULTAR_TODOS_OS_EVENTOS));
        assertFalse(organizador.podeExecutar(OperacaoProtegida.CONSULTAR_TODOS_OS_EVENTOS));
        assertFalse(participante.podeExecutar(OperacaoProtegida.CONSULTAR_TODOS_OS_EVENTOS));
    }

    @Test
    void organizadorRegistraFrequencia() {
        Usuario organizador = new Organizador(
                Cenario.idUsuario(), new NomeDePessoa("Bia"), new Email("bia@exemplo.com"));

        assertTrue(organizador.podeExecutar(OperacaoProtegida.REGISTRAR_FREQUENCIA));
    }

    @Test
    void administradorRegistraFrequencia() {
        Usuario administrador = new Administrador(
                Cenario.idUsuario(), new NomeDePessoa("Caio"), new Email("caio@exemplo.com"));

        assertTrue(administrador.podeExecutar(OperacaoProtegida.REGISTRAR_FREQUENCIA));
    }

    @Test
    void participanteNaoRegistraFrequencia() {
        Usuario participante = new Participante(
                Cenario.idUsuario(), new NomeDePessoa("Ana"), new Email("ana@exemplo.com"));

        assertFalse(participante.podeExecutar(OperacaoProtegida.REGISTRAR_FREQUENCIA));
    }

    @Test
    void operacaoNulaEhRecusada() {
        Usuario administrador = new Administrador(
                Cenario.idUsuario(), new NomeDePessoa("Caio"), new Email("caio@exemplo.com"));

        assertThrows(ValorInvalido.class, () -> administrador.podeExecutar(null));
    }
}
