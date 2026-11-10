/*
 * Telas de gestao do site - RF-04 a RF-08, RF-13, RF-19, RF-20, RF-22 a RF-25, RF-28 a RF-31.
 *
 * O QUE ESTE ARQUIVO E
 *
 *   O espelho de `JanelaDoOrganizador`, no navegador. As quatro abas sao as quatro abas do
 *   desktop, sobre exatamente as mesmas rotas -- nenhuma rota foi criada para o site, e nenhuma
 *   existe so aqui. GestaoNoSiteTest falha se alguma capacidade do desktop deixar de existir
 *   nesta tela, porque a forma de as duas interfaces divergirem e silenciosa: alguem acrescenta
 *   um botao la, ninguem acrescenta aqui, e a diferenca so aparece na apresentacao.
 *
 * POR QUE E UM ARQUIVO SEPARADO
 *
 *   `app.js` ja passava de mil linhas atendendo o participante. Misturar o que se FREQUENTA com
 *   o que se ADMINISTRA deixaria as duas coisas mais dificeis de ler, e sao publicos diferentes.
 *   O que e compartilhado continua compartilhado: `chamar`, `avisar`, `elemento` e `estado` vem
 *   de `app.js`, e a vista de gestao entra no mesmo `aplicarVista` das outras.
 *
 * A REGRA DE `app.js` VALE AQUI TAMBEM
 *
 *   Nenhuma regra de negocio. A tela nao decide se um evento pode ser publicado, se a data ainda
 *   pode mudar ou se ha permissao: manda a chamada e deixa a recusa vir do dominio, com a
 *   mensagem do dominio. O unico juizo feito aqui e sobre o que MOSTRAR -- e mostrar de menos
 *   nunca permite de mais.
 */

// --------------------------------------------------------------- estado

estado.gestao = {
  eventos: [],
  atividades: [],
  eventoId: null,
  atividadeId: null,
  aba: 'programacao',
  carregado: false,
};

/**
 * Quem vê a gestão.
 *
 * A pergunta é feita ao DOMÍNIO, não ao nome do perfil: `/api/sessao` devolve `permissoes` como
 * um mapa de operação para booleano, e `GERENCIAR_EVENTO` é a operação que o agregado consulta.
 * Repetir aqui a lista de nomes de perfil seria copiar uma decisão que já existe em
 * `Organizador.podeExecutar` — e no dia em que ela mudasse, a cópia continuaria a antiga.
 */
function podeAdministrar() {
  const permissoes = estado.usuario && estado.usuario.permissoes;
  return Boolean(permissoes && permissoes.GERENCIAR_EVENTO);
}

// --------------------------------------------------------------- datas

/**
 * De `<input type="datetime-local">` para o que `ZonedDateTime.parse` espera.
 *
 * O campo devolve `2026-10-20T09:00`, sem fuso nenhum — e o domínio guarda o NOME do fuso, não
 * só o deslocamento, porque é o nome que sobrevive ao horário de verão (RN-20). Mandar o
 * instante em UTC "funcionaria" e gravaria `Z` como fuso do evento, perdendo essa informação
 * para sempre. Então montamos a forma completa, a mesma que o campo do desktop mostra:
 *
 *     2026-10-20T09:00:00-03:00[America/Sao_Paulo]
 */
function comFuso(local) {
  if (!local) return null;

  const completo = local.length === 16 ? local + ':00' : local;
  const momento = new Date(completo);
  if (Number.isNaN(momento.getTime())) return null;

  // getTimezoneOffset devolve minutos ATRAS de UTC: para -03:00 devolve 180. O sinal inverte.
  const deslocamento = -momento.getTimezoneOffset();
  const sinal = deslocamento < 0 ? '-' : '+';
  const absoluto = Math.abs(deslocamento);
  const horas = String(Math.floor(absoluto / 60)).padStart(2, '0');
  const minutos = String(absoluto % 60).padStart(2, '0');
  const zona = Intl.DateTimeFormat().resolvedOptions().timeZone;

  return `${completo}${sinal}${horas}:${minutos}[${zona}]`;
}

