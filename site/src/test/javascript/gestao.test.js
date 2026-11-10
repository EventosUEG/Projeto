/*
 * Testes de COMPORTAMENTO de `gestao.js` — RF-04 a RF-08, RF-13, RF-19 a RF-31.
 *
 * POR QUE ESTE ARQUIVO EXISTE
 *
 *   `GestaoNoSiteTest`, no mesmo módulo, garante que o site chama as rotas certas — mas garante
 *   por INSPEÇÃO DE TEXTO: ele lê `gestao.js` como string. Isso pega o desaparecimento de uma
 *   capacidade e não pega defeito nenhum dentro de uma função. Um sinal invertido, um campo lido
 *   com o nome errado, um `padStart` faltando: tudo passa verde.
 *
 *   Esta era a fragilidade mais séria da implementação, medida em 14/09/2026: 873 linhas
 *   sem teste que as execute. Este arquivo executa.
 *
 * POR QUE `node:test`, E NÃO JEST OU VITEST
 *
 *   A decisão D-04 escolheu HTML, CSS e JS puros: sem framework, sem CDN, sem `npm install`.
 *   Trazer um executor de testes com árvore de dependências contradiz a decisão e acrescenta um
 *   pré-requisito ao projeto. `node:test` e `node:assert` vêm dentro do Node, e o Node é opcional:
 *   quem não o tiver vê o teste PULADO, com a mesma disciplina dos testes de MariaDB.
 *
 * POR QUE `vm`, E NÃO `import`
 *
 *   `gestao.js` é script clássico, não módulo: ele conta com `estado`, `chamar`, `avisar` e
 *   `elemento` já existirem no escopo global, postos por `app.js`. Carregá-lo num contexto de
 *   `vm` com dublês reproduz exatamente esse arranjo — e é também a prova de que o acoplamento
 *   entre os dois arquivos é o que está documentado, nem mais nem menos.
 *
 * O FUSO É FIXADO PELO CHAMADOR
 *
 *   `comFuso` depende do fuso da máquina, e é essa a função dele. O executor Java define
 *   `TZ=America/Sao_Paulo` antes de chamar, para que as asserções sejam exatas em qualquer
 *   máquina. Sem isso, o teste passaria em Goiânia e falharia num servidor em UTC.
 */

const { test, describe } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

// --------------------------------------------------------------- carga

/** Um contexto com o mínimo que `gestao.js` espera encontrar posto por `app.js`. */
function carregarGestao() {
  const ouvintes = [];
  const contexto = {
    console,
    Intl,
    Date,
    Number,
    String,
    Math,
    Object,
    JSON,
    API: 'http://localhost:7070',

    // `app.js` põe estes quatro no escopo global; aqui são dublês que registram a chamada.
    estado: { usuario: null },
    chamar: async () => null,
    avisar: () => {},
    elemento: (tag) => ({ tag, filhos: [], append() {}, textContent: '' }),

    document: {
      addEventListener: (evento, ouvinte) => ouvintes.push([evento, ouvinte]),
      getElementById: () => null,
      createElement: (tag) => ({ tag, style: {}, classList: { add() {}, remove() {} }, append() {} }),
    },
    window: {},
  };
  contexto.globalThis = contexto;

  const arquivo = path.join(__dirname, '..', '..', 'main', 'resources', 'static', 'gestao.js');
  vm.createContext(contexto);
  vm.runInContext(fs.readFileSync(arquivo, 'utf8'), contexto, { filename: 'gestao.js' });
  return { ...contexto, ouvintes };
}

const g = carregarGestao();

// --------------------------------------------------------------- o que se testa

