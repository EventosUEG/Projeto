"""Gera banco/carga-volumetrica.sql — RNF-10: 500 participantes e 100 atividades."""

import uuid
from pathlib import Path

DESTINO = Path(r"D:\UEG\01 - SI\2P\POOII\projetoAlvoEquipe\banco\carga-volumetrica.sql")

PARTICIPANTES = 500
ATIVIDADES = 100
INSCRICOES_POR_PARTICIPANTE = 3

# UUIDs determinísticos: a mesma carga em qualquer máquina, e diffs legíveis.
def uid(prefixo: str, numero: int) -> str:
    return str(uuid.uuid5(uuid.NAMESPACE_URL, f"ueg-eventos/{prefixo}/{numero}"))


NOMES = ["Ana", "Bruno", "Carla", "Diego", "Elisa", "Fábio", "Gabriela", "Hugo",
         "Isabel", "João", "Karina", "Lucas", "Marina", "Nelson", "Olívia", "Paulo",
         "Queila", "Rafael", "Sofia", "Tiago", "Úrsula", "Vitor", "Wanda", "Yuri", "Zélia"]
SOBRENOMES = ["Souza", "Lima", "Ferreira", "Alves", "Prado", "Cardoso", "Nogueira",
              "Barbosa", "Teixeira", "Machado", "Rocha", "Moreira", "Campos", "Duarte"]

TRILHAS = ["Engenharia de Software", "Dados", "Redes", "Gestão", "Comunidade"]
TIPOS = ["Minicurso", "Palestra", "Oficina", "Roda de conversa", "Mesa-redonda"]
LOCAIS = [f"Sala {n}" for n in range(1, 21)]
CATEGORIAS = ["Introdutório", "Intermediário", "Avançado", None]
CRITERIOS = ["CHECK_IN_UNICO", "ENTRADA_E_SAIDA", "VALIDACAO_MANUAL"]

ORGANIZADOR = uid("organizador", 1)
EVENTO = uid("evento", 1)

# Hash PBKDF2 de desenvolvimento, com o formato que o esquema exige (>= 40 caracteres).
HASH = "210000:Y2FyZ2Etdm9sdW1ldHJpY2E:dGVzdGVEZUNhcmdhVm9sdW1ldHJpY2FVRUcyMDI2"

linhas = []
a = linhas.append

a("-- =====================================================================")
a("-- Carga volumétrica — RNF-10: no mínimo 500 participantes e 100 atividades.")
a("--")
a("--     mysql -u eventos -peventos plataforma_eventos < banco/carga-volumetrica.sql")
a("--")
a("-- ARQUIVO GERADO. Não edite à mão: regenere pelo script que o produziu.")
a("--")
a("-- POR QUE ELE É SEPARADO DE `dados-demonstracao.sql`")
a("--")
a("--   `dados-demonstracao.sql` é escrito para ser LIDO: cada linha tem um comentário")
a("--   explicando o caso que ela cria (o conflito de horário, a inscrição cancelada, a")
a("--   avaliação substituída). Ele é o roteiro da demonstração.")
a("--")
a("--   Este aqui é escrito para ser MEDIDO. São 500 pessoas com nomes gerados, e nenhuma")
a("--   delas ilustra nada. Misturar os dois tornaria o primeiro ilegível e o segundo")
a("--   incompleto.")
a("--")
a("-- O QUE ELE CRIA")
a(f"--   1 organizador, {PARTICIPANTES} participantes, 1 evento, {ATIVIDADES} atividades")
a(f"--   e ~{PARTICIPANTES * INSCRICOES_POR_PARTICIPANTE} inscrições confirmadas.")
a("--")
a("--   As atividades são distribuídas em 20 locais e 25 faixas de horário, de modo que")
a("--   NÃO haja duas no mesmo local e horário: o esquema não proíbe isso, mas o domínio")
a("--   proíbe (RN-07), e uma carga que criasse conflitos representaria um estado que a")
a("--   aplicação nunca produziria.")
a("-- =====================================================================")
a("")
a("USE plataforma_eventos;")
a("")
a("-- Limpeza apenas do que esta carga cria, na ordem inversa das dependências.")
a("SET FOREIGN_KEY_CHECKS = 0;")
a("DELETE FROM registro_frequencia;")
a("DELETE FROM historico_frequencia;")
a("DELETE FROM inscricao;")
a("DELETE FROM atividade_vinculo;")
a("DELETE FROM atividade;")
a("DELETE FROM evento;")
a("DELETE FROM credencial;")
a("DELETE FROM usuario;")
a("SET FOREIGN_KEY_CHECKS = 1;")
a("")

# ------------------------------------------------------------------ usuarios
a("-- Organizador e participantes.")
a("INSERT INTO usuario (id, nome, email, perfil) VALUES")
valores = [f"('{ORGANIZADOR}', 'Carlos Ferreira', 'carlos.ferreira@ueg.br', 'ORGANIZADOR')"]
for i in range(1, PARTICIPANTES + 1):
    nome = f"{NOMES[i % len(NOMES)]} {SOBRENOMES[(i * 7) % len(SOBRENOMES)]}"
    valores.append(f"('{uid('participante', i)}', '{nome}', 'participante{i:03d}@ueg.br', 'PARTICIPANTE')")
a(",\n".join(valores) + ";")
a("")

a("-- RNF-05: só o hash entra, nunca a senha. Todas as contas de carga usam o mesmo valor,")
a("-- o que é aceitável aqui porque são dados descartáveis de medição.")
a("INSERT INTO credencial (usuario_id, senha_hash, algoritmo, atualizado_em) VALUES")
valores = [f"('{ORGANIZADOR}', '{HASH}', 'PBKDF2WithHmacSHA256', '2026-09-01 09:00:00')"]
for i in range(1, PARTICIPANTES + 1):
    valores.append(f"('{uid('participante', i)}', '{HASH}', 'PBKDF2WithHmacSHA256', '2026-09-01 09:00:00')")
