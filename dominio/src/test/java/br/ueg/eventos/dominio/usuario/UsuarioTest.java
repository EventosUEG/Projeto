package br.ueg.eventos.dominio.usuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import br.ueg.eventos.dominio.comum.IdUsuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class UsuarioTest {

    @Test
    void atualizacaoControladaTrocaSomenteNomeEEmail() {
        IdUsuario id = Cenario.idUsuario();
        Usuario usuario = new Participante(id, new NomeDePessoa("Ana"), new Email("ana@exemplo.com"));

        usuario.atualizarDados(new NomeDePessoa("Ana Souza"), new Email("ana.souza@exemplo.com"));

        assertEquals(id, usuario.id());
        assertEquals(new NomeDePessoa("Ana Souza"), usuario.nome());
        assertEquals(new Email("ana.souza@exemplo.com"), usuario.email());
        assertEquals(Perfil.PARTICIPANTE, usuario.perfil());
    }

    @Test
    void cadaSubtipoInformaPerfilCoerente() {
        Usuario participante = new Participante(Cenario.idUsuario(), new NomeDePessoa("Ana"), new Email("ana@exemplo.com"));
        Usuario organizador = new Organizador(Cenario.idUsuario(), new NomeDePessoa("Bia"), new Email("bia@exemplo.com"));
        Usuario administrador = new Administrador(Cenario.idUsuario(), new NomeDePessoa("Caio"), new Email("caio@exemplo.com"));

        assertEquals(Perfil.PARTICIPANTE, participante.perfil());
        assertEquals(Perfil.ORGANIZADOR, organizador.perfil());
        assertEquals(Perfil.ADMINISTRADOR, administrador.perfil());
    }

    // ------------------------------------------------------------------
    // Perfil sabe construir o usuario correspondente
    // ------------------------------------------------------------------

    @Test
    @DisplayName("cada perfil constroi a sua propria subclasse")
    void perfilConstroiASuaSubclasse() {
        IdUsuario id = new IdUsuario(java.util.UUID.fromString("2c6f6a3a-5f0b-4b7d-9a1e-77f4c2c5a111"));
        NomeDePessoa nome = new NomeDePessoa("Ana Souza");
        Email email = new Email("ana.souza@ueg.br");

        assertInstanceOf(Participante.class, Perfil.PARTICIPANTE.criar(id, nome, email));
        assertInstanceOf(Organizador.class, Perfil.ORGANIZADOR.criar(id, nome, email));
        assertInstanceOf(Administrador.class, Perfil.ADMINISTRADOR.criar(id, nome, email));
    }

    @Test
    @DisplayName("o usuario construido pelo perfil devolve esse mesmo perfil")
    void construcaoEhConsistenteComOPerfil() {
        IdUsuario id = new IdUsuario(java.util.UUID.fromString("2c6f6a3a-5f0b-4b7d-9a1e-77f4c2c5a111"));
        NomeDePessoa nome = new NomeDePessoa("Ana Souza");
        Email email = new Email("ana.souza@ueg.br");

        for (Perfil perfil : Perfil.values()) {
            assertEquals(perfil, perfil.criar(id, nome, email).perfil());
        }
    }
}