describe('comFuso — o texto que o servidor precisa receber (RN-20)', () => {
  test('acrescenta segundos, deslocamento e o NOME do fuso', () => {
    assert.equal(
      g.comFuso('2026-10-20T09:00'),
      '2026-10-20T09:00:00-03:00[America/Sao_Paulo]');
  });

  test('o nome do fuso vai junto, e não só o deslocamento — é o que a RN-20 exige', () => {
    // Guardar só "-03:00" perderia a informacao de QUAL fuso: -03:00 e tambem Buenos Aires, e
    // no horario de verao o mesmo lugar muda de deslocamento sem mudar de fuso.
    const resultado = g.comFuso('2026-10-20T09:00');
    assert.match(resultado, /\[[A-Za-z]+\/[A-Za-z_]+\]$/);
  });

  test('o sinal do deslocamento não pode inverter', () => {
    // getTimezoneOffset devolve minutos ATRAS de UTC: para -03:00 devolve +180. Quem esquecer
    // de inverter manda "+03:00" e o evento nasce seis horas fora do lugar.
    assert.ok(g.comFuso('2026-10-20T09:00').includes('-03:00'));
    assert.ok(!g.comFuso('2026-10-20T09:00').includes('+03:00'));
  });

  test('quando já vêm os segundos, não duplica', () => {
    assert.equal(
      g.comFuso('2026-10-20T09:00:30'),
      '2026-10-20T09:00:30-03:00[America/Sao_Paulo]');
  });

  test('campo vazio vira null, e não a data de hoje', () => {
    // Devolver `new Date()` seria pior que recusar: o evento nasceria com a data da edicao.
    assert.equal(g.comFuso(''), null);
    assert.equal(g.comFuso(null), null);
    assert.equal(g.comFuso(undefined), null);
  });

  test('data impossível vira null em vez de texto inválido', () => {
    assert.equal(g.comFuso('2026-13-45T99:99'), null);
  });
});

describe('semFuso — a janela de avaliação é hora de parede, de propósito', () => {
  test('acrescenta os segundos e NÃO acrescenta fuso', () => {
    // O servidor recebe LocalDateTime aqui. Mandar fuso faria o Jackson recusar, e mandar o
    // fuso ERRADO seria pior: a janela abriria em outra hora sem ninguem notar.
    assert.equal(g.semFuso('2026-10-20T09:00'), '2026-10-20T09:00:00');
    assert.ok(!g.semFuso('2026-10-20T09:00').includes('['));
    assert.ok(!g.semFuso('2026-10-20T09:00').includes('-03:00'));
  });

  test('vazio vira null', () => {
    assert.equal(g.semFuso(''), null);
  });
});

describe('paraCampoDeData — o caminho de volta, para o formulário de edição', () => {
  test('devolve o formato que datetime-local aceita, com zeros à esquerda', () => {
    assert.equal(
      g.paraCampoDeData('2026-03-05T08:07:00-03:00'),
      '2026-03-05T08:07');
  });

  test('ida e volta pelo formato DA RESPOSTA preserva o que a pessoa digitou', () => {
    // Esta e a propriedade que importa: editar um evento e salvar sem tocar na data nao pode
    // move-la. Um `padStart` faltando quebraria so em mes ou hora de um digito -- e o defeito
    // apareceria em marco, nao em outubro.
    //
    // A volta passa pelo que a API DEVOLVE (ISO_OFFSET_DATE_TIME), e nao pelo que `comFuso`
    // manda. Ver o teste seguinte: sao dois formatos, de proposito.
    const daApi = {
      '2026-10-20T09:00': '2026-10-20T09:00:00-03:00',
      '2026-03-05T08:07': '2026-03-05T08:07:00-03:00',
      '2026-01-01T00:00': '2026-01-01T00:00:00-03:00',
    };
    for (const [digitado, resposta] of Object.entries(daApi)) {
      assert.equal(g.paraCampoDeData(resposta), digitado);
    }
  });

  test('os dois formatos de data são diferentes, e a diferença é deliberada', () => {
    // IDA (`comFuso`): "...-03:00[America/Sao_Paulo]". O colchete e extensao da biblioteca do
    // Java; `ZonedDateTime.parse` exige o NOME do fuso para cumprir a RN-20.
    //
    // VOLTA (`paraCampoDeData`): recebe ISO_OFFSET_DATE_TIME, SEM colchete. O colchete nao faz
    // parte do ISO-8601 e `new Date()` devolve Invalid Date com ele -- defeito que ja aconteceu
    // neste projeto e quebrava TODAS as telas de uma vez, porque todas formatam data. Por isso
    // `RotasDeEvento.iso` serializa sem colchete e publica o nome do fuso em campo proprio.
    //
    // Este teste existe para que ninguem "conserte" a assimetria achando que e descuido.
    assert.ok(g.comFuso('2026-10-20T09:00').includes('['), 'a IDA leva o nome do fuso');
    assert.equal(
      g.paraCampoDeData('2026-10-20T09:00:00-03:00[America/Sao_Paulo]'), '',
      'a VOLTA nao entende colchete — e a API, corretamente, nunca o envia');
  });

  test('sem data devolve texto vazio, e não "Invalid Date"', () => {
    assert.equal(g.paraCampoDeData(''), '');
    assert.equal(g.paraCampoDeData(null), '');
    assert.equal(g.paraCampoDeData('nao e data'), '');
  });
});