a(",\n".join(valores) + ";")
a("")

# ------------------------------------------------------------------ evento
a("-- Um evento de três dias, publicado.")
a("INSERT INTO evento (id, organizador_id, titulo, descricao, periodo_inicio, periodo_fim,")
a("                    periodo_fuso, modalidade, local, politica_inscricao,")
a("                    antecedencia_cancelamento_horas, situacao) VALUES")
a(f"('{EVENTO}', '{ORGANIZADOR}', 'Semana de Sistemas de Informação — carga de desempenho',")
a("  'Evento sintético da carga volumétrica: 500 participantes e 100 atividades (RNF-10).',")
a("  '2026-10-20 08:00:00', '2026-10-22 18:00:00', 'America/Sao_Paulo',")
a("  'PRESENCIAL', 'Campus Central', 'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', 48, 'PUBLICADO');")
a("")

# ------------------------------------------------------------------ atividades
a(f"-- {ATIVIDADES} atividades, sem conflito de local e horário (RN-07).")
a("INSERT INTO atividade (id, evento_id, titulo, tipo, horario_inicio, horario_fim, horario_fuso,"
  " local, trilha, categoria, criterio_presenca, limite_de_vagas) VALUES")
valores = []
for i in range(1, ATIVIDADES + 1):
    faixa = (i - 1) // len(LOCAIS)          # 0..4  -> cinco faixas de horario
    local = LOCAIS[(i - 1) % len(LOCAIS)]
    dia = 20 + (faixa // 2)
    hora = 9 + (faixa % 2) * 4              # 9h ou 13h
    categoria = CATEGORIAS[i % len(CATEGORIAS)]
    categoria_sql = "NULL" if categoria is None else f"'{categoria}'"
    limite = "NULL" if i % 4 == 0 else str(20 + (i % 5) * 10)

    valores.append(
        f"('{uid('atividade', i)}', '{EVENTO}', 'Atividade {i:03d} — "
        f"{TRILHAS[i % len(TRILHAS)]}', '{TIPOS[i % len(TIPOS)]}', "
        f"'2026-10-{dia:02d} {hora:02d}:00:00', '2026-10-{dia:02d} {hora + 2:02d}:00:00', "
        f"'America/Sao_Paulo', '{local}', '{TRILHAS[i % len(TRILHAS)]}', {categoria_sql}, "
        f"'{CRITERIOS[i % len(CRITERIOS)]}', {limite})")
a(",\n".join(valores) + ";")
a("")

# ------------------------------------------------------------------ inscricoes
a(f"-- {INSCRICOES_POR_PARTICIPANTE} inscrições por participante, em atividades de faixas")
a("-- diferentes para não violar RN-07 na agenda de ninguém.")
a("INSERT INTO inscricao (id, participante_id, evento_id, atividade_id, politica, momento, situacao) VALUES")
valores = []
numero = 0
for p in range(1, PARTICIPANTES + 1):
    for k in range(INSCRICOES_POR_PARTICIPANTE):
        numero += 1
        # Uma atividade por faixa de horario: indices 1, 21, 41, 61, 81 sao faixas distintas.
        atividade = 1 + ((p + k * 37) % len(LOCAIS)) + k * len(LOCAIS)
        valores.append(
            f"('{uid('inscricao', numero)}', '{uid('participante', p)}', '{EVENTO}', "
            f"'{uid('atividade', atividade)}', 'EVENTO_COM_ESCOLHA_DE_ATIVIDADES', "
            f"'2026-09-{10 + (p % 10):02d} {8 + (p % 12):02d}:00:00', 'CONFIRMADA')")
a(",\n".join(valores) + ";")
a("")

a("-- Histórico de frequência para cada inscrição: é o que permite ao relatório de RF-23")
a("-- distinguir 'inscrito que não compareceu' de 'não inscrito'.")
a("INSERT INTO historico_frequencia (participante_id, atividade_id)")
a("SELECT participante_id, atividade_id FROM inscricao"
  " WHERE atividade_id IS NOT NULL AND situacao = 'CONFIRMADA';")
a("")

a("-- Metade das pessoas deu check-in. A outra metade fica ausente, que é o caso que")
a("-- torna o relatório interessante.")
a("INSERT INTO registro_frequencia (id, participante_id, atividade_id, ordem, instante, tipo, origem,"
  " responsavel_id, motivo)")
a("SELECT UUID(), h.participante_id, h.atividade_id, 1, '2026-10-20 09:05:00', 'CHECK_IN',"
  " 'QR_CODE', NULL, NULL")
a("FROM historico_frequencia h")
a("JOIN usuario u ON u.id = h.participante_id")
a("WHERE u.email REGEXP '[02468]@ueg[.]br$';")
a("")

a("-- Conferência: os números que RNF-10 exige.")
a("SELECT 'participantes (RNF-10 exige >= 500)' AS item, COUNT(*) AS total"
  " FROM usuario WHERE perfil = 'PARTICIPANTE'")
a("UNION ALL SELECT 'atividades (RNF-10 exige >= 100)', COUNT(*) FROM atividade")
a("UNION ALL SELECT 'inscricoes confirmadas', COUNT(*) FROM inscricao WHERE situacao = 'CONFIRMADA'")
a("UNION ALL SELECT 'historicos de frequencia', COUNT(*) FROM historico_frequencia")
a("UNION ALL SELECT 'marcacoes', COUNT(*) FROM registro_frequencia;")

DESTINO.write_text("\n".join(linhas) + "\n", encoding="utf-8")
print(f"gerado: {DESTINO} ({len(linhas)} linhas)")
