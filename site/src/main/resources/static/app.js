/*
 * Site publico - RF-01, RF-02, RF-03, RF-09 a RF-12, RF-15 a RF-17, RF-21, RF-26 e RF-27.
 *
 * As telas cobrem os quatro subdominios da equipe. CoberturaDosSubdominiosTest, no modulo
 * site, falha se alguma delas deixar de chamar a API do seu subdominio.
 *
 * REGRA QUE GOVERNA ESTE ARQUIVO
 *
 *   Nenhuma regra de negocio aqui. Nada de decidir quem pode se inscrever, se ha vaga, se o
 *   horario conflita ou se um evento e visivel: tudo isso e perguntado a API, que pergunta ao
 *   dominio. Este arquivo desenha e chama.
 *
 *   O teste dessa disciplina e simples: se uma regra estiver duplicada aqui, o dia em que ela
 *   mudar no dominio, o site continuara aplicando a antiga -- sem erro nenhum, so respondendo
 *   diferente do desktop.
 *
 *   HA UM CASO NA FRONTEIRA, E VALE EXPLICAR. A grade marca como "ocupado" o bloco que se
 *   sobrepoe a algo que ja esta na agenda. Isso NAO e aplicar a regra: e antecipar o que o
 *   servidor vai responder, para que a pessoa nao precise clicar para descobrir. O botao
 *   continua habilitado, a chamada continua sendo feita, e quem recusa e o dominio (E-03). Se
 *   a regra mudar la, o site passa a mostrar um aviso a mais, nunca a permitir a mais.
 *
 * SOBRE `credentials: 'include'`
 *
 *   A API autentica por sessao (decisao D-02), e a sessao vive num cookie. Sem essa opcao, o
 *   navegador nao envia o cookie em requisicao de outra origem, e toda chamada autenticada
 *   volta 401 -- um sintoma que parece bug de login e nao e.
 */

const API = window.API_BASE || 'http://localhost:7070';

const estado = {
  usuario: null,
  eventoAberto: null,

  // atividadeId -> inscricaoId das inscricoes confirmadas do evento aberto.
  // A agenda devolve atividade, e atividade nao carrega IdInscricao; sem este mapa o botao de
  // cancelar so funcionaria para a inscricao feita na mesma visita (RF-15).
  inscricoesPorAtividade: new Map(),

  // atividadeId -> a propria presenca, como o servidor a reporta (RF-23).
  presencas: new Map(),

  eventos: [],
  agenda: [],
  atividades: [],
  vista: 'eventos',
  diaAberto: null,
  modoDeAcesso: 'entrar',
  avaliacaoAberta: null,
};

// --------------------------------------------------------------- infraestrutura

async function chamar(caminho, opcoes = {}) {
  const resposta = await fetch(API + caminho, {
    ...opcoes,
    credentials: 'include',
    headers: { 'Content-Type': 'application/json', ...(opcoes.headers || {}) },
  });

  if (resposta.status === 204) {
    return null;
  }

  const texto = await resposta.text();
  const corpo = texto ? JSON.parse(texto) : null;

  if (!resposta.ok) {
    // A mensagem vem da API, escrita em portugues para quem usa (RNF-07). O site nao
    // reescreve: reescrever significaria manter duas versoes do mesmo texto.
    const erro = new Error((corpo && corpo.erro) || 'Não foi possível concluir a operação.');
    erro.status = resposta.status;
    throw erro;
  }
  return corpo;
}

function avisar(mensagem, tipo = 'ok') {
  const aviso = document.getElementById('aviso');
  aviso.textContent = mensagem;
  aviso.className = 'aviso ' + tipo;
  aviso.hidden = false;
  clearTimeout(avisar.temporizador);
  avisar.temporizador = setTimeout(() => { aviso.hidden = true; }, 6000);
}

function elemento(tag, classe, texto) {
  const criado = document.createElement(tag);
  if (classe) criado.className = classe;
  if (texto !== undefined) criado.textContent = texto;
  return criado;
}

const MODALIDADES = { PRESENCIAL: 'Presencial', ONLINE: 'On-line', HIBRIDO: 'Híbrido' };
const PERFIS_DE_USUARIO = {
  PARTICIPANTE: 'Participante',
  ORGANIZADOR: 'Organizador',
  ADMINISTRADOR: 'Administrador',
};
const PAPEIS = { PALESTRANTE: 'palestrante', APRESENTADOR: 'apresentador', RESPONSAVEL: 'responsável' };
const DIAS = ['dom', 'seg', 'ter', 'qua', 'qui', 'sex', 'sáb'];
const MESES = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez'];

function hhmm(iso) {
  const d = new Date(iso);
  return String(d.getHours()).padStart(2, '0') + ':' + String(d.getMinutes()).padStart(2, '0');
}