describe('texto e inteiro — o que vai no corpo do pedido', () => {
  test('texto tira espaços das pontas', () => {
    assert.equal(g.texto('  Semana de SI  '), 'Semana de SI');
  });

  test('campo em branco vira null, e não string vazia', () => {
    // O servidor distingue "nao informado" de "informado como vazio": local em branco num
    // evento ONLINE e ausencia legitima; string vazia seria um local chamado "".
    assert.equal(g.texto(''), null);
    assert.equal(g.texto('   '), null);
    assert.equal(g.texto(null), null);
  });

  test('inteiro converte, e campo vazio continua null', () => {
    assert.equal(g.inteiro('30'), 30);
    assert.equal(g.inteiro('  48 '), 48);
    assert.equal(g.inteiro(''), null);
    assert.equal(g.inteiro('   '), null);
  });

  test('zero é um valor, não ausência', () => {
    // RF-15: antecedencia de cancelamento 0 significa "vale ate comecar". Se `inteiro('0')`
    // devolvesse null, a regra viraria o padrao de 48 h sem ninguem pedir.
    assert.equal(g.inteiro('0'), 0);
  });
});

describe('podeAdministrar — a aba Gestão aparece por permissão do domínio', () => {
  test('sem sessão, não administra', () => {
    g.estado.usuario = null;
    assert.equal(g.podeAdministrar(), false);
  });

  test('participante não administra', () => {
    g.estado.usuario = { perfil: 'PARTICIPANTE', permissoes: { GERENCIAR_EVENTO: false } };
    assert.equal(g.podeAdministrar(), false);
  });

  test('quem tem GERENCIAR_EVENTO administra, qualquer que seja o perfil', () => {
    // A pergunta vai a PERMISSAO, nao ao nome do perfil. Um quarto perfil com a permissao
    // passa aqui sem que esta funcao mude -- e e por isso que ela nao pode citar perfis.
    g.estado.usuario = { perfil: 'ORGANIZADOR', permissoes: { GERENCIAR_EVENTO: true } };
    assert.equal(g.podeAdministrar(), true);

    g.estado.usuario = { perfil: 'ADMINISTRADOR', permissoes: { GERENCIAR_EVENTO: true } };
    assert.equal(g.podeAdministrar(), true);
  });

  test('sessão sem o mapa de permissões não derruba a tela', () => {
    // Uma versao antiga da API poderia nao mandar `permissoes`. Melhor esconder a aba do que
    // quebrar o catalogo inteiro com TypeError.
    g.estado.usuario = { perfil: 'ORGANIZADOR' };
    assert.equal(g.podeAdministrar(), false);
  });
});

describe('o arranjo com app.js é o documentado', () => {
  test('gestao.js registra um ouvinte de DOMContentLoaded, e nada mais no topo', () => {
    assert.equal(g.ouvintes.length, 1);
    assert.equal(g.ouvintes[0][0], 'DOMContentLoaded');
  });

  test('o estado da gestão nasce vazio e na aba de programação', () => {
    assert.equal(g.estado.gestao.aba, 'programacao');
    assert.equal(g.estado.gestao.eventoId, null);
    assert.equal(g.estado.gestao.atividadeId, null);
    assert.equal(g.estado.gestao.carregado, false);
  });
});