/** O caminho de volta: de ISO para o que o campo `datetime-local` aceita. */
function paraCampoDeData(iso) {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const p = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`;
}

/** A janela de avaliação é `LocalDateTime`: sem fuso, de propósito — é hora de parede. */
function semFuso(local) {
  if (!local) return null;
  return local.length === 16 ? local + ':00' : local;
}

// --------------------------------------------------------------- apoio de tela

function campos(formulario) {
  return Object.fromEntries(new FormData(formulario).entries());
}

function texto(valor) {
  const limpo = String(valor === undefined || valor === null ? '' : valor).trim();
  return limpo === '' ? null : limpo;
}

function inteiro(valor) {
  const limpo = texto(valor);
  return limpo === null ? null : Number(limpo);
}

/** Uma tabela de verdade, dentro de um contêiner que rola sozinho em tela estreita. */
function tabela(cabecalho, linhas) {
  const caixa = elemento('div', 'rolagem');
  const tabela = elemento('table', 'tabela');

  const cabeca = elemento('thead');
  const linhaDeCabecalho = elemento('tr');
  for (const titulo of cabecalho) {
    linhaDeCabecalho.append(elemento('th', null, titulo));
  }
  cabeca.append(linhaDeCabecalho);

  const corpo = elemento('tbody');
  for (const linha of linhas) {
    const tr = elemento('tr');
    for (const celula of linha) {
      tr.append(elemento('td', null, celula));
    }
    corpo.append(tr);
  }

  tabela.append(cabeca, corpo);
  caixa.append(tabela);
  return caixa;
}

/**
 * Executa uma ação e conta o que aconteceu.
 *
 * Toda ação de gestão termina do mesmo jeito: ou avisa o sucesso em português, ou mostra a
 * mensagem que a API escreveu. Repetir esse try/catch quinze vezes seria quinze chances de uma
 * delas engolir o erro em silêncio — que é o defeito mais caro de achar depois.
 */
async function tentar(acao, mensagemDeSucesso) {
  try {
    const resultado = await acao();
    if (mensagemDeSucesso) avisar(mensagemDeSucesso);
    return resultado;
  } catch (erro) {
    avisar(erro.message, 'erro');
    return undefined;
  }
}

function exigirEvento() {
  if (!estado.gestao.eventoId) {
    avisar('Escolha um evento primeiro.', 'erro');
    return false;
  }
  return true;
}

function exigirAtividade() {
  if (!estado.gestao.atividadeId) {
    avisar('Escolha uma atividade primeiro.', 'erro');
    return false;
  }
  return true;
}

// --------------------------------------------------------------- abas

function mostrarAba(nome) {
  estado.gestao.aba = nome;

  for (const painel of ['programacao', 'frequencia', 'avaliacao', 'relatorios']) {
    document.getElementById('painel-' + painel).hidden = painel !== nome;
  }
  for (const aba of document.querySelectorAll('#abas-gestao .aba')) {
    const ativa = aba.dataset.aba === nome;
    aba.classList.toggle('ativo', ativa);
    aba.setAttribute('aria-selected', String(ativa));
  }

  // A frequência é a única aba cujo conteúdo envelhece sozinho: gente marca presença enquanto a
  // tela está aberta. Recarregar ao entrar custa uma chamada e evita decidir sobre dado velho.
  if (nome === 'frequencia' && estado.gestao.atividadeId) {
    carregarFrequencia();
  }
}

// --------------------------------------------------------------- carga

/** Chamado por `aplicarVista`, toda vez que a vista de gestão aparece. */
async function abrirGestao() {
  if (!podeAdministrar() || estado.gestao.carregado) return;
  estado.gestao.carregado = true;
  await carregarMeusEventos();
}

async function carregarMeusEventos() {
  const seletor = document.getElementById('gestao-evento');

  const eventos = await tentar(() => chamar('/api/meus-eventos'));
  if (eventos === undefined) return;

  estado.gestao.eventos = eventos;

  if (eventos.length === 0) {
    seletor.replaceChildren(opcao('', 'Nenhum evento ainda — cadastre o primeiro abaixo'));
    estado.gestao.eventoId = null;
    document.getElementById('situacao-do-evento').textContent = '';
    return;
  }

  seletor.replaceChildren(...eventos.map((evento) =>
    opcao(evento.id, `${evento.titulo} · ${SITUACOES[evento.situacao] || evento.situacao}`)));

  const aindaExiste = eventos.some((e) => e.id === estado.gestao.eventoId);
  if (!aindaExiste) estado.gestao.eventoId = eventos[0].id;
  seletor.value = estado.gestao.eventoId;

  await selecionarEvento(estado.gestao.eventoId);
}

const SITUACOES = { RASCUNHO: 'rascunho', PUBLICADO: 'publicado', ENCERRADO: 'encerrado' };

function opcao(valor, rotulo) {
  const criada = elemento('option', null, rotulo);
  criada.value = valor;
  return criada;
}

function eventoAtual() {
  return estado.gestao.eventos.find((e) => e.id === estado.gestao.eventoId) || null;
}

function atividadeAtual() {
  return estado.gestao.atividades.find((a) => a.id === estado.gestao.atividadeId) || null;
}

async function selecionarEvento(id) {
  estado.gestao.eventoId = id || null;
  preencherFormularioDoEvento(eventoAtual());
  atualizarLinksCsv();
  await carregarAtividadesDaGestao();
}

/**
 * A programação do organizador — `/api/meus-eventos/{id}/atividades`, e não a pública.
 *
 * A rota pública só devolve o que está visível, então num evento em rascunho ela responde 404
 * sobre o próprio evento de quem o criou. Foi um defeito real no desktop; repetir a
 * rota errada aqui reintroduziria o mesmo defeito numa interface nova.
 */
async function carregarAtividadesDaGestao() {
  const alvo = document.getElementById('atividades-da-gestao');
  const seletor = document.getElementById('gestao-atividade');

  if (!estado.gestao.eventoId) {
    estado.gestao.atividades = [];
    estado.gestao.atividadeId = null;
    seletor.replaceChildren(opcao('', '—'));
    alvo.replaceChildren(elemento('p', 'vazio', 'Escolha um evento.'));
    return;
  }

  const atividades = await tentar(() =>
    chamar(`/api/meus-eventos/${estado.gestao.eventoId}/atividades`));
  if (atividades === undefined) return;

  estado.gestao.atividades = atividades;

  if (atividades.length === 0) {
    estado.gestao.atividadeId = null;
    seletor.replaceChildren(opcao('', 'Nenhuma atividade ainda'));
    alvo.replaceChildren(elemento('p', 'vazio', 'Este evento ainda não tem programação.'));
    atualizarLinksCsv();
    return;
  }

  seletor.replaceChildren(...atividades.map((atividade) =>
    opcao(atividade.id, `${atividade.titulo} · ${hhmm(atividade.inicio)}`)));

  if (!atividades.some((a) => a.id === estado.gestao.atividadeId)) {
    estado.gestao.atividadeId = atividades[0].id;
  }
  seletor.value = estado.gestao.atividadeId;

  alvo.replaceChildren(...atividades.map(desenharLinhaDeAtividade));
  atualizarLinksCsv();
}

// --------------------------------------------------------------- RF-04 e RF-07

function preencherFormularioDoEvento(evento) {
  const formulario = document.getElementById('formulario-de-evento');
  const situacao = document.getElementById('situacao-do-evento');

  if (!evento) {
    formulario.reset();
    situacao.textContent = 'Nenhum evento carregado: preencher e salvar cria um novo.';
    return;
  }

  formulario.titulo.value = evento.titulo || '';
  formulario.descricao.value = evento.descricao || '';
  formulario.modalidade.value = evento.modalidade || 'PRESENCIAL';
  formulario.local.value = evento.local || '';
  formulario.politicaDeInscricao.value = evento.politicaDeInscricao || 'EVENTO_COM_ESCOLHA_DE_ATIVIDADES';
  formulario.antecedenciaDeCancelamentoEmHoras.value = evento.antecedenciaDeCancelamentoEmHoras ?? '';
  formulario.inicio.value = paraCampoDeData(evento.inicio);
  formulario.fim.value = paraCampoDeData(evento.fim);

  // O que pode mudar depende da situação, e quem sabe disso é o agregado: em PUBLICADO o texto
  // se corrige e a data não. A tela não esconde campo nenhum por isso — ela diz o estado, e
  // deixa a recusa vir de lá, com a mensagem de lá.
  situacao.textContent =
    `Situação: ${SITUACOES[evento.situacao] || evento.situacao}.`
    + (evento.situacao === 'PUBLICADO'
      ? ' Publicado: dá para corrigir título, descrição e local; mudar data ou modalidade o domínio recusa.'
      : '');
}

function corpoDoEvento() {
  const dados = campos(document.getElementById('formulario-de-evento'));
  return {
    titulo: texto(dados.titulo),
    descricao: texto(dados.descricao),
    inicio: comFuso(dados.inicio),
    fim: comFuso(dados.fim),
    modalidade: texto(dados.modalidade),
    local: texto(dados.local),
    politicaDeInscricao: texto(dados.politicaDeInscricao),
    antecedenciaDeCancelamentoEmHoras: inteiro(dados.antecedenciaDeCancelamentoEmHoras),
  };
}

async function salvarEvento(evento) {
  evento.preventDefault();

  const corpo = corpoDoEvento();
  const editando = Boolean(estado.gestao.eventoId);

  const feito = await tentar(
    () => editando
      ? chamar(`/api/eventos/${estado.gestao.eventoId}`, { method: 'PUT', body: JSON.stringify(corpo) })
      : chamar('/api/eventos', { method: 'POST', body: JSON.stringify(corpo) }),
    editando ? 'Evento atualizado.' : 'Evento criado.');

  if (feito === undefined) return;
  if (!editando && feito && feito.id) estado.gestao.eventoId = feito.id;

  await carregarMeusEventos();
}

async function publicarEvento() {
  if (!exigirEvento()) return;
  const feito = await tentar(
    () => chamar(`/api/eventos/${estado.gestao.eventoId}/publicacao`, { method: 'POST', body: '{}' }),
    'Evento publicado. Agora ele aparece no catálogo.');
  if (feito !== undefined) await carregarMeusEventos();
}

async function encerrarEvento() {
  if (!exigirEvento()) return;
  const feito = await tentar(
    () => chamar(`/api/eventos/${estado.gestao.eventoId}/encerramento`, { method: 'POST', body: '{}' }),
    'Evento encerrado.');
  if (feito !== undefined) await carregarMeusEventos();
}

// --------------------------------------------------------------- RF-05, RF-08, RF-13, RF-19

async function cadastrarAtividade(evento) {
  evento.preventDefault();
  if (!exigirEvento()) return;

  const dados = campos(evento.target);
  const corpo = {
    titulo: texto(dados.titulo),
    tipo: texto(dados.tipo),
    inicio: comFuso(dados.inicio),
    fim: comFuso(dados.fim),
    local: texto(dados.local),
    trilha: texto(dados.trilha),
    categoria: texto(dados.categoria),
    criterioDePresenca: texto(dados.criterioDePresenca),
    limiteDeVagas: inteiro(dados.limiteDeVagas),
  };

  const feito = await tentar(
    () => chamar(`/api/eventos/${estado.gestao.eventoId}/atividades`,
      { method: 'POST', body: JSON.stringify(corpo) }),
    'Atividade cadastrada.');

  if (feito === undefined) return;
  evento.target.reset();
  await carregarAtividadesDaGestao();
}

const CRITERIOS = {
  CHECK_IN_UNICO: 'check-in único',
  ENTRADA_E_SAIDA: 'entrada e saída',
  VALIDACAO_MANUAL: 'validação manual',
};

/** Uma atividade da programação, com o que dá para mudar nela sem sair da linha. */
function desenharLinhaDeAtividade(atividade) {
  const linha = elemento('div', 'linha-gestao');

  const identificacao = elemento('div', 'linha-identificacao');
  identificacao.append(
    elemento('strong', null, atividade.titulo),
    elemento('span', 'linha-detalhe',
      `${atividade.tipo} · ${diaCurto(atividade.inicio)} ${hhmm(atividade.inicio)}–${hhmm(atividade.fim)}`
      + ` · ${atividade.local} · ${CRITERIOS[atividade.criterioDePresenca] || atividade.criterioDePresenca}`));

  const pessoas = (atividade.pessoas || [])
    .map((pessoa) => `${pessoa.nome || pessoa.pessoaId} (${papelLegivel(pessoa.papel)})`)
    .join(', ');
  if (pessoas) identificacao.append(elemento('span', 'linha-detalhe', pessoas));

  // RF-13. Campo em branco desliga o controle de vagas: é o que `PUT .../vagas` com nulo faz, e
  // o placeholder diz isso em vez de deixar o branco parecer engano.
  const vagas = elemento('form', 'linha-acao');
  const campoDeVagas = document.createElement('input');
  campoDeVagas.type = 'number';
  campoDeVagas.min = '1';
  campoDeVagas.name = 'limiteDeVagas';
  campoDeVagas.placeholder = 'sem limite';
  campoDeVagas.value = atividade.limiteDeVagas ?? '';
  vagas.append(rotulo('Vagas', campoDeVagas), botao('Salvar', 'secundario', 'submit'));
  vagas.addEventListener('submit', (evento) => {
    evento.preventDefault();
    definirVagas(atividade, inteiro(campoDeVagas.value));
  });

  // RF-08. O identificador é digitado porque é o que a API pede e não há rota que liste
  // pessoas — a mesma limitação do desktop, e o lugar honesto de registrá-la é aqui.
  const vinculo = elemento('form', 'linha-acao');
  const campoDePessoa = document.createElement('input');
  campoDePessoa.type = 'text';
  campoDePessoa.name = 'pessoaId';
  campoDePessoa.placeholder = 'identificador da pessoa';
  const papel = document.createElement('select');
  papel.name = 'papel';
  papel.append(
    opcao('PALESTRANTE', 'Palestrante'),
    opcao('APRESENTADOR', 'Apresentador'),
    opcao('RESPONSAVEL', 'Responsável'));
  vinculo.append(rotulo('Vincular', campoDePessoa), rotulo('Papel', papel), botao('Vincular', 'secundario', 'submit'));
  vinculo.addEventListener('submit', (evento) => {
    evento.preventDefault();
    vincularPessoa(atividade, texto(campoDePessoa.value), papel.value, campoDePessoa);
  });

  const acoes = elemento('div', 'linha-acoes');
  acoes.append(vagas, vinculo);

  linha.append(identificacao, acoes);
  return linha;
}

function rotulo(textoDoRotulo, controle) {
  const marca = elemento('label', 'campo-inline', textoDoRotulo);
  marca.append(controle);
  return marca;
}

function botao(rotuloDoBotao, classe, tipo) {
  const criado = elemento('button', classe, rotuloDoBotao);
  criado.type = tipo || 'button';
  return criado;
}

async function definirVagas(atividade, limite) {
  const feito = await tentar(
    () => chamar(`/api/atividades/${atividade.id}/vagas`,
      { method: 'PUT', body: JSON.stringify({ limiteDeVagas: limite }) }),
    limite === null
      ? `Controle de vagas desligado em ${atividade.titulo}.`
      : `${atividade.titulo}: ${limite} vaga(s).`);
  if (feito !== undefined) await carregarAtividadesDaGestao();
}

async function vincularPessoa(atividade, pessoaId, papel, campo) {
  if (!pessoaId) {
    avisar('Informe o identificador da pessoa.', 'erro');
    return;
  }
  const feito = await tentar(
    () => chamar(`/api/atividades/${atividade.id}/vinculos`,
      { method: 'POST', body: JSON.stringify({ pessoaId, papel }) }),
    'Pessoa vinculada.');
  if (feito === undefined) return;
  campo.value = '';
  await carregarAtividadesDaGestao();
}

// --------------------------------------------------------------- RF-20, RF-22, RF-23

async function gerarToken() {
  if (!exigirAtividade()) return;

  const minutos = inteiro(document.getElementById('validade-do-token').value);
  const token = await tentar(() =>
    chamar(`/api/atividades/${estado.gestao.atividadeId}/token`,
      { method: 'POST', body: JSON.stringify({ minutosDeValidade: minutos }) }));

  if (token === undefined) return;

  const alvo = document.getElementById('token-gerado');
  alvo.replaceChildren(
    elemento('span', 'token-valor', token.valor),
    elemento('span', 'token-prazo', `vale até ${hhmm(token.expiraEm)}`));
  alvo.hidden = false;
}

/** A lista da sala — RF-23. */
async function carregarFrequencia() {
  const alvo = document.getElementById('lista-de-frequencia');
  const seletorDeParticipante = document.querySelector('#formulario-de-correcao [name="participanteId"]');

  if (!estado.gestao.atividadeId) {
    alvo.replaceChildren(elemento('p', 'vazio', 'Escolha uma atividade.'));
    seletorDeParticipante.replaceChildren();
    return;
  }

  const situacoes = await tentar(() =>
    chamar(`/api/atividades/${estado.gestao.atividadeId}/frequencia`));
  if (situacoes === undefined) return;

  if (situacoes.length === 0) {
    alvo.replaceChildren(elemento('p', 'vazio', 'Ninguém marcou presença nesta atividade ainda.'));
    seletorDeParticipante.replaceChildren();
    return;
  }

  alvo.replaceChildren(tabela(
    ['Participante', 'Situação'],
    situacoes.map((linha) => [linha.participanteId, SITUACOES_DE_PRESENCA[linha.situacao] || linha.situacao])));

  // O mesmo dado alimenta o seletor da correção manual: quem já aparece na lista é quem se pode
  // corrigir sem digitar identificador nenhum.
  seletorDeParticipante.replaceChildren(...situacoes.map((linha) =>
    opcao(linha.participanteId,
      `${linha.participanteId} — ${SITUACOES_DE_PRESENCA[linha.situacao] || linha.situacao}`)));
}

const SITUACOES_DE_PRESENCA = {
  PRESENTE: 'presente',
  PARCIAL: 'parcial',
  AUSENTE: 'ausente',
};

async function lancarCorrecao(evento) {
  evento.preventDefault();
  if (!exigirAtividade()) return;

  const dados = campos(evento.target);
  const feito = await tentar(
    () => chamar(`/api/atividades/${estado.gestao.atividadeId}/frequencia/correcao`, {
      method: 'POST',
      body: JSON.stringify({
        participanteId: texto(dados.participanteId),
        tipo: texto(dados.tipo),
        motivo: texto(dados.motivo),
      }),
    }),
    'Marcação lançada, com o motivo registrado.');

  if (feito === undefined) return;
  evento.target.motivo.value = '';
  await carregarFrequencia();
}

// --------------------------------------------------------------- RF-24, RF-25, RF-28

const TIPOS_DE_PERGUNTA = {
  TEXTO: 'Texto livre',
  ESCALA: 'Escala numérica',
  ESCOLHA_UNICA: 'Escolha única',
};

/**
 * Uma pergunta em construção.
 *
 * Cada tipo pede um detalhe diferente — tamanho máximo, os extremos da escala, as opções —, e os
 * três campos aparecem conforme o tipo escolhido. Mostrar os três sempre convidaria a preencher
 * o que vai ser ignorado, e o `CHECK` do banco recusaria a linha com uma mensagem sobre colunas,
 * não sobre o formulário.
 */
function adicionarPergunta() {
  const linha = elemento('div', 'linha-pergunta');

  const tipo = document.createElement('select');
  tipo.className = 'pergunta-tipo';
  tipo.append(...Object.entries(TIPOS_DE_PERGUNTA).map(([valor, rotuloDoTipo]) => opcao(valor, rotuloDoTipo)));

  const enunciado = document.createElement('input');
  enunciado.type = 'text';
  enunciado.className = 'pergunta-enunciado';
  enunciado.placeholder = 'O que você quer perguntar?';
  enunciado.required = true;

  const obrigatoria = document.createElement('input');
  obrigatoria.type = 'checkbox';
  obrigatoria.className = 'pergunta-obrigatoria';

  const tamanho = document.createElement('input');
  tamanho.type = 'number';
  tamanho.className = 'pergunta-tamanho';
  tamanho.min = '1';
  tamanho.value = '1000';

  const minimo = document.createElement('input');
  minimo.type = 'number';
  minimo.className = 'pergunta-minimo';
  minimo.value = '1';

  const maximo = document.createElement('input');
  maximo.type = 'number';
  maximo.className = 'pergunta-maximo';
  maximo.value = '5';

  const opcoes = document.createElement('input');
  opcoes.type = 'text';
  opcoes.className = 'pergunta-opcoes';
  opcoes.placeholder = 'Sim; Não; Em parte';

  const detalheDeTexto = rotulo('Tamanho', tamanho);
  const detalheDeEscala = elemento('span', 'par-de-campos');
  detalheDeEscala.append(rotulo('De', minimo), rotulo('a', maximo));
  const detalheDeOpcoes = rotulo('Opções (separadas por ;)', opcoes);

  function ajustar() {
    detalheDeTexto.hidden = tipo.value !== 'TEXTO';
    detalheDeEscala.hidden = tipo.value !== 'ESCALA';
    detalheDeOpcoes.hidden = tipo.value !== 'ESCOLHA_UNICA';
  }
  tipo.addEventListener('change', ajustar);

  const remover = botao('Remover', 'discreto');
  remover.addEventListener('click', () => linha.remove());

  linha.append(
    rotulo('Tipo', tipo),
    rotulo('Enunciado', enunciado),
    rotulo('Obrigatória', obrigatoria),
    detalheDeTexto, detalheDeEscala, detalheDeOpcoes,
    remover);

  ajustar();
  document.getElementById('perguntas-do-questionario').append(linha);
}

function perguntasInformadas() {
  return [...document.querySelectorAll('#perguntas-do-questionario .linha-pergunta')].map((linha) => {
    const tipo = linha.querySelector('.pergunta-tipo').value;
    const opcoes = texto(linha.querySelector('.pergunta-opcoes').value);
    return {
      tipo,
      enunciado: texto(linha.querySelector('.pergunta-enunciado').value),
      obrigatoria: linha.querySelector('.pergunta-obrigatoria').checked,
      tamanhoMaximo: tipo === 'TEXTO' ? inteiro(linha.querySelector('.pergunta-tamanho').value) : null,
      escalaMinimo: tipo === 'ESCALA' ? inteiro(linha.querySelector('.pergunta-minimo').value) : null,
      escalaMaximo: tipo === 'ESCALA' ? inteiro(linha.querySelector('.pergunta-maximo').value) : null,
      opcoes: tipo === 'ESCOLHA_UNICA' && opcoes
        ? opcoes.split(';').map((parte) => parte.trim()).filter(Boolean)
        : [],
    };
  });
}

async function criarQuestionario(evento) {
  evento.preventDefault();
  if (!exigirAtividade()) return;

  const perguntas = perguntasInformadas();
  if (perguntas.length === 0) {
    avisar('Um questionário sem perguntas não avalia nada — acrescente ao menos uma.', 'erro');
    return;
  }

  const dados = campos(evento.target);
  const feito = await tentar(
    () => chamar(`/api/atividades/${estado.gestao.atividadeId}/questionario`, {
      method: 'POST',
      body: JSON.stringify({
        titulo: texto(dados.titulo),
        instrucoes: texto(dados.instrucoes) || '',
        politicaDeIdentificacao: texto(dados.politicaDeIdentificacao),
        politicaDeEdicao: texto(dados.politicaDeEdicao),
        janelaInicio: semFuso(dados.janelaInicio),
        janelaFim: semFuso(dados.janelaFim),
        perguntas,
      }),
    }),
    'Questionário criado.');

  if (feito === undefined) return;
  evento.target.reset();
  document.getElementById('perguntas-do-questionario').replaceChildren();
}

async function consolidar(escopo) {
  const alvo = document.getElementById('consolidacao');

  if (escopo === 'evento' && !exigirEvento()) return;
  if (escopo === 'atividade' && !exigirAtividade()) return;

  const caminho = escopo === 'evento'
    ? `/api/eventos/${estado.gestao.eventoId}/consolidacao`
    : `/api/atividades/${estado.gestao.atividadeId}/consolidacao`;

  const resposta = await tentar(() => chamar(caminho));
  if (resposta === undefined) return;

  const consolidados = Array.isArray(resposta) ? resposta : [resposta];
  if (consolidados.length === 0) {
    alvo.replaceChildren(elemento('p', 'vazio', 'Nenhuma atividade deste evento tem questionário.'));
    return;
  }

  alvo.replaceChildren(...consolidados.map(desenharConsolidado));
}

function desenharConsolidado(consolidado) {
  const bloco = elemento('div', 'linha-gestao');
  const cabecalho = elemento('div', 'linha-identificacao');

  cabecalho.append(
    elemento('strong', null, consolidado.atividade),
    elemento('span', 'linha-detalhe',
      `${consolidado.questionario} · ${consolidado.totalDeSubmissoesValidas} submissão(ões)`
      + ` · ${consolidado.identificacao === 'ANONIMA' ? 'anônimo' : 'identificado'}`));

  bloco.append(cabecalho);

  if (consolidado.vazio) {
    bloco.append(elemento('p', 'vazio', 'Sem respostas até agora.'));
    return bloco;
  }

  bloco.append(tabela(
    ['Pergunta', 'Resultado'],
    consolidado.resumos.map((resumo) => [resumo.enunciado, resumo.apresentacao])));
  return bloco;
}

// --------------------------------------------------------------- RF-29 a RF-31

async function relatorioDeInscritos() {
  if (!exigirEvento()) return;

  const relatorio = await tentar(() =>
    chamar(`/api/relatorios/inscritos?evento=${estado.gestao.eventoId}`));
  if (relatorio === undefined) return;

  const porSituacao = Object.entries(relatorio.porSituacao || {})
    .map(([situacao, quantas]) => `${quantas} ${situacao.toLowerCase()}`)
    .join(' · ');

  document.getElementById('resumo-do-relatorio').textContent =
    `${relatorio.total} inscrição(ões)` + (porSituacao ? ` — ${porSituacao}` : '');

  document.getElementById('tabela-do-relatorio').replaceChildren(tabela(
    ['Participante', 'E-mail', 'Atividade', 'Situação'],
    relatorio.linhas.map((linha) => [linha.participante, linha.email, linha.atividade, linha.situacao])));
}

async function relatorioDeFrequencia() {
  if (!exigirAtividade()) return;

  const linhas = await tentar(() =>
    chamar(`/api/relatorios/frequencia?atividade=${estado.gestao.atividadeId}`));
  if (linhas === undefined) return;

  const atividade = atividadeAtual();
  document.getElementById('resumo-do-relatorio').textContent =
    `${linhas.length} participante(s) em ${atividade ? atividade.titulo : 'a atividade'}.`;

  document.getElementById('tabela-do-relatorio').replaceChildren(tabela(
    ['Participante', 'E-mail', 'Atividade', 'Situação', 'Marcações'],
    linhas.map((linha) =>
      [linha.participante, linha.email, linha.atividade, linha.situacao, String(linha.marcacoes)])));
}

/**
 * RF-31: exportar.
 *
 * São links comuns, e não chamadas por `fetch`: a API já manda `Content-Disposition: attachment`
 * com o nome do arquivo, então o navegador baixa sozinho e nomeia certo. Reconstruir isso em
 * JavaScript significaria reescrever o nome do arquivo aqui — uma segunda verdade sobre a mesma
 * coisa, livre para divergir.
 *
 * O desktop baixa os mesmos dois arquivos, pelas MESMAS rotas -- `JanelaDoOrganizador` usa
 * `api.texto(...)` e grava com um seletor de arquivo. Mudam os meios de entregar o arquivo a
 * quem pediu; a rota e o formato são um só.
 */
function atualizarLinksCsv() {
  const inscritos = document.getElementById('baixar-inscritos');
  const frequencia = document.getElementById('baixar-frequencia');

  ligarLink(inscritos, estado.gestao.eventoId
    ? `${API}/api/relatorios/inscritos.csv?evento=${estado.gestao.eventoId}`
    : null);

  ligarLink(frequencia, estado.gestao.atividadeId
    ? `${API}/api/relatorios/frequencia.csv?atividade=${estado.gestao.atividadeId}`
    : null);
}

function ligarLink(link, destino) {
  if (destino) {
    link.href = destino;
    link.removeAttribute('aria-disabled');
    link.classList.remove('desligado');
  } else {
    link.removeAttribute('href');
    link.setAttribute('aria-disabled', 'true');
    link.classList.add('desligado');
  }
}

// --------------------------------------------------------------- ligacoes

document.addEventListener('DOMContentLoaded', () => {
  document.getElementById('gestao-evento').addEventListener('change', (evento) => {
    selecionarEvento(evento.target.value);
  });

  document.getElementById('gestao-atividade').addEventListener('change', (evento) => {
    estado.gestao.atividadeId = evento.target.value || null;
    atualizarLinksCsv();
    if (estado.gestao.aba === 'frequencia') carregarFrequencia();
  });

  document.getElementById('recarregar-gestao').addEventListener('click', () => {
    estado.gestao.carregado = false;
    abrirGestao();
  });

  for (const aba of document.querySelectorAll('#abas-gestao .aba')) {
    aba.addEventListener('click', () => mostrarAba(aba.dataset.aba));
  }

  document.getElementById('formulario-de-evento').addEventListener('submit', salvarEvento);
  document.getElementById('publicar-evento').addEventListener('click', publicarEvento);
  document.getElementById('encerrar-evento').addEventListener('click', encerrarEvento);
  document.getElementById('novo-evento').addEventListener('click', () => {
    estado.gestao.eventoId = null;
    document.getElementById('gestao-evento').value = '';
    preencherFormularioDoEvento(null);
    carregarAtividadesDaGestao();
  });

  document.getElementById('formulario-de-atividade').addEventListener('submit', cadastrarAtividade);

  document.getElementById('gerar-token').addEventListener('click', gerarToken);
  document.getElementById('formulario-de-correcao').addEventListener('submit', lancarCorrecao);

  document.getElementById('adicionar-pergunta').addEventListener('click', adicionarPergunta);
  document.getElementById('formulario-de-questionario').addEventListener('submit', criarQuestionario);
  document.getElementById('consolidar-evento').addEventListener('click', () => consolidar('evento'));
  document.getElementById('consolidar-atividade').addEventListener('click', () => consolidar('atividade'));

  document.getElementById('relatorio-inscritos').addEventListener('click', relatorioDeInscritos);
  document.getElementById('relatorio-frequencia').addEventListener('click', relatorioDeFrequencia);

  mostrarAba('programacao');
});