function diaDe(iso) {
  const d = new Date(iso);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

function formatarPeriodo(inicio, fim) {
  const a = new Date(inicio);
  const b = new Date(fim);
  const mesmoDia = diaDe(inicio) === diaDe(fim);
  const dataA = `${a.getDate()} ${MESES[a.getMonth()]}`;
  return mesmoDia
    ? `${dataA}, ${hhmm(inicio)}–${hhmm(fim)}`
    : `${dataA} – ${b.getDate()} ${MESES[b.getMonth()]}`;
}

/** Minutos desde a meia-noite. É a coordenada vertical da grade. */
function minutos(iso) {
  const d = new Date(iso);
  return d.getHours() * 60 + d.getMinutes();
}

function papelLegivel(papel) {
  return PAPEIS[papel] || String(papel).toLowerCase();
}

// --------------------------------------------------------------- sessao

async function carregarSessao() {
  try {
    estado.usuario = await chamar('/api/sessao');
  } catch (erro) {
    estado.usuario = null; // 401 aqui e o estado normal de visitante, nao falha.
  }
  desenharIdentidade();
}

function desenharIdentidade() {
  const saudacao = document.getElementById('saudacao');
  const sair = document.getElementById('botao-sair');
  const entrar = document.getElementById('botao-entrar');

  const autenticado = Boolean(estado.usuario);
  saudacao.textContent = autenticado ? estado.usuario.nome : '';
  saudacao.hidden = !autenticado;

  // A etiqueta diz o que a pessoa E -- um rotulo, vindo pronto da sessao. E o oposto da
  // pergunta que o menu de gestao faz ("esta pessoa PODE?"), que vai as `permissoes`. Deduzir
  // o nome do perfil a partir das permissoes seria remontar por fora algo que ja vem escrito.
  const perfil = document.getElementById('perfil');
  perfil.textContent = autenticado ? (PERFIS_DE_USUARIO[estado.usuario.perfil] || estado.usuario.perfil) : '';
  perfil.className = 'etiqueta etiqueta-' + (autenticado ? estado.usuario.perfil.toLowerCase() : '');
  perfil.hidden = !autenticado;
  sair.hidden = !autenticado;
  entrar.hidden = autenticado;
  document.getElementById('botao-meus-dados').hidden = !autenticado;

  // O menu existe para QUEM ENTROU, qualquer que seja o perfil. Organizador e administrador
  // tambem se inscrevem e marcam presenca -- perfil diz o que a pessoa pode ADMINISTRAR, nao o
  // que ela pode frequentar. Visitante nao tem agenda, entao para ele o menu nao existe.
  const comMenu = autenticado;
  document.getElementById('menu').hidden = !comMenu;

  // A gestao aparece para quem pode administrar. A pergunta vai ao DOMINIO, via `permissoes` da
  // sessao -- e nao a uma lista de perfis escrita aqui, que seria uma segunda copia de
  // `Organizador.podeExecutar`, livre para divergir dela.
  document.getElementById('item-gestao').hidden = !(autenticado && comGestao());

  if (!comMenu && estado.vista !== 'eventos') {
    mostrarVista('eventos');
  } else {
    aplicarVista();
  }
}

/**
 * A pergunta "esta pessoa administra?", feita com segurança.
 *
 * `podeAdministrar` vive em `gestao.js`, que é carregado depois deste arquivo. Chamá-la direto
 * funciona — os dois são scripts clássicos e as declarações já existem quando `DOMContentLoaded`
 * dispara —, mas acopla o site inteiro à presença de um arquivo que só interessa a organizador:
 * numa implantação em que ele faltasse, o `ReferenceError` derrubaria o catálogo, a agenda e a
 * marcação de presença junto. O público maior não pode depender do arquivo do público menor.
 *
 * Com a guarda, a ausência custa exatamente o que deveria custar: some o menu de gestão.
 */
function comGestao() {
  return typeof podeAdministrar === 'function' && podeAdministrar();
}

// --------------------------------------------------------------- as tres vistas

/**
 * Troca a vista e guarda qual está aberta.
 *
 * As três seções sempre existem no DOM; o que muda é qual está visível. Recriá-las a cada troca
 * custaria uma ida à API por clique, e trocar de aba não é motivo para recarregar dado que já
 * está na tela.
 */
function mostrarVista(nome) {
  estado.vista = nome;
  aplicarVista();
  window.scrollTo({ top: 0 });
}

function aplicarVista() {
  const vista = estado.usuario ? estado.vista : 'eventos';

  // Dentro de "Eventos", o que se mostra depende de haver um evento aberto: o catálogo, ou a
  // grade dele.
  const naVistaDeEventos = vista === 'eventos';
  document.getElementById('secao-eventos').hidden = !naVistaDeEventos || Boolean(estado.eventoAberto);
  document.getElementById('secao-programacao').hidden = !naVistaDeEventos || !estado.eventoAberto;

  document.getElementById('secao-agenda').hidden = vista !== 'agenda';
  document.getElementById('secao-presenca').hidden = vista !== 'presenca';

  // A gestao mora em gestao.js. Ela so e montada quando alguem de fato abre a aba: montar sempre
  // custaria uma ida a API por login, inclusive para quem nunca vai administrar nada.
  const gerindo = vista === 'gestao' && comGestao();
  document.getElementById('secao-gestao').hidden = !gerindo;
  if (gerindo) abrirGestao();

  for (const item of document.querySelectorAll('#menu .item')) {
    const ativo = item.dataset.vista === vista;
    item.classList.toggle('ativo', ativo);
    if (ativo) {
      item.setAttribute('aria-current', 'page');
    } else {
      item.removeAttribute('aria-current');
    }
  }
}

// --------------------------------------------------------------- RF-10

async function carregarEventos() {
  const lista = document.getElementById('lista-de-eventos');
  lista.replaceChildren(elemento('p', 'vazio', 'Carregando a programação…'));

  try {
    const eventos = await chamar('/api/eventos');
    estado.eventos = eventos;

    if (eventos.length === 0) {
      lista.replaceChildren(elemento('p', 'vazio',
        'Nenhum evento publicado ainda. Quando a organização publicar, ele aparece aqui.'));
      return;
    }

    // A programacao de cada evento vem junto: o cartao mostra o que tem dentro, e quem esta
    // decidindo se vale ir nao precisa abrir um por um para descobrir.
    const comProgramacao = await Promise.all(eventos.map(async (evento) => ({
      ...evento,
      atividades: await programacaoDe(evento),
    })));

    lista.replaceChildren(...agruparPorModalidade(comProgramacao));
  } catch (erro) {
    lista.replaceChildren(elemento('p', 'vazio', erro.message));
  }
}

/** A programação do evento, para o resumo do cartão. Falha aqui não derruba a lista. */
async function programacaoDe(evento) {
  try {
    return await chamar(`/api/eventos/${evento.id}/atividades`);
  } catch (erro) {
    return [];
  }
}

/**
 * Onde o evento acontece é a primeira decisão de quem escolhe: dá para ir até o campus, ou
 * precisa ser de casa? Por isso a modalidade agrupa a lista, em vez de virar mais uma linha
 * dentro do cartão.
 */
function agruparPorModalidade(eventos) {
  const ordem = ['PRESENCIAL', 'HIBRIDO', 'ONLINE'];
  const titulos = { PRESENCIAL: 'Presenciais', HIBRIDO: 'Híbridos', ONLINE: 'On-line' };

  // Cada modalidade e uma COLUNA, e nao um trecho da mesma lista: lado a lado, da para comparar
  // "o que tem presencial" com "o que tem on-line" sem rolar de um ate o outro. E a decisao que
  // a pessoa esta tomando -- ir ate o campus ou assistir de casa -- entao as duas opcoes
  // precisam estar no campo de visao ao mesmo tempo.
  const colunas = [];
  for (const modalidade of ordem) {
    const doGrupo = eventos.filter((evento) => evento.modalidade === modalidade);
    if (doGrupo.length === 0) continue;
    colunas.push(coluna(titulos[modalidade], doGrupo));
  }

  // Modalidade que a API devolva e este site nao conheca ainda aparece, no fim, na sua propria
  // coluna, rotulada com o que veio -- sumir em silencio seria pior do que aparecer cru.
  const conhecidas = new Set(ordem);
  for (const modalidade of new Set(eventos.map((e) => e.modalidade))) {
    if (conhecidas.has(modalidade)) continue;
    colunas.push(coluna(modalidade, eventos.filter((e) => e.modalidade === modalidade)));
  }

  return colunas;
}

function coluna(titulo, eventos) {
  const bloco = elemento('section', 'grupo-coluna');
  const pilha = elemento('div', 'pilha');
  pilha.append(...eventos.map(desenharEvento));
  bloco.append(elemento('h3', 'grupo', titulo), pilha);
  return bloco;
}

/**
 * A ficha do evento. O nome vem primeiro e grande: é por ele que se reconhece o que é.
 *
 * A data ja foi o elemento dominante do cartao, e estava errado -- o nome parecia legenda dela.
 */
function desenharEvento(evento) {
  const ficha = elemento('button', 'ficha');
  ficha.type = 'button';

  const corpo = elemento('div');
  corpo.append(elemento('h3', 'ficha-titulo', evento.titulo));

  const onde = [evento.local].filter(Boolean).join('');
  corpo.append(elemento('p', 'ficha-quando',
    formatarPeriodo(evento.inicio, evento.fim) + (onde ? ` · ${onde}` : '')));

  if (evento.descricao) {
    corpo.append(elemento('p', 'ficha-descricao', evento.descricao));
  }

  corpo.append(desenharResumoDaProgramacao(evento));
  ficha.append(corpo);
  ficha.addEventListener('click', () => abrirProgramacao(evento));
  return ficha;
}

/** O que tem dentro: horário e nome, na ordem em que acontece. */
function desenharResumoDaProgramacao(evento) {
  const atividades = (evento.atividades || [])
    .slice()
    .sort((a, b) => new Date(a.inicio) - new Date(b.inicio));

  const resumo = elemento('ul', 'programacao-resumida');

  if (atividades.length === 0) {
    resumo.append(elemento('li', 'sem-programacao', 'Programação ainda sendo montada.'));
    return resumo;
  }

  const MOSTRA = 4;
  for (const atividade of atividades.slice(0, MOSTRA)) {
    const item = elemento('li');
    item.append(
      elemento('span', 'resumo-hora', `${diaCurto(atividade.inicio)} ${hhmm(atividade.inicio)}`),
      elemento('span', 'resumo-titulo', atividade.titulo),
    );
    resumo.append(item);
  }

  if (atividades.length > MOSTRA) {
    resumo.append(elemento('li', 'sem-programacao',
      `e mais ${atividades.length - MOSTRA} na grade completa`));
  }
  return resumo;
}

function diaCurto(iso) {
  const d = new Date(iso);
  return `${d.getDate()} ${MESES[d.getMonth()]}`;
}

// --------------------------------------------------------------- RF-11 e RF-09

async function abrirProgramacao(evento) {
  estado.eventoAberto = evento;
  estado.diaAberto = null;

  document.getElementById('titulo-do-evento').textContent = evento.titulo;
  document.getElementById('resumo-do-evento').textContent =
    [formatarPeriodo(evento.inicio, evento.fim),
     MODALIDADES[evento.modalidade] || evento.modalidade,
     evento.local].filter(Boolean).join(' · ');

  // Uma autoridade so decide o que aparece: aplicarVista(). Esconder secao na mao aqui abriria
  // a chance de esta funcao e o menu discordarem sobre o que esta na tela.
  mostrarVista('eventos');
  desenharIdentidade();
  await carregarAtividades();
}

async function carregarAtividades() {
  const grade = document.getElementById('lista-de-atividades');
  const dados = new FormData(document.getElementById('filtros'));

  // Os filtros vao como parametros de consulta; parametro vazio nao e enviado, e a API trata
  // ausencia como "nao restringe". A combinacao e decidida por FiltroDeProgramacao.
  const parametros = new URLSearchParams();
  for (const [nome, valor] of dados.entries()) {
    if (String(valor).trim()) parametros.set(nome, String(valor).trim());
  }

  try {
    estado.atividades = await chamar(
      `/api/eventos/${estado.eventoAberto.id}/atividades?${parametros}`);

    desenharDias();
    desenharGrade(grade);
  } catch (erro) {
    grade.replaceChildren(elemento('p', 'vazio', erro.message));
  }
}

/** Os dias do evento, como páginas do caderno. */
function desenharDias() {
  const faixa = document.getElementById('dias');
  const dias = [...new Set(estado.atividades.map((a) => diaDe(a.inicio)))].sort();

  if (!dias.includes(estado.diaAberto)) {
    estado.diaAberto = dias[0] || null;
  }

  faixa.replaceChildren(...dias.map((dia) => {
    const d = new Date(dia + 'T12:00:00');
    const botao = elemento('button', 'dia');
    botao.type = 'button';
    botao.setAttribute('role', 'tab');
    botao.setAttribute('aria-selected', String(dia === estado.diaAberto));
    botao.append(
      elemento('b', null, `${d.getDate()} ${MESES[d.getMonth()]}`),
      elemento('span', null, DIAS[d.getDay()]),
    );
    botao.addEventListener('click', () => {
      estado.diaAberto = dia;
      desenharDias();
      desenharGrade(document.getElementById('lista-de-atividades'));
    });
    return botao;
  }));

  faixa.hidden = dias.length < 2;
}

/**
 * A grade: régua de horas à esquerda, blocos posicionados pelo horário e com altura
 * proporcional à duração.
 *
 * A altura não é enfeite — uma oficina de duas horas ocupa o dobro de uma palestra de uma, e é
 * assim que se enxerga onde a semana está cheia. Atividades que se sobrepõem vão para trilhos
 * lado a lado, e é aí que o conflito de horário fica visível antes de qualquer clique.
 */
function desenharGrade(alvo) {
  const doDia = estado.atividades
    .filter((a) => diaDe(a.inicio) === estado.diaAberto)
    .sort((a, b) => minutos(a.inicio) - minutos(b.inicio));

  alvo.style.gridTemplateColumns = '';

  if (doDia.length === 0) {
    alvo.replaceChildren(elemento('p', 'vazio', 'Nenhuma atividade com esses filtros.'));
    return;
  }

  // Meia hora por linha. A régua começa e termina na hora cheia mais próxima.
  const inicio = Math.floor(Math.min(...doDia.map((a) => minutos(a.inicio))) / 60) * 60;
  const fim = Math.ceil(Math.max(...doDia.map((a) => minutos(a.fim))) / 60) * 60;
  const linhas = (fim - inicio) / 30;

  // Trilhos: o primeiro que estiver livre no horário recebe a atividade. Duas simultâneas não
  // cabem no mesmo trilho, então vão lado a lado — e é aí que o conflito fica visível.
  const trilhos = [];
  for (const atividade of doDia) {
    let trilho = trilhos.find((t) => t.livreA <= minutos(atividade.inicio));
    if (!trilho) {
      trilho = { livreA: 0, itens: [] };
      trilhos.push(trilho);
    }
    trilho.itens.push(atividade);
    trilho.livreA = minutos(atividade.fim);
  }

  const pecas = [];

  for (let i = 0; i < linhas; i++) {
    const m = inicio + i * 30;
    const meia = m % 60 !== 0;
    const celula = elemento('div', meia ? 'hora meia' : 'hora');
    celula.style.gridRow = `${i + 1}`;
    celula.append(elemento('span', null, meia ? '' : String(m / 60).padStart(2, '0')));
    pecas.push(celula);
  }

  trilhos.forEach((trilho, coluna) => {
    for (const atividade of trilho.itens) {
      const bloco = desenharBloco(atividade);
      bloco.style.gridColumn = `${coluna + 2}`;
      bloco.style.gridRow =
        `${(minutos(atividade.inicio) - inicio) / 30 + 1} / ${(minutos(atividade.fim) - inicio) / 30 + 1}`;
      pecas.push(bloco);
    }
  });

  // A régua é a primeira coluna; cada trilho é uma coluna igual depois dela.
  alvo.style.gridTemplateColumns = `var(--regua) repeat(${trilhos.length}, minmax(0, 1fr))`;
  alvo.replaceChildren(...pecas);
}

/**
 * Um bloco da grade.
 *
 * O estado "ocupado" antecipa a recusa de E-03; não a aplica. O botão continua habilitado e a
 * chamada continua sendo feita — quem recusa é o domínio.
 */
function desenharBloco(atividade) {
  const bloco = elemento('article', 'bloco');
  const minha = estado.inscricoesPorAtividade.has(atividade.id);
  const colide = !minha && conflitaComAAgenda(atividade);

  if (minha) bloco.classList.add('meu');
  if (colide) bloco.classList.add('ocupado');

  bloco.append(
    elemento('p', 'bloco-horario', `${hhmm(atividade.inicio)}–${hhmm(atividade.fim)}`),
    elemento('h3', null, atividade.titulo),
    elemento('p', 'bloco-onde', [atividade.local, atividade.tipo].filter(Boolean).join(', ')),
  );

  if (atividade.pessoas && atividade.pessoas.length) {
    const quem = atividade.pessoas
      .map((p) => (p.nome ? `${p.nome} (${papelLegivel(p.papel)})` : papelLegivel(p.papel)))
      .join(', ');
    bloco.append(elemento('p', 'bloco-quem', quem));
  }

  const rodape = elemento('footer');

  if (atividade.trilha) rodape.append(elemento('span', 'etiqueta', atividade.trilha));

  // RF-13 e RF-14: o site avisa que existe limite; nao conta inscritos nem decide se ha vaga.
  if (atividade.limiteDeVagas) {
    rodape.append(elemento('span', 'vagas', `${atividade.limiteDeVagas} vagas`));
  }

  if (minha) {
    const cancelar = elemento('button', 'discreto', 'Cancelar');
    cancelar.type = 'button';
    cancelar.addEventListener('click', () =>
      cancelarInscricao(estado.inscricoesPorAtividade.get(atividade.id), atividade));

    const avaliar = elemento('button', 'secundario', 'Avaliar');
    avaliar.type = 'button';
    avaliar.addEventListener('click', () => abrirAvaliacao(atividade));

    rodape.append(avaliar, cancelar);
  } else {
    const inscrever = elemento('button', 'acao', 'Inscrever');
    inscrever.type = 'button';
    inscrever.addEventListener('click', () => inscrever_se(atividade));
    rodape.append(inscrever);
  }

  bloco.append(rodape);

  if (colide) {
    bloco.append(elemento('span', 'aviso-conflito',
      `Você já está neste horário em ${colide.titulo}.`));
  }

  return bloco;
}

/** A atividade da agenda que se sobrepõe a esta, se houver. */
function conflitaComAAgenda(atividade) {
  return estado.agenda.find((item) =>
    item.id !== atividade.id
    && diaDe(item.inicio) === diaDe(atividade.inicio)
    && minutos(item.inicio) < minutos(atividade.fim)
    && minutos(atividade.inicio) < minutos(item.fim)) || null;
}

// --------------------------------------------------------------- RF-12 e RF-16

async function inscrever_se(atividade) {
  if (!estado.usuario) {
    abrirJanelaDeAcesso('cadastrar');
    avisar('Crie sua conta ou entre para se inscrever.', 'erro');
    return;
  }

  try {
    await chamar('/api/inscricoes', {
      method: 'POST',
      body: JSON.stringify({ eventoId: estado.eventoAberto.id, atividadeId: atividade.id }),
    });

    avisar(`Inscrito em ${atividade.titulo}.`);
    await carregarAgenda();
    desenharGrade(document.getElementById('lista-de-atividades'));
  } catch (erro) {
    // 400 e 409 são vaga esgotada, repetição ou conflito — todas decididas no servidor.
    avisar(erro.message, 'erro');
  }
}

// --------------------------------------------------------------- RF-17

/**
 * A agenda de TODOS os eventos publicados, não só do que está aberto.
 *
 * "Minha agenda" é um item de menu, e um item de menu que mostra metade do que promete é pior
 * do que não existir: quem clica quer ver a semana inteira, não a fatia do evento em que estava
 * navegando. A API é por evento — `/api/eventos/{id}/agenda` —, então a junção acontece aqui.
 *
 * São duas chamadas por evento, e elas dizem coisas diferentes: `/agenda` diz O QUE mostrar,
 * `/inscricoes` diz POR QUAL identificador cancelar. Juntá-las no servidor misturaria
 * programação e inscrição, que são subdomínios distintos.
 */
async function carregarAgenda() {
  const lista = document.getElementById('lista-da-agenda');

  if (!estado.usuario) {
    estado.agenda = [];
    estado.inscricoesPorAtividade = new Map();
    return;
  }

  try {
    const porEvento = await Promise.all(estado.eventos.map(async (evento) => {
      const [agenda, inscricoes] = await Promise.all([
        chamar(`/api/eventos/${evento.id}/agenda`),
        chamar(`/api/eventos/${evento.id}/inscricoes`),
      ]);
      return { evento, agenda, inscricoes };
    }));

    estado.agenda = porEvento
      .flatMap(({ evento, agenda }) => agenda.map((item) => ({ ...item, evento })))
      .sort((a, b) => new Date(a.inicio) - new Date(b.inicio));

    estado.inscricoesPorAtividade = new Map(
      porEvento
        .flatMap(({ inscricoes }) => inscricoes)
        .filter((i) => i.atividadeId)
        .map((i) => [i.atividadeId, i.id]));

    lista.replaceChildren(
      ...(estado.agenda.length
        ? desenharAgendaPorEvento(estado.agenda)
        : [elemento('p', 'vazio',
            'Sua agenda está vazia. Abra um evento e escolha uma atividade na grade.')]));

    await preencherAtividadesDaPresenca(estado.agenda);
  } catch (erro) {
    lista.replaceChildren(elemento('p', 'vazio', erro.message));
  }
}

/**
 * A agenda: um cartão por evento, as atividades como linhas dentro dele.
 *
 * Antes cada atividade era um cartão solto, e o nome do evento se repetia em todos. Agrupadas, o
 * evento é dito uma vez e as linhas ficam comparáveis entre si — que é o que se quer olhar numa
 * agenda: o que vem antes, o que vem depois, e onde há um buraco.
 *
 * É o mesmo desenho do cartão da página inicial e da lista de presença. Três telas, um só
 * padrão para aprender.
 */
function desenharAgendaPorEvento(agenda) {
  const porEvento = new Map();
  for (const atividade of agenda) {
    const evento = atividade.evento || { id: 'sem-evento', titulo: 'Outras atividades' };
    if (!porEvento.has(evento.id)) porEvento.set(evento.id, { evento, itens: [] });
    porEvento.get(evento.id).itens.push(atividade);
  }

  return [...porEvento.values()].map(({ evento, itens }) => {
    const ficha = elemento('div', 'ficha');
    const corpo = elemento('div');

    corpo.append(elemento('h3', 'ficha-titulo', evento.titulo));

    if (evento.inicio) {
      const onde = [MODALIDADES[evento.modalidade] || evento.modalidade, evento.local]
        .filter(Boolean).join(', ');
      corpo.append(elemento('p', 'ficha-quando',
        formatarPeriodo(evento.inicio, evento.fim) + (onde ? ` · ${onde}` : '')));
    }

    const linhas = elemento('ul', 'itens-agenda');
    linhas.append(...itens.map(desenharLinhaDaAgenda));
    corpo.append(linhas);

    ficha.append(corpo);
    return ficha;
  });
}

/** Uma atividade da agenda: quando, o quê, onde — e o que dá para fazer com ela. */
function desenharLinhaDaAgenda(atividade) {
  const linha = elemento('li', 'linha-agenda');

  linha.append(
    elemento('span', 'linha-hora',
      `${diaCurto(atividade.inicio)} ${hhmm(atividade.inicio)}–${hhmm(atividade.fim)}`),
    elemento('span', 'linha-titulo', atividade.titulo),
    elemento('span', 'linha-onde', atividade.local),
  );

  const acoes = elemento('span', 'acoes-linha');

  const avaliar = elemento('button', 'secundario', 'Avaliar');
  avaliar.type = 'button';
  avaliar.addEventListener('click', () => abrirAvaliacao(atividade));
  acoes.append(avaliar);

  // RF-15. O prazo NAO e decidido aqui: o servidor o deriva da antecedencia configurada no
  // evento. O botao e oferecido sempre, e a recusa chega com a mensagem de la.
  const inscricaoId = estado.inscricoesPorAtividade.get(atividade.id);
  if (inscricaoId) {
    const cancelar = elemento('button', 'discreto', 'Cancelar');
    cancelar.type = 'button';
    cancelar.addEventListener('click', () => cancelarInscricao(inscricaoId, atividade));
    acoes.append(cancelar);
  }

  linha.append(acoes);
  return linha;
}

// --------------------------------------------------------------- RF-15

async function cancelarInscricao(inscricaoId, atividade) {
  try {
    await chamar(`/api/inscricoes/${inscricaoId}`, { method: 'DELETE' });
    avisar(`Inscrição em ${atividade.titulo} cancelada. A vaga voltou para a fila.`);
    await carregarAgenda();
    desenharGrade(document.getElementById('lista-de-atividades'));
  } catch (erro) {
    // 400 aqui é prazo encerrado (RF-15) ou inscrição já cancelada (RN-12).
    avisar(erro.message, 'erro');
  }
}

// --------------------------------------------------------------- RF-21

/**
 * Cada atividade vira uma linha com o SEU estado de marcação.
 *
 * O estado vem do servidor, um pedido por atividade. Poderia ser deduzido aqui — "se já marquei
 * nesta visita, está marcado" —, e seria mentira na primeira vez que alguém recarregasse a
 * página: a marcação de ontem continuaria aparecendo como pendente.
 *
 * "Fora do prazo" também não é conta do navegador. Quem diz que a atividade já terminou é o
 * relógio do servidor, no campo `foraDoPrazo`. Relógio de cliente erra, e um aviso baseado nele
 * erraria junto.
 */
async function preencherAtividadesDaPresenca(agenda) {
  const alvo = document.getElementById('atividades-da-presenca');
  const enviar = document.getElementById('enviar-presenca');

  if (agenda.length === 0) {
    alvo.replaceChildren(elemento('p', 'vazio',
      'Você ainda não tem atividades confirmadas. Inscreva-se numa para poder marcar presença.'));
    enviar.disabled = true;
    return;
  }
  enviar.disabled = false;

  estado.presencas = new Map(await Promise.all(agenda.map(async (atividade) => {
    try {
      return [atividade.id, await chamar(`/api/atividades/${atividade.id}/minha-frequencia`)];
    } catch (erro) {
      return [atividade.id, null];
    }
  })));
  const situacoes = estado.presencas;

  // Agrupadas pelo evento, na ordem em que a agenda ja vem -- que e a ordem em que acontecem.
  const porEvento = new Map();
  for (const atividade of agenda) {
    const titulo = (atividade.evento && atividade.evento.titulo) || 'Outras atividades';
    if (!porEvento.has(titulo)) porEvento.set(titulo, []);
    porEvento.get(titulo).push(atividade);
  }

  const pecas = [];
  for (const [tituloDoEvento, atividades] of porEvento) {
    pecas.push(elemento('h3', 'grupo', tituloDoEvento));

    for (const atividade of atividades) {
      const linha = elemento('label', 'linha-escolha');

      const marca = document.createElement('input');
      marca.type = 'radio';
      marca.name = 'atividadeId';
      marca.value = atividade.id;
      marca.required = true;

      linha.append(
        marca,
        elemento('span', 'linha-hora',
          `${diaCurto(atividade.inicio)} ${hhmm(atividade.inicio)}`),
        elemento('span', 'linha-titulo', atividade.titulo),
        elemento('span', 'linha-onde', atividade.local),
        selo(situacoes.get(atividade.id)),
      );
      pecas.push(linha);
    }
  }
  alvo.replaceChildren(...pecas);

  for (const radio of alvo.querySelectorAll('input[type="radio"]')) {
    radio.addEventListener('change', ajustarTipoDeMarcacao);
  }
  ajustarTipoDeMarcacao();
}

/**
 * O selo de marcação.
 *
 * Cor E palavra, nunca só cor: quem não distingue verde de amarelo lê o mesmo que os outros.
 */
function selo(presenca) {
  if (!presenca) {
    return elemento('span', 'selo desconhecido', 'sem informação');
  }
  if (presenca.situacao === 'PRESENTE') {
    return elemento('span', 'selo marcado', 'marcado');
  }

  // PARCIAL so acontece em ENTRADA_E_SAIDA. Dizer QUAL metade falta e a diferenca entre um
  // rotulo e uma instrucao -- e `marcacoes` existe justamente para isso.
  if (presenca.situacao === 'PARCIAL') {
    const feitas = presenca.marcacoes || [];
    const falta = feitas.includes('ENTRADA') ? 'falta a saída' : 'falta a entrada';
    return elemento('span', 'selo parcial', falta);
  }

  return presenca.foraDoPrazo
    ? elemento('span', 'selo encerrado', 'fora do prazo')
    : elemento('span', 'selo pendente', 'não marcado');
}

/**
 * Que marcações fazem sentido nesta atividade — RF-19.
 *
 * O critério é da atividade, e cada um conta uma coisa diferente: `CHECK_IN_UNICO` procura um
 * check-in, `ENTRADA_E_SAIDA` procura os dois, e `VALIDACAO_MANUAL` só aceita marcação feita
 * por um responsável — leitura de QR Code não a substitui, e nesse caso não há o que o
 * participante faça aqui.
 */
const MARCACOES_POR_CRITERIO = {
  CHECK_IN_UNICO: [['CHECK_IN', 'Check-in']],
  ENTRADA_E_SAIDA: [['ENTRADA', 'Entrada'], ['SAIDA', 'Saída']],
  VALIDACAO_MANUAL: [],
};

function ajustarTipoDeMarcacao() {
  const escolhida = document.querySelector('#atividades-da-presenca input:checked');
  const tipo = document.getElementById('tipo-de-marcacao');
  const enviar = document.getElementById('enviar-presenca');
  const atividade = escolhida && estado.agenda.find((a) => a.id === escolhida.value);

  const opcoes = atividade
    ? (MARCACOES_POR_CRITERIO[atividade.criterioDePresenca] || MARCACOES_POR_CRITERIO.CHECK_IN_UNICO)
    : MARCACOES_POR_CRITERIO.CHECK_IN_UNICO;

  tipo.replaceChildren(...opcoes.map(([valor, rotulo]) => {
    const opcao = elemento('option', null, rotulo);
    opcao.value = valor;
    return opcao;
  }));

  // Atividade de validacao manual: o proprio participante nao marca. Dizer isso e melhor do que
  // oferecer um botao que grava um registro que nao conta.
  const manual = Boolean(atividade) && atividade.criterioDePresenca === 'VALIDACAO_MANUAL';
  tipo.disabled = manual;
  enviar.disabled = manual;
  document.getElementById('recado-da-marcacao').textContent =
    manual ? 'Nesta atividade quem registra a presença é a organização, na hora.' : '';

  // Numa atividade de entrada e saida, a metade que ainda falta ja vem escolhida.
  if (atividade && atividade.criterioDePresenca === 'ENTRADA_E_SAIDA') {
    const feitas = (estado.presencas.get(atividade.id) || {}).marcacoes || [];
    if (feitas.includes('ENTRADA') && !feitas.includes('SAIDA')) tipo.value = 'SAIDA';
  }
}

async function marcarPresenca(evento) {
  evento.preventDefault();

  const formulario = document.getElementById('formulario-de-presenca');
  const dados = Object.fromEntries(new FormData(formulario).entries());

  try {
    await chamar(`/api/atividades/${dados.atividadeId}/frequencia`, {
      method: 'POST',
      body: JSON.stringify({
        valorDoToken: String(dados.valorDoToken).trim(),
        tipo: dados.tipo,
      }),
    });

    avisar('Presença registrada.');
    formulario.reset();
    // O selo da linha muda de "nao marcado" para "marcado": sem isto a tela continuaria
    // dizendo que falta marcar aquilo que a pessoa acabou de marcar.
    await preencherAtividadesDaPresenca(estado.agenda);
  } catch (erro) {
    // Codigo desconhecido, expirado, de outra atividade ou sem inscricao -- tudo decidido la,
    // contra a linha que o servidor gravou ao emitir. Reler o mesmo codigo devolve 204 e nao
    // duplica marcacao (RNF-11), entao repetir por engano nao vira erro na cara de ninguem.
    avisar(erro.message, 'erro');
  }
}

// --------------------------------------------------------------- RF-26 e RF-27

async function abrirAvaliacao(atividade) {
  const janela = document.getElementById('janela-de-avaliacao');
  const campos = document.getElementById('perguntas-da-avaliacao');
  const erro = document.getElementById('erro-da-avaliacao');

  erro.hidden = true;
  campos.replaceChildren(elemento('p', 'vazio', 'Carregando…'));
  janela.showModal();

  try {
    const questionario = await chamar(`/api/atividades/${atividade.id}/questionario`);
    estado.avaliacaoAberta = { atividade, questionario };

    document.getElementById('titulo-da-avaliacao').textContent = questionario.titulo;
    document.getElementById('instrucoes-da-avaliacao').textContent = questionario.instrucoes;

    // A ORDEM importa: a API casa resposta e pergunta por posicao. Reordenar aqui trocaria as
    // respostas de lugar sem erro nenhum -- por isso nao se reordena.
    campos.replaceChildren(...questionario.perguntas.map(desenharPergunta));
  } catch (falha) {
    campos.replaceChildren();
    erro.textContent = falha.message;
    erro.hidden = false;
  }
}

/**
 * Um campo por pergunta, do TIPO que a pergunta pede -- RF-25, "cada tipo e exibido".
 *
 * Ate a decisao E-24 esta funcao desenhava <input type="text"> para os tres tipos, e mostrava o
 * formato embaixo como texto. Quem respondia a uma escala de 1 a 5 recebia o mesmo campo livre
 * de quem escrevia um comentario, e uma escolha unica obrigava a digitar a opcao.
 *
 * O tipo vem do servidor, em `pergunta.tipo`. Nao se deduz do texto de `formato`: isso
 * reimplementaria em JavaScript a decisao que PerguntaTexto, PerguntaEscolhaUnica e
 * PerguntaEscala ja tomam, e a copia divergiria no dia em que um quarto tipo aparecesse.
 *
 * A frase continua visivel: o controle certo evita o erro, mas nao substitui a orientacao
 * (RNF-07). E a validacao segue no dominio -- min e max num campo numerico sao conveniencia do
 * navegador, nunca a regra.
 */
function desenharPergunta(pergunta) {
  const rotulo = elemento('label', 'pergunta');
  rotulo.append(elemento('span', null, pergunta.enunciado + (pergunta.obrigatoria ? ' *' : '')));
  rotulo.append(elemento('small', null, pergunta.formato));
  rotulo.append(campoDaPergunta(pergunta));

  return rotulo;
}

function campoDaPergunta(pergunta) {
  const campo = controleDe(pergunta);
  campo.name = 'resposta';
  campo.required = pergunta.obrigatoria;
  return campo;
}

function controleDe(pergunta) {
  if (pergunta.tipo === 'ESCOLHA_UNICA') {
    const lista = document.createElement('select');

    // Primeira opcao vazia: sem ela o navegador ja viria com a primeira alternativa marcada, e
    // quem nao respondesse enviaria a primeira sem perceber -- resposta que ninguem deu.
    lista.append(opcaoDaLista('', pergunta.obrigatoria ? 'Escolha uma opção' : 'Sem resposta'));
    (pergunta.opcoes || []).forEach((rotulo) => lista.append(opcaoDaLista(rotulo, rotulo)));
    return lista;
  }

  const campo = document.createElement('input');

  if (pergunta.tipo === 'ESCALA') {
    campo.type = 'number';
    campo.step = '1';
    if (pergunta.minimo !== null && pergunta.minimo !== undefined) campo.min = pergunta.minimo;
    if (pergunta.maximo !== null && pergunta.maximo !== undefined) campo.max = pergunta.maximo;
    return campo;
  }

  campo.type = 'text';
  if (pergunta.tamanhoMaximo) campo.maxLength = pergunta.tamanhoMaximo;
  return campo;
}

function opcaoDaLista(valor, texto) {
  const opcao = document.createElement('option');
  opcao.value = valor;
  opcao.textContent = texto;
  return opcao;
}

async function enviarAvaliacao(evento) {
  evento.preventDefault();
  if (!estado.avaliacaoAberta) return;

  const erro = document.getElementById('erro-da-avaliacao');

  // 'input, select' -- e nao so 'input'. Desde que a escolha unica virou lista (RF-25), um
  // seletor que so pegasse input deixaria a resposta dela de fora e mandaria uma lista mais
  // curta que a de perguntas. A API casa resposta e pergunta POR POSICAO: faltar uma no meio
  // deslocaria todas as seguintes, sem erro nenhum. Por isso a ordem do documento tambem
  // importa, e querySelectorAll a preserva.
  const conteudos = [...document.querySelectorAll('#perguntas-da-avaliacao input, #perguntas-da-avaliacao select')]
    .map((campo) => campo.value);

  try {
    const submissao = await chamar(
      `/api/atividades/${estado.avaliacaoAberta.atividade.id}/avaliacoes`,
      { method: 'POST', body: JSON.stringify({ conteudos }) });

    document.getElementById('janela-de-avaliacao').close();
    avisar(`Avaliação enviada, registrada como ${submissao.autor}.`);
  } catch (falha) {
    // 400 e 403 vem com o motivo da inelegibilidade (RF-26): sem inscricao, sem presenca ou
    // fora da janela. O site nao reescreve o motivo, porque ele so existe do lado do dominio.
    erro.textContent = falha.message;
    erro.hidden = false;
  }
}

// --------------------------------------------------------------- RF-01 e RF-02

function abrirJanelaDeAcesso(modo) {
  estado.modoDeAcesso = modo;

  document.getElementById('titulo-do-acesso').textContent =
    modo === 'entrar' ? 'Entrar' : 'Criar conta';
  document.getElementById('confirmar-acesso').textContent =
    modo === 'entrar' ? 'Entrar' : 'Criar conta';
  document.getElementById('alternar-modo').textContent =
    modo === 'entrar' ? 'Não tenho conta' : 'Já tenho conta';
  document.getElementById('campo-nome').hidden = modo === 'entrar';
  document.getElementById('erro-do-acesso').hidden = true;

  document.getElementById('janela-de-acesso').showModal();
}

async function enviarAcesso(evento) {
  evento.preventDefault();

  const formulario = document.getElementById('formulario-de-acesso');
  const dados = Object.fromEntries(new FormData(formulario).entries());
  const erro = document.getElementById('erro-do-acesso');

  try {
    if (estado.modoDeAcesso === 'cadastrar') {
      await chamar('/api/usuarios', {
        method: 'POST',
        body: JSON.stringify({ nome: dados.nome, email: dados.email, senha: dados.senha }),
      });
    }

    estado.usuario = await chamar('/api/sessao', {
      method: 'POST',
      body: JSON.stringify({ email: dados.email, senha: dados.senha }),
    });

    document.getElementById('janela-de-acesso').close();
    formulario.reset();
    desenharIdentidade();
    await carregarAgenda();
    if (estado.eventoAberto) desenharGrade(document.getElementById('lista-de-atividades'));
    avisar(`Tudo certo, ${estado.usuario.nome}.`);
  } catch (falha) {
    erro.textContent = falha.message;
    erro.hidden = false;
  }
}

async function sair() {
  await chamar('/api/sessao', { method: 'DELETE' });
  estado.usuario = null;
  estado.agenda = [];
  estado.inscricoesPorAtividade = new Map();
  desenharIdentidade();
  if (estado.eventoAberto) desenharGrade(document.getElementById('lista-de-atividades'));
  avisar('Sessão encerrada.');
}

// --------------------------------------------------------------- RF-03

function abrirMeusDados() {
  if (!estado.usuario) return;

  const formulario = document.getElementById('formulario-de-dados');
  formulario.elements.nome.value = estado.usuario.nome;
  formulario.elements.email.value = estado.usuario.email;
  document.getElementById('erro-dos-dados').hidden = true;
  document.getElementById('janela-de-dados').showModal();
}

async function salvarMeusDados(evento) {
  evento.preventDefault();

  const formulario = document.getElementById('formulario-de-dados');
  const dados = Object.fromEntries(new FormData(formulario).entries());
  const erro = document.getElementById('erro-dos-dados');

  try {
    estado.usuario = await chamar('/api/usuarios/eu', {
      method: 'PUT',
      body: JSON.stringify({ nome: dados.nome, email: dados.email }),
    });

    document.getElementById('janela-de-dados').close();
    desenharIdentidade();
    avisar('Dados atualizados.');
  } catch (falha) {
    // 409 e e-mail ja usado por outra pessoa (RN-01), decidido no servidor.
    erro.textContent = falha.message;
    erro.hidden = false;
  }
}

// --------------------------------------------------------------- navegacao

/**
 * Volta para a lista de eventos.
 *
 * Limpa `eventoAberto`, a agenda e o mapa de inscricoes: deixar o estado para tras faria o
 * botao de cancelar apontar para uma inscricao do evento anterior.
 *
 * Chamada de dois lugares -- o titulo no cabecalho e o "voltar" da programacao -- porque as
 * duas sao a mesma acao, e duplicar o corpo seria convidar as duas a divergirem.
 */
function irParaInicio() {
  estado.eventoAberto = null;
  estado.agenda = [];
  estado.atividades = [];
  estado.diaAberto = null;
  estado.inscricoesPorAtividade = new Map();

  mostrarVista('eventos');
}

// --------------------------------------------------------------- ligacoes

document.addEventListener('DOMContentLoaded', async () => {
  document.getElementById('botao-entrar')
    .addEventListener('click', () => abrirJanelaDeAcesso('entrar'));
  document.getElementById('botao-sair').addEventListener('click', sair);
  document.getElementById('formulario-de-acesso').addEventListener('submit', enviarAcesso);
  document.getElementById('cancelar-acesso')
    .addEventListener('click', () => document.getElementById('janela-de-acesso').close());
  document.getElementById('alternar-modo').addEventListener('click', () =>
    abrirJanelaDeAcesso(estado.modoDeAcesso === 'entrar' ? 'cadastrar' : 'entrar'));

  document.getElementById('filtros').addEventListener('submit', (evento) => {
    evento.preventDefault();
    carregarAtividades();
  });
  document.getElementById('limpar-filtros').addEventListener('click', () => {
    document.getElementById('filtros').reset();
    carregarAtividades();
  });

  document.getElementById('formulario-de-presenca').addEventListener('submit', marcarPresenca);

  document.getElementById('botao-meus-dados').addEventListener('click', abrirMeusDados);
  document.getElementById('formulario-de-dados').addEventListener('submit', salvarMeusDados);
  document.getElementById('cancelar-dados')
    .addEventListener('click', () => document.getElementById('janela-de-dados').close());

  document.getElementById('formulario-de-avaliacao').addEventListener('submit', enviarAvaliacao);
  document.getElementById('cancelar-avaliacao')
    .addEventListener('click', () => document.getElementById('janela-de-avaliacao').close());

  for (const item of document.querySelectorAll('#menu .item')) {
    item.addEventListener('click', () => mostrarVista(item.dataset.vista));
  }

  document.getElementById('voltar-aos-eventos').addEventListener('click', irParaInicio);
  document.getElementById('ir-para-inicio').addEventListener('click', irParaInicio);

  await carregarSessao();
  await carregarEventos();

  // A agenda junta todos os eventos publicados, entao so pode ser montada depois deles.
  await carregarAgenda();
  aplicarVista();
});
