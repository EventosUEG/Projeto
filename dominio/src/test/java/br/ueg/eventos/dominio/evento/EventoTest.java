package br.ueg.eventos.dominio.evento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.ueg.eventos.dominio.comum.IdEvento;
import br.ueg.eventos.dominio.comum.IdUsuario;
import br.ueg.eventos.dominio.comum.ValorInvalido;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class EventoTest {

    @Test
    void novoEventoComecaEmRascunho() {
        assertEquals(SituacaoDoEvento.RASCUNHO, Cenario.eventoValido().situacao());
    }

    @Test
    void eventoEmRascunhoNaoEhVisivelPublicamente() {
        assertFalse(Cenario.eventoValido().estaVisivelPublicamente());
    }

    @Test
    void organizadorPublicaEventoEmRascunho() {
        Evento evento = Cenario.eventoValido();

        evento.publicar(Cenario.organizador());

        assertEquals(SituacaoDoEvento.PUBLICADO, evento.situacao());
    }

    @Test
    void eventoPublicadoEhVisivelPublicamente() {
        Evento evento = Cenario.eventoValido();
        evento.publicar(Cenario.organizador());

        assertTrue(evento.estaVisivelPublicamente());
    }

    @Test
    void organizadorEncerraEventoPublicado() {
        Evento evento = Cenario.eventoValido();
        evento.publicar(Cenario.organizador());

        evento.encerrar(Cenario.organizador());

        assertEquals(SituacaoDoEvento.ENCERRADO, evento.situacao());
    }

    @Test
    void eventoEncerradoPermaneceVisivelPublicamente() {
        assertTrue(Cenario.eventoEncerrado().estaVisivelPublicamente());
    }

    @Test
    void eventoPublicadoNaoPodeSerPublicadoNovamente() {
        Evento evento = Cenario.eventoValido();
        evento.publicar(Cenario.organizador());

        assertThrows(EventoInvalido.class, () -> evento.publicar(Cenario.organizador()));
    }

    @Test
    void eventoEmRascunhoNaoPodeSerEncerrado() {
        assertThrows(EventoInvalido.class, () -> Cenario.eventoValido().encerrar(Cenario.organizador()));
    }

    @Test
    void eventoEncerradoNaoPodeSerPublicadoNovamente() {
        assertThrows(EventoInvalido.class, () -> Cenario.eventoEncerrado().publicar(Cenario.organizador()));
    }

    @Test
    void operadorNuloNaoPublicaEvento() {
        assertThrows(EventoInvalido.class, () -> Cenario.eventoValido().publicar(null));
    }

    @Test
    void operadorDiferenteDoOrganizadorNaoPublicaEvento() {
        IdUsuario outroOperador = new IdUsuario(UUID.fromString("b4594f14-4d61-4fb4-a8e7-2a3bf6b3073b"));

        assertThrows(EventoInvalido.class, () -> Cenario.eventoValido().publicar(OperadorDoEvento.dono(outroOperador)));
    }

    @Test
    void operadorNuloNaoEncerraEvento() {
        Evento evento = Cenario.eventoValido();
        evento.publicar(Cenario.organizador());

        assertThrows(EventoInvalido.class, () -> evento.encerrar(null));
    }

    @Test
    void operadorDiferenteDoOrganizadorNaoEncerraEvento() {
        Evento evento = Cenario.eventoValido();
        evento.publicar(Cenario.organizador());
        IdUsuario outroOperador = new IdUsuario(UUID.fromString("b4594f14-4d61-4fb4-a8e7-2a3bf6b3073b"));

        assertThrows(EventoInvalido.class, () -> evento.encerrar(OperadorDoEvento.dono(outroOperador)));
    }

    @Test
    void identificadorDoEventoNuloEhRecusado() {
        assertThrows(ValorInvalido.class, () -> new Evento(null, Cenario.organizadorId(), Cenario.tituloValido(), Cenario.descricaoValida(), Cenario.periodoValido(), ModalidadeDoEvento.PRESENCIAL, Cenario.localValido()));
    }

    @Test
    void organizadorNuloEhRecusado() {
        IdEvento eventoId = new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76"));

        assertThrows(ValorInvalido.class, () -> new Evento(eventoId, null, Cenario.tituloValido(), Cenario.descricaoValida(), Cenario.periodoValido(), ModalidadeDoEvento.PRESENCIAL, Cenario.localValido()));
    }

    @Test
    void periodoNuloEhRecusado() {
        IdEvento eventoId = new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76"));

        assertThrows(ValorInvalido.class, () -> new Evento(eventoId, Cenario.organizadorId(), Cenario.tituloValido(), Cenario.descricaoValida(), null, ModalidadeDoEvento.PRESENCIAL, Cenario.localValido()));
    }

    // ------------------------------------------------------------------
    // Identidade publicada (necessaria para persistir o agregado)
    // ------------------------------------------------------------------

    @Test
    void eventoPublicaOProprioIdentificador() {
        IdEvento eventoId = new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76"));

        assertEquals(eventoId, new Evento(eventoId, Cenario.organizadorId(), Cenario.tituloValido(), Cenario.descricaoValida(), Cenario.periodoValido(), ModalidadeDoEvento.PRESENCIAL, Cenario.localValido()).id());
    }

    @Test
    void eventoPublicaOOrganizadorResponsavel() {
        assertEquals(Cenario.organizadorId(), Cenario.eventoValido().organizadorId());
    }

    @Test
    void eventoPublicaOProprioPeriodo() {
        assertEquals(Cenario.periodoValido(), Cenario.eventoValido().periodo());
    }

    // ------------------------------------------------------------------
    // Reidratacao: trazer de volta um evento ja gravado
    // ------------------------------------------------------------------

    @Test
    void reconstituirDevolveOEventoNaSituacaoGravada() {
        IdEvento eventoId = new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76"));

        Evento publicado = Evento.reconstituir(eventoId, Cenario.organizadorId(), Cenario.tituloValido(), Cenario.descricaoValida(), Cenario.periodoValido(), ModalidadeDoEvento.PRESENCIAL, Cenario.localValido(),
                null,
                null, SituacaoDoEvento.PUBLICADO);

        assertEquals(SituacaoDoEvento.PUBLICADO, publicado.situacao());
        assertTrue(publicado.estaVisivelPublicamente());
        assertEquals(eventoId, publicado.id());
    }

    @Test
    void eventoReconstituidoContinuaObedecendoAsTransicoes() {
        Evento publicado = Evento.reconstituir(new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76")), Cenario.organizadorId(), Cenario.tituloValido(), Cenario.descricaoValida(), Cenario.periodoValido(), ModalidadeDoEvento.PRESENCIAL, Cenario.localValido(),
                null,
                null, SituacaoDoEvento.PUBLICADO);

        assertThrows(EventoInvalido.class, () -> publicado.publicar(Cenario.organizador()));
        publicado.encerrar(Cenario.organizador());
        assertEquals(SituacaoDoEvento.ENCERRADO, publicado.situacao());
    }

    @Test
    void reconstituirExigeASituacao() {
        assertThrows(
                ValorInvalido.class,
                () -> Evento.reconstituir(new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76")), Cenario.organizadorId(), Cenario.tituloValido(), Cenario.descricaoValida(), Cenario.periodoValido(), ModalidadeDoEvento.PRESENCIAL, Cenario.localValido(),
                null,
                null, null));
    }

    // ------------------------------------------------------------------
    // A regra de visibilidade mora na situacao, nao no agregado
    // ------------------------------------------------------------------

    @Test
    void aSituacaoSabeSeEhPublica() {
        assertFalse(SituacaoDoEvento.RASCUNHO.visivelPublicamente());
        assertTrue(SituacaoDoEvento.PUBLICADO.visivelPublicamente());
        assertTrue(SituacaoDoEvento.ENCERRADO.visivelPublicamente());
    }

    @Test
    void oEventoDelegaAVisibilidadeASituacao() {
        for (SituacaoDoEvento situacao : SituacaoDoEvento.values()) {
            Evento evento = Evento.reconstituir(new IdEvento(UUID.fromString("5e35228d-94c3-442b-a4ed-3b63d668de76")), Cenario.organizadorId(), Cenario.tituloValido(), Cenario.descricaoValida(), Cenario.periodoValido(), ModalidadeDoEvento.PRESENCIAL, Cenario.localValido(),
                null,
                null, situacao);

            assertEquals(situacao.visivelPublicamente(), evento.estaVisivelPublicamente());
        }
    }

    @Test
    void asSituacoesPublicasPodemSerEnumeradas() {
        assertEquals(
                List.of(SituacaoDoEvento.PUBLICADO, SituacaoDoEvento.ENCERRADO),
                SituacaoDoEvento.publicas());
    }

    /**
     * RN-18 — <i>"Somente <b>administrador ou</b> organizador autorizado altera dados operacionais
     * do evento"</i>.
     *
     * <h2>Por que o agregado passou a receber um operador, e não um identificador</h2>
     *
     * <p>Até aqui {@code publicar(IdUsuario)} comparava o identificador com o organizador e
     * recusava qualquer outro. Isso cumpria a metade da RN-18 que exclui participante e visitante,
     * e deixava de fora a que o PDF nomeia primeiro: o administrador.</p>
     *
     * <p>A alternativa seria a camada de aplicação passar o identificador do <i>dono</i> quando
     * quem opera é o administrador. Seria mentir para o agregado — e perderia o registro de quem
     * de fato agiu, que é justamente o que uma operação de contingência precisa ter.</p>
     *
     * <p>É o mesmo formato de {@code AutorizacaoDeFrequencia}: o domínio recebe a decisão pronta e
     * não conhece perfis. Aqui ela vem dentro de {@link OperadorDoEvento}, que carrega <b>quem</b>
     * age e <b>com que alcance</b>.</p>
     */
    @Nested
    @DisplayName("RN-18: o administrador opera evento alheio, como contingência")
    class OperacaoAdministrativa {

        @Test
        @DisplayName("quem alcança qualquer evento publica e encerra o evento dos outros")
        void administrativoOperaEventoAlheio() {
            Evento evento = Cenario.eventoValido();
            OperadorDoEvento administrador =
                    OperadorDoEvento.administrativo(Cenario.outroUsuarioId());

            evento.publicar(administrador);
            assertEquals(SituacaoDoEvento.PUBLICADO, evento.situacao());

            evento.encerrar(administrador);
            assertEquals(SituacaoDoEvento.ENCERRADO, evento.situacao());
        }

        @Test
        @DisplayName("um organizador alheio continua recusado — a contingência não é para todos")
        void organizadorAlheioContinuaRecusado() {
            Evento evento = Cenario.eventoValido();
            OperadorDoEvento intruso = OperadorDoEvento.dono(Cenario.outroUsuarioId());

            assertThrows(EventoInvalido.class, () -> evento.publicar(intruso));
            assertEquals(SituacaoDoEvento.RASCUNHO, evento.situacao(), "e nada mudou");
        }

        @Test
        @DisplayName("o alcance não dispensa a regra de situação: encerrar exige publicado")
        void alcanceNaoAtropelaASituacao() {
            Evento evento = Cenario.eventoValido();

            assertThrows(
                    EventoInvalido.class,
                    () -> evento.encerrar(OperadorDoEvento.administrativo(Cenario.outroUsuarioId())),
                    "contingência é sobre QUEM pode agir, não sobre o ciclo de vida do evento");
        }
    }
}
